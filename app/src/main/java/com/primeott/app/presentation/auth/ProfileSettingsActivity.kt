package com.primeott.app.presentation.auth

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.core.AppConfig
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.data.repository.PrimeVodExtractor
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.friends.FriendsBottomSheet
import com.primeott.app.presentation.friends.FriendsManager
import com.primeott.app.presentation.player.DownloadStatus
import com.primeott.app.presentation.player.MovieDownloadManager
import com.primeott.app.presentation.watch.WatchRoomUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

object ProfileSettingsBinder {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    private fun getCurrentAccountObject(prefs: android.content.SharedPreferences): JSONObject? {
        val currentEmail = (prefs.getString("current_account_email", null)
            ?: prefs.getString("current_email", null) ?: "").trim().lowercase(Locale.US)
        val currentUser = prefs.getString("current_user", "") ?: ""
        val arr = JSONArray(prefs.getString("registered_users", "[]"))
        for (i in 0 until arr.length()) {
            val u = arr.getJSONObject(i)
            val em = u.optString("email", "").trim().lowercase(Locale.US)
            val un = u.optString("username", "")
            if ((currentEmail.isNotEmpty() && em == currentEmail) ||
                (currentEmail.isEmpty() && un.equals(currentUser, ignoreCase = true))
            ) {
                return u
            }
        }
        return null
    }

    private fun updateCurrentAccountInStorage(
        context: Context,
        updater: (JSONObject) -> Unit
    ) {
        val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        val currentEmail = (prefs.getString("current_account_email", null)
            ?: prefs.getString("current_email", null) ?: "").trim().lowercase(Locale.US)
        val currentUser = prefs.getString("current_user", "") ?: ""
        val arr = JSONArray(prefs.getString("registered_users", "[]"))

        var found = false
        for (i in 0 until arr.length()) {
            val u = arr.getJSONObject(i)
            val em = u.optString("email", "").trim().lowercase(Locale.US)
            val un = u.optString("username", "")
            if ((currentEmail.isNotEmpty() && em == currentEmail) ||
                (currentEmail.isEmpty() && un.equals(currentUser, ignoreCase = true))
            ) {
                updater(u)
                found = true

                val emailToSync = u.optString("email", currentEmail)
                val finalU = u.optString("username", currentUser)
                val finalDisplay = u.optString("fullName", "").ifBlank { finalU }
                prefs.edit()
                    .putString("current_user", finalU)
                    .putString("current_display_name", finalDisplay)
                    .putString("current_account_email", emailToSync)
                    .putString("current_email", emailToSync)
                    .putString("current_avatar", u.optString("avatar", "P"))
                    .putString("current_photo_uri", u.optString("photoUri", ""))
                    .putString("registered_users", arr.toString())
                    .apply()
                SessionManager.setUserName(context, finalDisplay)

                if (emailToSync.isNotEmpty() && !emailToSync.endsWith("@royaltv.local")) {
                    val syncPayload = JSONObject(u.toString())
                    val jwt = prefs.getString("auth_jwt_token", "") ?: ""
                    Thread {
                        try {
                            val reqBuilder = Request.Builder()
                                .url("${AppConfig.REYZO_API_URL}/user/profile")
                                .post(syncPayload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                            if (jwt.isNotEmpty()) reqBuilder.header("Authorization", "Bearer $jwt")
                            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                                val raw = resp.body?.string() ?: ""
                                if (resp.isSuccessful && raw.contains("\"token\"")) {
                                    val newJwt = runCatching { JSONObject(raw).optString("token", "") }.getOrDefault("")
                                    if (newJwt.isNotEmpty()) {
                                        prefs.edit().putString("auth_jwt_token", newJwt).apply()
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }.start()
                }
                break
            }
        }

        if (!found && currentUser.isNotEmpty()) {
            val newAcc = JSONObject().apply {
                put("email", currentEmail.ifEmpty { "$currentUser@royaltv.local" })
                put("username", currentUser)
                put("fullName", prefs.getString("current_display_name", currentUser)?.ifBlank { currentUser } ?: currentUser)
                put("avatar", prefs.getString("current_avatar", "P") ?: "P")
                put("photoUri", prefs.getString("current_photo_uri", "") ?: "")
                put("hasPassword", false)
            }
            updater(newAcc)
            arr.put(newAcc)
            val finalU = newAcc.optString("username", currentUser)
            val finalDisplay = newAcc.optString("fullName", "").ifBlank { finalU }
            prefs.edit()
                .putString("current_user", finalU)
                .putString("current_display_name", finalDisplay)
                .putString("current_avatar", newAcc.optString("avatar", "P"))
                .putString("current_photo_uri", newAcc.optString("photoUri", ""))
                .putString("registered_users", arr.toString())
                .apply()
            SessionManager.setUserName(context, finalDisplay)
        }
    }

    private fun createStyledSheet(
        context: Context,
        scrollable: Boolean = false,
        pinnedDoneLabel: String? = null,
        onPinnedDone: (() -> Unit)? = null
    ): Pair<BottomSheetDialog, LinearLayout> =
        com.primeott.app.presentation.common.CineMaxUiKit.createCineMaxBottomSheet(
            context = context,
            cornerRadiusDp = 34f,
            scrollable = scrollable,
            pinnedDoneLabel = pinnedDoneLabel,
            onPinnedDone = onPinnedDone
        )

    /**
     * Applies 100% literal CineMaxDesignSystem surfaces, borders, SOLID vibrant 36dp/10dp badge icon boxes
     * with crisp white vectors, Guest Mode card, 3 Quick Shortcut tiles, and OLED/Dark + Halo screen glow.
     */
    private fun applyCineMaxAccountTheme(hostContext: Context, rootView: View) {
        val cm = com.primeott.app.presentation.common.CineMaxColors
        val cg = com.primeott.app.presentation.common.CineMaxGlass
        val cu = com.primeott.app.presentation.common.CineMaxUiKit
        cm.ensureLoaded(hostContext)
        val d = hostContext.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val scrollRoot = rootView.findViewById<View>(R.id.rootProfileSettings) ?: rootView
        scrollRoot.background = cg.screenBackgroundDrawable(hostContext, enableHaloGlow = true)
        rootView.findViewById<View>(R.id.profilePullToRefresh)?.setBackgroundColor(cm.background)

        // Screen Title ("حسابي")
        rootView.findViewById<TextView>(R.id.tvAccountScreenTitle)?.apply {
            setTextColor(cm.TextPrimary)
            typeface = cu.fontBold(hostContext)
        }

        // Guest Mode Hero Card (1:1 Screenshot 192908)
        rootView.findViewById<View>(R.id.cardGuestAuthHero)?.let { card ->
            card.background = cg.surfaceCardDrawable(hostContext, 24f)
            cu.clipRounded(card, 24f)
        }
        rootView.findViewById<View>(R.id.flGuestAvatarBadge)?.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(0xFF232328.toInt())
        }
        rootView.findViewById<TextView>(R.id.btnGuestCreateAccount)?.apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                cm.GlossyCtaGradient
            ).apply {
                cornerRadius = 999f * d
            }
            setTextColor(cm.GlossyCtaText)
            typeface = cu.fontBold(hostContext)
        }
        rootView.findViewById<TextView>(R.id.btnGuestSignIn)?.apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 999f * d
                setColor(cm.SurfaceElevated)
                setStroke(dp(1).coerceAtLeast(1), 0x26FFFFFF)
            }
            setTextColor(cm.TextPrimary)
            typeface = cu.fontBold(hostContext)
        }

        // Logged-in Profile Hero Card
        rootView.findViewById<View>(R.id.cardLoggedInProfileHero)?.let { card ->
            card.background = cg.surfaceCardDrawable(hostContext, 24f)
            cu.clipRounded(card, 24f)
        }

        // 3 CineMax Quick Shortcut Tiles (السجل | قوائمي | التحميلات)
        listOf(R.id.tileCardHistory, R.id.tileCardLibrary, R.id.tileCardDownloads).forEach { id ->
            rootView.findViewById<View>(id)?.let { tile ->
                tile.background = cg.surfaceCardDrawable(hostContext, 20f)
                cu.clipRounded(tile, 20f)
            }
        }
        listOf(R.id.ivQuickTileHistory, R.id.ivQuickTileLibrary, R.id.ivQuickTileDownloads).forEach { id ->
            rootView.findViewById<ImageView>(id)?.setColorFilter(cm.accentPrimary)
        }

        // Section Group Cards + Cinephile Hub + Section Headers + Logout
        listOf(R.id.cardGroupViewing, R.id.cardGroupApp, R.id.cardGroupAdvanced, R.id.cardCinephileStats).forEach { id ->
            rootView.findViewById<View>(id)?.let { card ->
                card.background = cg.surfaceCardDrawable(hostContext, 20f)
                cu.clipRounded(card, 20f)
            }
        }
        listOf(R.id.tvSettingsCatViewing, R.id.tvSettingsCatAppearance, R.id.tvSettingsCatAdvanced).forEach { id ->
            rootView.findViewById<TextView>(id)?.apply {
                setTextColor(cm.TextDim)
                textSize = 13f
                typeface = cu.fontBold(hostContext)
            }
        }

        rootView.findViewById<View>(R.id.btnLogoutFromProfile)?.let { child ->
            child.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 16f * d
                setColor(cm.BadgeDangerBg)
                setStroke(dp(1).coerceAtLeast(1), cm.BadgeDangerBorder)
            }
            (child as? TextView)?.apply {
                setTextColor(cm.BadgeDangerText)
                textSize = 14f
                typeface = cu.fontBold(hostContext)
            }
        }
        rootView.findViewById<TextView>(R.id.tvProfileFooterVersion)?.setTextColor(cm.TextDim)

        // Style each Settings Row's 36dp/10dp SOLID vibrant CineMax badge with crisp PURE WHITE vector icon
        val rowBadgeMap = mapOf(
            R.id.cardSectionStats to cm.BadgePurple,
            R.id.cardSectionPlayback to 0xFFEF4444.toInt(),
            R.id.cardSectionAudioNotif to 0xFFF59E0B.toInt(),
            R.id.cardSectionDownloads to cm.BadgeEmerald,
            R.id.cardSectionFriends to cm.BadgePink,
            R.id.cardSectionReyzoAi to cm.BadgeViolet,
            R.id.cardSectionNotifPrefs to 0xFFEF4444.toInt(),
            R.id.cardSectionUiDesignMode to cm.BadgePurple,
            R.id.cardSectionBottomBarStyle to cm.accentPrimary,
            R.id.cardSectionPersonalization to 0xFF6366F1.toInt(),
            R.id.cardSectionPrivacyLock to cm.BadgeEmerald,
            R.id.cardSectionAccount to cm.BadgeTeal,
            R.id.cardSectionLanguageApp to cm.BadgeSlate,
            R.id.cardSectionTelegramChannel to cm.BadgeSky,
            R.id.cardSectionSupport to cm.BadgeSlate
        )
        rowBadgeMap.forEach { (rowId, badgeColor) ->
            val row = rootView.findViewById<ViewGroup>(rowId) ?: return@forEach
            val iconFrame = (row.getChildAt(0) as? FrameLayout)
            if (iconFrame != null) {
                iconFrame.layoutParams = (iconFrame.layoutParams as? LinearLayout.LayoutParams)?.apply {
                    width = dp(36)
                    height = dp(36)
                }
                iconFrame.background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = 10f * d
                    setColor(badgeColor)
                }
                (iconFrame.getChildAt(0) as? ImageView)?.setColorFilter(Color.WHITE)
            }
        }

        // Style Edit button & @handle pill with CineMax Halo chip
        rootView.findViewById<View>(R.id.btnEditProfileInfo)?.background = cg.haloChipDrawable(hostContext, 999f)
        rootView.findViewById<View>(R.id.btnCopyFriendHandle)?.background = cg.haloChipDrawable(hostContext, 999f)
        listOf(R.id.btnProfileShareStory, R.id.btnProfileInviteVip, R.id.btnProfileTopPicks).forEach { id ->
            rootView.findViewById<View>(id)?.background = cg.surfaceCardDrawable(hostContext, 16f, cm.SurfaceElevated)
        }
        com.primeott.app.presentation.common.AppFontManager.applyToViewTree(rootView, hostContext)
    }

    fun bind(
        hostContext: Context,
        rootView: View,
        hostActivity: Activity?,
        isStandalone: Boolean,
        photoPickLauncher: ActivityResultLauncher<Intent>? = null
    ) {
        com.primeott.app.presentation.common.CineMaxColors.ensureLoaded(hostContext)
        val appDir = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(hostContext)
        rootView.layoutDirection = appDir
        rootView.findViewById<View>(R.id.rootProfileSettings)?.layoutDirection = appDir
        rootView.findViewById<View>(R.id.profileSettingsContent)?.layoutDirection = appDir
        applyCineMaxAccountTheme(hostContext, rootView)

        // Instant reactive theme updates (Dark / OLED / Halo / Clean / 6 Accents)
        val liveThemeListener: () -> Unit = {
            rootView.post {
                applyCineMaxAccountTheme(hostContext, rootView)
            }
        }
        com.primeott.app.presentation.common.CineMaxColors.addThemeChangeListener(liveThemeListener)
        rootView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                com.primeott.app.presentation.common.CineMaxColors.addThemeChangeListener(liveThemeListener)
            }
            override fun onViewDetachedFromWindow(v: View) {
                com.primeott.app.presentation.common.CineMaxColors.removeThemeChangeListener(liveThemeListener)
            }
        })

        val prefs = hostContext.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        val fontBold = com.primeott.app.presentation.common.AppFontManager.getBold(hostContext)
        val fontRegular = com.primeott.app.presentation.common.AppFontManager.getRegular(hostContext)
        fun dp(v: Int) = WatchRoomUtils.dp(hostContext, v)

        val btnBack = rootView.findViewById<View>(R.id.btnProfileBack)
        btnBack?.visibility = if (isStandalone) View.VISIBLE else View.GONE
        btnBack?.setOnClickListener { hostActivity?.finish() }

        val tvName = rootView.findViewById<TextView>(R.id.tvProfileDisplayName)
        val tvEmail = rootView.findViewById<TextView>(R.id.tvProfileEmailOrUsername)
        val tvAvatarEmoji = rootView.findViewById<TextView>(R.id.tvUserProfileAvatarEmoji)
        val ivPhoto = rootView.findViewById<ImageView>(R.id.ivUserProfilePhoto)
        val tvAccountPassAlertPill = rootView.findViewById<TextView>(R.id.tvAccountPassAlertPill)
        val tvSubAccountSecurity = rootView.findViewById<TextView>(R.id.tvSubAccountSecurity)
        val cardSectionReyzoAi = rootView.findViewById<View>(R.id.cardSectionReyzoAi)
        val tvSettingsAiQuotaBadge = rootView.findViewById<TextView>(R.id.tvSettingsAiQuotaBadge)
        val vSettingsAiQuotaFill = rootView.findViewById<View>(R.id.vSettingsAiQuotaFill)
        val vSettingsAiQuotaEmpty = rootView.findViewById<View>(R.id.vSettingsAiQuotaEmpty)
        val tvProfileFooterVersion = rootView.findViewById<TextView>(R.id.tvProfileFooterVersion)

        // Ensure floating bottom navigation bar never overlaps Logout on any phone / inset configuration
        val scrollTarget = rootView.findViewById<View>(R.id.rootProfileSettings) ?: rootView
        rootView.findViewById<View>(R.id.profileSettingsContent)?.let { contentCol ->
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scrollTarget) { _, insets ->
                val navBottom = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom
                val statusTop = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
                contentCol.setPadding(
                    contentCol.paddingLeft,
                    dp(16) + statusTop,
                    contentCol.paddingRight,
                    dp(156) + navBottom
                )
                insets
            }
        }

        // Tactile press bounce on key hero and CTA surfaces
        listOf(
            R.id.btnGuestCreateAccount,
            R.id.btnGuestSignIn,
            R.id.tileCardHistory,
            R.id.tileCardLibrary,
            R.id.tileCardDownloads,
            R.id.btnCopyFriendHandle,
            R.id.btnEditProfileInfo,
            R.id.cardSectionReyzoAi,
            R.id.btnLogoutFromProfile
        ).forEach { id ->
            rootView.findViewById<View>(id)?.let {
                com.primeott.app.presentation.common.AnimUtils.attachPressBounce(it)
            }
        }

        // Attach Android TV D-Pad focus highlights across all settings rows
        listOf(
            R.id.btnGuestCreateAccount,
            R.id.btnGuestSignIn,
            R.id.tileCardHistory,
            R.id.tileCardLibrary,
            R.id.tileCardDownloads,
            R.id.btnCopyFriendHandle,
            R.id.btnEditProfileInfo,
            R.id.tileQuickHistory,
            R.id.tileQuickFriends,
            R.id.cardSectionStats,
            R.id.cardSectionReyzoAi,
            R.id.cardSectionUiDesignMode,
            R.id.cardSectionBottomBarStyle,
            R.id.cardSectionPersonalization,
            R.id.cardSectionPrivacyLock,
            R.id.cardSectionPlayback,
            R.id.cardSectionAudioNotif,
            R.id.cardSectionDownloads,
            R.id.cardSectionNotifPrefs,
            R.id.cardSectionLanguageApp,
            R.id.cardSectionFriends,
            R.id.cardSectionAccount,
            R.id.cardSectionTelegramChannel,
            R.id.cardSectionSupport,
            R.id.btnLogoutFromProfile
        ).forEach { id ->
            rootView.findViewById<View>(id)?.let { v ->
                com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
                    view = v,
                    scaleOnFocus = 1.02f,
                    cornerRadiusDp = 14f,
                    makeFocusable = true
                )
            }
        }

        val tvStatFav = rootView.findViewById<TextView>(R.id.tvStatFavCount)
        val tvStatHistory = rootView.findViewById<TextView>(R.id.tvStatHistoryCount)
        val tvStatFriends = rootView.findViewById<TextView>(R.id.tvStatFriendsCount)
        val tvFriendsBadge = rootView.findViewById<TextView>(R.id.tvFriendsSummaryBadge)
        val tvFriendsReqPill = rootView.findViewById<TextView>(R.id.tvFriendsReqPill)
        val tvSubNotifPrefs = rootView.findViewById<TextView>(R.id.tvSubNotifPrefs)
        val tvSubPlayback = rootView.findViewById<TextView>(R.id.tvSubPlayback)
        val tvSubAudio = rootView.findViewById<TextView>(R.id.tvSubAudio)
        val tvSubDownloads = rootView.findViewById<TextView>(R.id.tvSubDownloads)
        val tvSubLang = rootView.findViewById<TextView>(R.id.tvSubLang)
        val tvSubSupport = rootView.findViewById<TextView>(R.id.tvSubSupport)

        val cu = com.primeott.app.presentation.common.CineMaxUiKit
        val cm = com.primeott.app.presentation.common.CineMaxColors
        val cg = com.primeott.app.presentation.common.CineMaxGlass

        fun makeActionPairRow(
            cancelLabel: String,
            primaryLabel: String,
            destructive: Boolean = false,
            onCancel: () -> Unit,
            onPrimary: () -> Unit
        ): LinearLayout {
            return LinearLayout(hostContext).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = appDir
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
                addView(cu.makeButton(hostContext, cancelLabel, primary = false, heightDp = 46, onClick = onCancel).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(10) }
                })
                addView(cu.makeButton(hostContext, primaryLabel, primary = !destructive, destructive = destructive, heightDp = 46, onClick = onPrimary).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(46), 1.35f)
                })
            }
        }

        val appUiLang = SessionManager.getLanguage(hostContext)
        fun pTr(ar: String, fr: String, en: String) = when (appUiLang) {
            "ar" -> ar; "fr" -> fr; else -> en
        }

        val refreshProfileHeader = {
            val acc = getCurrentAccountObject(prefs)
            val isGuest = prefs.getBoolean("is_guest", false)

            // Toggle CineMax Guest Mode Card vs Logged-in Profile Card
            rootView.findViewById<View>(R.id.cardGuestAuthHero)?.visibility = if (isGuest) View.VISIBLE else View.GONE
            rootView.findViewById<View>(R.id.cardLoggedInProfileHero)?.visibility = if (isGuest) View.GONE else View.VISIBLE
            rootView.findViewById<View>(R.id.cardCinephileStats)?.visibility = if (isGuest) View.GONE else View.VISIBLE
            rootView.findViewById<View>(R.id.btnLogoutFromProfile)?.visibility = if (isGuest) View.GONE else View.VISIBLE

            // Localize Top Header, Guest Card & Section Headers (1:1 CineMax)
            rootView.findViewById<TextView>(R.id.tvAccountScreenTitle)?.text =
                pTr("حسابي", "Mon compte", "Account")
            rootView.findViewById<TextView>(R.id.tvGuestHeroTitle)?.text =
                pTr("لم تسجّل الدخول", "Non connecté", "Not signed in")
            rootView.findViewById<TextView>(R.id.tvGuestHeroSubtitle)?.text = pTr(
                "سجّل الدخول لتفعيل المفضلة والتقييم ومزامنة السجل مع حسابك",
                "Connectez-vous pour synchroniser vos favoris, vos listes et votre historique",
                "Sign in to enable favorites, ratings, and cloud history sync"
            )
            rootView.findViewById<TextView>(R.id.btnGuestCreateAccount)?.text =
                pTr("إنشاء حساب", "Créer un compte", "Create account")
            rootView.findViewById<TextView>(R.id.btnGuestSignIn)?.text =
                pTr("تسجيل الدخول", "Se connecter", "Sign in")

            rootView.findViewById<TextView>(R.id.tvSettingsCatViewing)?.text =
                pTr("المشاهدة", "Lecture", "Viewing")
            rootView.findViewById<TextView>(R.id.tvSettingsCatAppearance)?.text =
                pTr("التطبيق", "Application", "App")
            rootView.findViewById<TextView>(R.id.tvSettingsCatAdvanced)?.text =
                pTr("متقدم", "Avancé", "Advanced")

            rootView.findViewById<TextView>(R.id.tvTitleStats)?.text =
                pTr("إحصاءاتك", "Vos statistiques", "Your Stats")
            rootView.findViewById<TextView>(R.id.tvSubStats)?.text = pTr(
                "وقتك وعاداتك وتصنيفاتك من السجل كله",
                "Votre temps, vos habitudes et vos genres",
                "Your watch time, habits & favorite genres"
            )
            rootView.findViewById<TextView>(R.id.tvTitlePlayback)?.text =
                pTr("المشغّل", "Lecteur", "Player")
            rootView.findViewById<TextView>(R.id.tvTitleDownloadsSettings)?.text =
                pTr("إعدادات التحميلات", "Paramètres téléchargements", "Download Settings")
            rootView.findViewById<TextView>(R.id.tvTitlePrivacyLock)?.text =
                pTr("القفل والخصوصية", "Verrouillage et confidentialité", "Privacy & Lock")

            val displayName = acc?.optString("fullName")?.takeIf { it.isNotEmpty() }
                ?: prefs.getString("current_display_name", null)?.takeIf { it.isNotEmpty() }
                ?: acc?.optString("username")?.takeIf { it.isNotEmpty() }
                ?: prefs.getString("current_user", null)?.takeIf { it.isNotEmpty() }
                ?: hostContext.getString(R.string.common_guest_mode)
            val email = acc?.optString("email")?.takeIf { it.isNotEmpty() }
                ?: prefs.getString("current_email", "") ?: ""
            val avatar = acc?.optString("avatar")?.takeIf { it.isNotEmpty() }
                ?: displayName.trim().take(1).uppercase(Locale.getDefault()).ifEmpty { "R" }
            val hasPassword = acc?.optBoolean("hasPassword", true) ?: true

            val isVerified = !isGuest && com.primeott.app.presentation.common.VerifiedBadgeHelper.isCurrentUserVerified(hostContext)
            val verifiedBadge = if (isVerified) com.primeott.app.presentation.common.VerifiedBadgeHelper.getCurrentUserBadge(hostContext) else ""
            com.primeott.app.presentation.common.VerifiedBadgeHelper.applyNameWithBadge(
                tvName,
                displayName,
                isVerified,
                verifiedBadge,
                sizeDp = 19
            )
            rootView.findViewById<TextView>(R.id.tvProfileVerifiedPill)?.let { pill ->
                if (isVerified) {
                    val style = com.primeott.app.presentation.common.VerifiedBadgeHelper.normalizeBadge(verifiedBadge)
                    val (bgHex, strokeHex, textHex) = when (style) {
                        "staff" -> Triple("#28E50914", "#66E50914", "#FF8A93")
                        "gold" -> Triple("#28F59E0B", "#66F59E0B", "#FCD34D")
                        else -> Triple("#281D9BF0", "#661D9BF0", "#7DD3FC")
                    }
                    com.primeott.app.presentation.common.VerifiedBadgeHelper.applyNameWithBadge(
                        pill,
                        com.primeott.app.presentation.common.VerifiedBadgeHelper.badgeLabel(hostContext, style),
                        true,
                        style,
                        sizeDp = 13
                    )
                    pill.setTextColor(Color.parseColor(textHex))
                    pill.background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = dp(999).toFloat()
                        setColor(Color.parseColor(bgHex))
                        setStroke(dp(1), Color.parseColor(strokeHex))
                    }
                    pill.visibility = View.VISIBLE
                } else {
                    pill.visibility = View.GONE
                }
            }
            val friendHandle = FriendsManager.getCurrentUserKey(hostContext)
            tvEmail?.text = if (isGuest) hostContext.getString(R.string.common_guest_mode) else "@$friendHandle"

            val fallbackInitial = if (avatar == "👑" || avatar.isBlank()) {
                displayName.trim().take(1).uppercase(Locale.getDefault()).ifEmpty { "R" }
            } else avatar
            AvatarStorageHelper.loadAvatarInto(
                context = hostContext,
                userKey = friendHandle,
                ivPhoto = ivPhoto,
                tvFallback = tvAvatarEmoji,
                fallbackText = fallbackInitial
            )

            val isGoogleNoPass = !isGuest && !hasPassword && email.contains("@") && !email.endsWith("@royaltv.local")
            tvAccountPassAlertPill?.visibility = if (isGoogleNoPass) View.VISIBLE else View.GONE
            tvSubAccountSecurity?.text = if (isGoogleNoPass) {
                hostContext.getString(R.string.profile_create_pass_google)
            } else {
                hostContext.getString(R.string.profile_sec_account_sub)
            }

            // REYZO AI VIP shortcut visibility & live daily quota
            cardSectionReyzoAi?.visibility = if (SessionManager.AI_ENABLED) View.VISIBLE else View.GONE
            fun updateAiQuotaBar(remaining: Int, limit: Int) {
                val safeLimit = limit.coerceAtLeast(1)
                val pct = ((remaining.toFloat() / safeLimit.toFloat()) * 100f).coerceIn(0f, 100f)
                (vSettingsAiQuotaFill?.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                    lp.weight = pct
                    vSettingsAiQuotaFill.layoutParams = lp
                }
                (vSettingsAiQuotaEmpty?.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                    lp.weight = (100f - pct).coerceAtLeast(0f)
                    vSettingsAiQuotaEmpty.layoutParams = lp
                }
            }
            if (SessionManager.AI_ENABLED) {
                tvSettingsAiQuotaBadge?.text = "${SessionManager.AI_DAILY_LIMIT}/${SessionManager.AI_DAILY_LIMIT}"
                updateAiQuotaBar(SessionManager.AI_DAILY_LIMIT, SessionManager.AI_DAILY_LIMIT)
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                    val q = runCatching { com.primeott.app.data.repository.ReyzoAiRepository.fetchQuota(hostContext) }.getOrNull()
                    if (q != null) {
                        tvSettingsAiQuotaBadge?.text = "${q.remaining}/${q.limit}"
                        updateAiQuotaBar(q.remaining, q.limit)
                    }
                }
            }

            // Refresh live stats & 3 CineMax Quick Shortcut Tiles
            val favCount = SessionManager.getFavoriteIds(hostContext).size
            val histCount = SessionManager.getWatchHistoryList(hostContext).size
            tvStatFav?.text = "$favCount"
            tvStatHistory?.text = "$histCount"

            rootView.findViewById<TextView>(R.id.tvQuickTileHistoryTitle)?.text = pTr("السجل", "Historique", "History")
            rootView.findViewById<TextView>(R.id.tvQuickTileHistorySub)?.text = if (histCount > 0) {
                pTr("$histCount مشاهدات", "$histCount vus", "$histCount watched")
            } else {
                pTr("آخر ما شاهدته", "Récemment vu", "Recently watched")
            }
            rootView.findViewById<TextView>(R.id.tvQuickTileLibraryTitle)?.text = pTr("قوائمي", "Mes listes", "My Lists")
            rootView.findViewById<TextView>(R.id.tvQuickTileLibrarySub)?.text = when {
                isGuest -> pTr("سجّل الدخول", "Se connecter", "Sign in")
                favCount > 0 -> pTr("$favCount محفوظ", "$favCount favoris", "$favCount saved")
                else -> pTr("لا شيء بعد", "Rien encore", "Nothing yet")
            }
            rootView.findViewById<TextView>(R.id.tvQuickTileDownloadsTitle)?.text = pTr("التحميلات", "Téléchargements", "Downloads")

            // Populate Cinephile Stats & Earned Badges Card
            val cineStats = SessionManager.computeCinephileStats(hostContext)
            val langCode = SessionManager.getLanguage(hostContext)
            rootView.findViewById<TextView>(R.id.tvCinephileTitle)?.text = when (langCode) {
                "fr" -> "Espace Cinéphile"
                "en" -> "Cinephile Hub"
                else -> "ملفك السينمائي"
            }
            rootView.findViewById<TextView>(R.id.tvCinephileSubtitle)?.text = when (langCode) {
                "fr" -> "Synchronisation Cloud • Voir mon profil"
                "en" -> "Cloud Sync • Tap to preview profile"
                else -> "مزامنة سحابية • اضغط لمعاينة ملفك"
            }
            val watchTimeText = if (cineStats.totalWatchMinutes >= 60) {
                val hrs = cineStats.totalWatchMinutes / 60
                val remM = cineStats.totalWatchMinutes % 60
                if (remM > 0) "${hrs}h ${remM}m" else "${hrs}h"
            } else {
                "${cineStats.totalWatchMinutes}m"
            }
            rootView.findViewById<TextView>(R.id.tvCinephileWatchTime)?.text = watchTimeText
            rootView.findViewById<LinearLayout>(R.id.llCinephileBadgesRow)?.let { badgesRow ->
                badgesRow.removeAllViews()
                cineStats.badges.forEach { label ->
                    badgesRow.addView(TextView(hostContext).apply {
                        text = label
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 10.5f
                        typeface = fontRegular ?: Typeface.DEFAULT
                        background = android.graphics.drawable.GradientDrawable().apply {
                            cornerRadius = 999f
                            setColor(Color.parseColor("#12FFFFFF"))
                            setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                        }
                        setPadding(dp(10), dp(4), dp(10), dp(4))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                    })
                }
            }

            val dlRecords = SessionManager.getDownloadedMovies(hostContext)
                .filter { MovieDownloadManager.isRecordPlayable(hostContext, it) }
            val activeDlCount = MovieDownloadManager.activeDownloads.value.values.count {
                it.status == DownloadStatus.PREPARING || it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.MERGING
            }
            rootView.findViewById<TextView>(R.id.tvQuickTileDownloadsSub)?.text = when {
                activeDlCount > 0 -> pTr("جارٍ ($activeDlCount)", "En cours ($activeDlCount)", "Active ($activeDlCount)")
                dlRecords.isNotEmpty() -> pTr("${dlRecords.size} محفوظ", "${dlRecords.size} prêts", "${dlRecords.size} ready")
                else -> pTr("لا شيء بعد", "Rien encore", "Nothing yet")
            }
            val dlPrefs = hostContext.getSharedPreferences("cmx_dl", Context.MODE_PRIVATE)
            val wifiOnlyDl = dlPrefs.getBoolean("wifi_only", true)
            val maxGb = dlPrefs.getInt("max_gb", 0)
            tvSubDownloads?.text = when {
                activeDlCount > 0 -> "${hostContext.getString(R.string.dl_in_progress_short)} ($activeDlCount) · ${dlRecords.size}"
                else -> {
                    val netTxt = if (wifiOnlyDl) pTr("Wi-Fi فقط", "Wi-Fi uniquement", "Wi-Fi only") else pTr("أي شبكة", "Tout réseau", "Any network")
                    val capTxt = if (maxGb <= 0) pTr("بلا حد", "Illimité", "No limit") else "${maxGb} GB"
                    "$netTxt · $capTxt"
                }
            }

            // Live Player subtitle from cmx_player prefs (CineMax Player Sheet)
            val playerPrefs = hostContext.getSharedPreferences("cmx_player", Context.MODE_PRIVATE)
            val qMode = playerPrefs.getString("quality_mode", "auto") ?: "auto"
            tvSubPlayback?.text = when (qMode) {
                "highest" -> pTr("أعلى جودة", "Maximale", "Highest")
                "1080" -> "1080p"
                "720" -> "720p"
                "480" -> "480p"
                "lowest" -> pTr("أقل جودة", "Minimale", "Lowest")
                else -> pTr("تلقائي", "Automatique", "Auto")
            }

            // Live Privacy & Lock subtitle from cmx_lock prefs
            val lockPrefs = hostContext.getSharedPreferences("cmx_lock", Context.MODE_PRIVATE)
            val lockMode = lockPrefs.getString("mode", "none") ?: "none"
            val hideRecents = lockPrefs.getBoolean("recent", false)
            rootView.findViewById<TextView>(R.id.tvSubPrivacyLock)?.text = when {
                lockMode == "biometric" -> pTr("بصمة / قفل الجهاز", "Biométrie", "Biometric lock")
                lockMode == "pin" -> pTr("رمز PIN مفعّل", "Code PIN actif", "PIN lock enabled")
                hideRecents -> pTr("إخفاء في التطبيقات الأخيرة", "Masqué dans Récents", "Hidden in recents")
                else -> pTr("بلا قفل", "Sans verrouillage", "No lock")
            }

            // Notification Preferences live subtitle
            val nc = com.primeott.app.presentation.common.ReyzoNotificationCenter
            tvSubNotifPrefs?.text = when {
                !nc.isMasterEnabled(hostContext) -> hostContext.getString(R.string.settings_notif_sub_off)
                !nc.hasSystemPermission(hostContext) -> hostContext.getString(R.string.settings_notif_sub_perm)
                else -> {
                    val enabledCats = listOf(
                        nc.isAdminAlertsEnabled(hostContext),
                        nc.isRoomInvitesEnabled(hostContext),
                        nc.isFriendRequestsEnabled(hostContext)
                    ).count { it }
                    hostContext.getString(R.string.settings_notif_sub_on, enabledCats)
                }
            }

            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                val snap = FriendsManager.fetchFriendsData(hostContext)
                tvStatFriends?.text = "${snap.friends.size}"
                val reqCount = snap.incomingRequests.size
                if (reqCount > 0) {
                    tvFriendsBadge?.text = hostContext.getString(R.string.profile_friends_summary, snap.friends.size, reqCount)
                    tvFriendsReqPill?.visibility = View.VISIBLE
                    tvFriendsReqPill?.text = "$reqCount"
                } else {
                    tvFriendsBadge?.text = if (snap.friends.isNotEmpty()) {
                        hostContext.getString(R.string.profile_friends_count_only, snap.friends.size)
                    } else {
                        hostContext.getString(R.string.profile_card_friends_sub)
                    }
                    tvFriendsReqPill?.visibility = View.GONE
                }
            }

            val voice = acc?.optBoolean("voiceClear", true) ?: true
            val autoAudio = acc?.optBoolean("autoAudio", true) ?: true
            tvSubAudio?.text = hostContext.getString(
                if (voice && autoAudio) R.string.profile_sec_audio_on else R.string.profile_sec_audio_custom
            )

            val lang = SessionManager.getLanguage(hostContext)
            tvSubLang?.text = when (lang) { "fr" -> "Français"; "en" -> "English"; else -> "العربية" }
            val vName = com.primeott.app.BuildConfig.VERSION_NAME
            tvSubSupport?.text = pTr("الإصدار $vName", "Version $vName", "Version $vName")
            tvProfileFooterVersion?.text = pTr(
                "REYZO TV للهاتف · الإصدار $vName",
                "REYZO TV Mobile · Version $vName",
                "REYZO TV Mobile · Version $vName"
            )
        }
        refreshProfileHeader()

        // Custom Reyzo Pull-to-Refresh Loader on Account / Settings screen (zero default spinner)
        rootView.findViewById<com.primeott.app.presentation.common.ReyzoPullToRefreshLayout>(R.id.profilePullToRefresh)?.let { ptr ->
            ptr.setOnRefreshListener {
                CoroutineScope(Dispatchers.Main).launch {
                    runCatching {
                        OttRepository.syncWithCloudflare(SessionManager.getLanguage(hostContext), forceRefresh = true)
                    }
                    refreshProfileHeader()
                    applyCineMaxAccountTheme(hostContext, rootView)
                    ptr.finishRefreshing()
                }
            }
        }

        // Guest Mode CTA buttons (1:1 CineMax)
        rootView.findViewById<View>(R.id.btnGuestCreateAccount)?.setOnClickListener {
            hostContext.startActivity(Intent(hostContext, RegisterActivity::class.java))
        }
        rootView.findViewById<View>(R.id.btnGuestSignIn)?.setOnClickListener {
            hostContext.startActivity(Intent(hostContext, LoginActivity::class.java).apply {
                putExtra("force_login", true)
            })
        }

        // Stats Row ("إحصاءاتك")
        rootView.findViewById<View>(R.id.cardSectionStats)?.setOnClickListener {
            val isGuest = prefs.getBoolean("is_guest", false)
            if (isGuest) {
                hostContext.startActivity(Intent(hostContext, LoginActivity::class.java).apply {
                    putExtra("force_login", true)
                })
            } else {
                val handle = FriendsManager.getCurrentUserKey(hostContext)
                if (handle.isNotBlank()) {
                    com.primeott.app.presentation.common.PublicProfileSheet.show(hostContext, handle)
                }
            }
        }

        // Privacy & Lock Row ("القفل والخصوصية") -> CineMax Privacy & Lock Sheet
        rootView.findViewById<View>(R.id.cardSectionPrivacyLock)?.setOnClickListener {
            cu.showPrivacyLockBottomSheet(hostContext) {
                refreshProfileHeader()
            }
        }

        // Appearance Row (Literal CineMax Appearance: Halo/Clean + Dark/OLED + 6 Accents)
        rootView.findViewById<TextView>(R.id.tvTitleUiDesignMode)?.text =
            pTr("المظهر", "Apparence", "Appearance")
        val tvSubUiDesignMode = rootView.findViewById<TextView>(R.id.tvSubUiDesignMode)
        fun refreshAppearanceSub() {
            val styleLbl = if (cm.isHaloStyle) pTr("هالة", "Halo", "Halo") else pTr("صافي", "Épuré", "Clean")
            val modeLbl = if (cm.isOled) pTr("أسود OLED", "OLED", "OLED") else pTr("داكن", "Sombre", "Dark")
            val accLbl = cm.currentAccent.localizedName(hostContext)
            tvSubUiDesignMode?.text = "$styleLbl · $accLbl · $modeLbl"
        }
        refreshAppearanceSub()

        rootView.findViewById<TextView>(R.id.tvTitleBottomBarStyle)?.text =
            pTr("شريط التنقل السفلي", "Barre de navigation", "Bottom Navigation Bar")
        val tvSubBottomBar = rootView.findViewById<TextView>(R.id.tvSubBottomBarStyle)
        tvSubBottomBar?.text = com.primeott.app.presentation.common.BottomBarStyleManager.getDisplayName(hostContext)

        rootView.findViewById<View>(R.id.cardSectionUiDesignMode)?.apply {
            com.primeott.app.presentation.common.AnimUtils.attachPressBounce(this)
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.02f, 12f, true)
            setOnClickListener {
                val (sheet, body) = createStyledSheet(
                    context = hostContext,
                    scrollable = true,
                    pinnedDoneLabel = pTr("تم", "Terminé", "Done")
                )
                body.addView(
                    cu.makeSheetHeader(
                        context = hostContext,
                        title = pTr("المظهر ولون الواجهة", "Apparence et thème", "Appearance & Theme"),
                        subtitle = pTr(
                            "الأسلوب، الوضع، وستة ألوان سينمائية فورية",
                            "Style, mode et 6 thèmes de couleurs instantanés",
                            "Style, mode, and 6 instant cinema accent themes"
                        ),
                        onClose = { sheet.dismiss() }
                    )
                )
                body.addView(
                    cu.buildAppearanceSectionCard(hostContext) {
                        refreshAppearanceSub()
                        applyCineMaxAccountTheme(hostContext, rootView)
                    }
                )
                sheet.show()
            }
        }

        rootView.findViewById<TextView>(R.id.tvTitlePersonalization)?.text =
            pTr("تخصيص تجربة التطبيق", "Personnalisation de l'app", "App Personalization")
        val tvSubPersonalization = rootView.findViewById<TextView>(R.id.tvSubPersonalization)
        fun refreshPersonalizationSub() {
            val aiOn = com.primeott.app.data.local.UserPreferencesManager.isShowFloatingAiOrb(hostContext)
            val autoNext = com.primeott.app.data.local.UserPreferencesManager.isAutoPlayNextEpisode(hostContext)
            val startTab = com.primeott.app.data.local.UserPreferencesManager.getPreferredStartTab(hostContext)
            val startLbl = when (startTab) {
                "LIBRARY" -> pTr("المكتبة", "Bibliothèque", "Library")
                "LIVE" -> pTr("مباشر", "Live TV", "Live TV")
                else -> pTr("الرئيسية", "Accueil", "Home")
            }
            tvSubPersonalization?.text = pTr(
                "البداية: $startLbl · AI ${if (aiOn) "مفعّل" else "مخفي"} · التالي تلقائياً ${if (autoNext) "✓" else "✕"}",
                "Départ : $startLbl · AI ${if (aiOn) "Actif" else "Masqué"} · Auto-Next ${if (autoNext) "✓" else "✕"}",
                "Start: $startLbl · Floating AI ${if (aiOn) "On" else "Off"} · Auto-Next ${if (autoNext) "On" else "Off"}"
            )
        }
        refreshPersonalizationSub()

        rootView.findViewById<View>(R.id.cardSectionBottomBarStyle)?.apply {
            com.primeott.app.presentation.common.AnimUtils.attachPressBounce(this)
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.02f, 12f, true)
            setOnClickListener {
                com.primeott.app.presentation.common.BottomBarStyleManager.showBottomBarPickerSheet(hostContext) { chosenId ->
                    tvSubBottomBar?.text = com.primeott.app.presentation.common.BottomBarStyleManager.getDisplayName(hostContext, chosenId)
                }
            }
        }

        rootView.findViewById<View>(R.id.cardSectionPersonalization)?.apply {
            com.primeott.app.presentation.common.AnimUtils.attachPressBounce(this)
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.02f, 12f, true)
            setOnClickListener {
                val d = hostContext.resources.displayMetrics.density
                val (sheet, body) = createStyledSheet(
                    context = hostContext,
                    scrollable = true,
                    pinnedDoneLabel = pTr("تم", "Terminé", "Done")
                )
                body.addView(
                    cu.makeSheetHeader(
                        context = hostContext,
                        title = pTr("تخصيص تجربة التطبيق", "Personnalisation de l'app", "App Personalization"),
                        subtitle = pTr(
                            "تحكم بسلوك الواجهة والذكاء الاصطناعي واهتماماتك السينمائية",
                            "Personnalisez l'interface, la lecture et vos goûts REYZO AI",
                            "Tailor navigation, playback & your REYZO AI recommendations"
                        ),
                        onClose = { sheet.dismiss() }
                    )
                )

                val (switchWrap, switchCard) = cu.makeSettingsSection(hostContext, pTr("المشغّل والتجربة", "Lecture & expérience", "Playback & Experience"))
                switchCard.addView(
                    cu.makeSettingsToggleRow(
                        context = hostContext,
                        title = pTr("زر REYZO AI العائم", "Bouton flottant REYZO AI", "Floating REYZO AI Orb"),
                        subtitle = pTr("إظهار أو إخفاء الكرة العائمة للمساعد الذكي", "Afficher l'assistant IA flottant sur l'écran", "Show or hide the quick-access floating AI orb"),
                        checked = com.primeott.app.data.local.UserPreferencesManager.isShowFloatingAiOrb(hostContext)
                    ) { enabled ->
                        com.primeott.app.data.local.UserPreferencesManager.setShowFloatingAiOrb(hostContext, enabled)
                        (hostActivity as? com.primeott.app.MainActivity)?.ensureBottomNavState()
                        refreshPersonalizationSub()
                    }
                )
                switchCard.addView(cu.makeSettingsDivider(hostContext))
                switchCard.addView(
                    cu.makeSettingsToggleRow(
                        context = hostContext,
                        title = pTr("التشغيل التلقائي للحلقة التالية", "Lecture auto de l'épisode suivant", "Auto-Play Next Episode"),
                        subtitle = pTr("الانتقال السلس للحلقة التالية في المسلسلات", "Enchaîner automatiquement l'épisode suivant", "Automatically queue and transition to the next episode"),
                        checked = com.primeott.app.data.local.UserPreferencesManager.isAutoPlayNextEpisode(hostContext)
                    ) { enabled ->
                        com.primeott.app.data.local.UserPreferencesManager.setAutoPlayNextEpisode(hostContext, enabled)
                        refreshPersonalizationSub()
                    }
                )
                body.addView(switchWrap)

                // Start Page — CineMax Segmented TabBar
                body.addView(TextView(hostContext).apply {
                    text = pTr("صفحة البداية الافتراضية", "Page de démarrage", "Default Start Page")
                    setTextColor(cm.TextDim)
                    textSize = 13f
                    typeface = fontBold
                    setPadding(dp(6), 0, dp(6), dp(8))
                })
                val startChoices = listOf(
                    "HOME" to pTr("الرئيسية", "Accueil", "Home"),
                    "LIBRARY" to pTr("المكتبة", "Bibliothèque", "Library"),
                    "LIVE" to pTr("مباشر", "Live TV", "Live TV")
                )
                val curStartCode = com.primeott.app.data.local.UserPreferencesManager.getPreferredStartTab(hostContext)
                val initialStartIdx = startChoices.indexOfFirst { it.first == curStartCode }.coerceAtLeast(0)
                val segTabs = cu.makeSegmentedTabBar(
                    context = hostContext,
                    tabs = startChoices.map { it.second },
                    selectedIndex = initialStartIdx
                ) { idx ->
                    val chosen = startChoices.getOrNull(idx)?.first ?: "HOME"
                    com.primeott.app.data.local.UserPreferencesManager.setPreferredStartTab(hostContext, chosen)
                    refreshPersonalizationSub()
                }
                (segTabs.layoutParams as? LinearLayout.LayoutParams)?.bottomMargin = dp(16)
                body.addView(segTabs)

                // Editable AI Favorite Genres (CineMax 14dp Filter Chips)
                body.addView(TextView(hostContext).apply {
                    text = pTr("اهتماماتك لـ AI Picked For You", "Vos genres pour AI Picked For You", "Your AI Picked For You Interests")
                    setTextColor(cm.TextDim)
                    textSize = 13f
                    typeface = fontBold
                    setPadding(dp(6), 0, dp(6), dp(8))
                })
                val genreDefs = listOf(
                    "action" to pTr("أكشن", "Action", "Action"),
                    "scifi" to pTr("خيال علمي", "Sci-Fi", "Sci-Fi"),
                    "thriller" to pTr("إثارة وغموض", "Thriller", "Thriller"),
                    "comedy" to pTr("كوميديا", "Comédie", "Comedy"),
                    "drama" to pTr("دراما", "Drame", "Drama"),
                    "horror" to pTr("رعب", "Horreur", "Horror"),
                    "romance" to pTr("رومانسي", "Romance", "Romance"),
                    "anime" to pTr("أنمي", "Anime", "Anime"),
                    "family" to pTr("عائلي", "Famille", "Family"),
                    "documentary" to pTr("وثائقي", "Documentaire", "Docs")
                )
                val selectedGenres = com.primeott.app.data.local.UserPreferencesManager.getFavoriteGenres(hostContext).toMutableSet()
                val genresHost = LinearLayout(hostContext).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(12)
                    }
                }
                fun rebuildGenresGrid() {
                    genresHost.removeAllViews()
                    genreDefs.chunked(3).forEach { chunk ->
                        val r = LinearLayout(hostContext).apply {
                            orientation = LinearLayout.HORIZONTAL
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                                bottomMargin = dp(8)
                            }
                        }
                        chunk.forEachIndexed { idx, (key, lbl) ->
                            val isSel = selectedGenres.contains(key)
                            r.addView(TextView(hostContext).apply {
                                text = lbl
                                setTextColor(if (isSel) Color.WHITE else cm.TextSecondary)
                                textSize = 12.5f
                                typeface = if (isSel) fontBold else fontRegular
                                gravity = Gravity.CENTER
                                background = if (isSel) {
                                    cg.accentSurfaceDrawable(hostContext, 14f)
                                } else {
                                    android.graphics.drawable.GradientDrawable().apply {
                                        cornerRadius = 14f * d
                                        setColor(0x12FFFFFF)
                                        setStroke(dp(1).coerceAtLeast(1), 0x1FFFFFFF)
                                    }
                                }
                                setPadding(dp(8), dp(10), dp(8), dp(10))
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                                    if (idx > 0) marginStart = dp(8)
                                }
                                setOnClickListener {
                                    if (selectedGenres.contains(key)) selectedGenres.remove(key) else selectedGenres.add(key)
                                    com.primeott.app.data.local.UserPreferencesManager.setFavoriteGenres(hostContext, selectedGenres)
                                    com.primeott.app.data.repository.ReyzoAiRepository.invalidateForYouCache(hostContext)
                                    rebuildGenresGrid()
                                }
                            })
                        }
                        genresHost.addView(r)
                    }
                }
                rebuildGenresGrid()
                body.addView(genresHost)
                sheet.show()
            }
        }

        cardSectionReyzoAi?.setOnClickListener {
            com.primeott.app.presentation.common.NavTransitions.startActivitySlideForward(
                hostContext,
                com.primeott.app.presentation.ai.ReyzoAiActivity.createIntent(hostContext)
            )
        }

        // Tapping Cinephile Header previews your own Public Cinematic Profile
        rootView.findViewById<View>(R.id.rowCinephileHeader)?.setOnClickListener {
            val isGuest = prefs.getBoolean("is_guest", false)
            if (!isGuest) {
                val handle = FriendsManager.getCurrentUserKey(hostContext)
                if (handle.isNotBlank()) {
                    com.primeott.app.presentation.common.PublicProfileSheet.show(hostContext, handle)
                }
            }
        }

        // v4.0.1 Redesigned Bento Tiles: Story 9:16 • Invite (Blue Verified Badge) • Top 3 Picks
        val v4Lang = SessionManager.getLanguage(hostContext)
        rootView.findViewById<TextView>(R.id.tvTileStoryLabel)?.text = when (v4Lang) {
            "fr" -> "Story 9:16"
            "en" -> "Story 9:16"
            else -> "بطاقة Story"
        }
        rootView.findViewById<TextView>(R.id.tvTileInviteLabel)?.text = when (v4Lang) {
            "fr" -> "Parrainer"
            "en" -> "Invite"
            else -> "دعوة وتوثيق"
        }
        rootView.findViewById<TextView>(R.id.tvTileTop3Label)?.text = when (v4Lang) {
            "fr" -> "Top 3"
            "en" -> "Top 3"
            else -> "أفضل 3"
        }
        rootView.findViewById<View>(R.id.btnProfileShareStory)?.apply {
            com.primeott.app.presentation.common.AnimUtils.attachPressBounce(this)
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.04f, 12f, true)
            setOnClickListener {
                com.primeott.app.presentation.common.ReyzoWrappedAndReferralSheet.generateAndShareWrappedStoryCard(hostContext)
            }
        }
        rootView.findViewById<View>(R.id.btnProfileInviteVip)?.apply {
            com.primeott.app.presentation.common.AnimUtils.attachPressBounce(this)
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.04f, 12f, true)
            setOnClickListener {
                com.primeott.app.presentation.common.ReyzoWrappedAndReferralSheet.showInviteAndEarnSheet(hostContext)
            }
        }
        rootView.findViewById<View>(R.id.btnProfileTopPicks)?.apply {
            com.primeott.app.presentation.common.AnimUtils.attachPressBounce(this)
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.04f, 12f, true)
            setOnClickListener {
                com.primeott.app.presentation.common.PublicProfileSheet.showTopPicksEditor(hostContext)
            }
        }

        // Copy @handle pill
        rootView.findViewById<View>(R.id.btnCopyFriendHandle)?.setOnClickListener {
            val handle = FriendsManager.getCurrentUserKey(hostContext)
            val cb = hostContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText("PrimeHandle", handle))
            Toast.makeText(hostContext, hostContext.getString(R.string.profile_handle_copied, handle), Toast.LENGTH_SHORT).show()
        }

        fun showCreateOrChangePasswordSheet(isCreatingFirstTime: Boolean) {
            val acc = getCurrentAccountObject(prefs)
            val currentEmail = acc?.optString("email") ?: prefs.getString("current_email", "") ?: ""
            val currentUsername = acc?.optString("username") ?: prefs.getString("current_user", "") ?: ""

            val (sheet, root) = createStyledSheet(hostContext)
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(if (isCreatingFirstTime) R.string.profile_pass_set_title else R.string.profile_pass_change_title),
                    subtitle = hostContext.getString(R.string.profile_pass_sub, currentUsername),
                    onClose = { sheet.dismiss() }
                )
            )
            val etPass1 = cu.makeInputField(hostContext, hostContext.getString(R.string.profile_pass_new_hint), isPassword = true).apply {
                (layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(10)
            }
            val etPass2 = cu.makeInputField(hostContext, hostContext.getString(R.string.profile_pass_confirm_hint), isPassword = true)
            root.addView(etPass1)
            root.addView(etPass2)

            root.addView(
                makeActionPairRow(
                    cancelLabel = hostContext.getString(R.string.common_cancel),
                    primaryLabel = hostContext.getString(R.string.profile_pass_save_btn),
                    onCancel = { sheet.dismiss() },
                    onPrimary = {
                        val p1 = etPass1.text.toString()
                        val p2 = etPass2.text.toString()
                        if (p1.length < 6) {
                            Toast.makeText(hostContext, hostContext.getString(R.string.auth_forgot_pass_short), Toast.LENGTH_SHORT).show()
                            return@makeActionPairRow
                        }
                        if (p1 != p2) {
                            Toast.makeText(hostContext, hostContext.getString(R.string.auth_forgot_pass_mismatch), Toast.LENGTH_SHORT).show()
                            return@makeActionPairRow
                        }

                        updateCurrentAccountInStorage(hostContext) { accObj ->
                            accObj.put("password", p1)
                            accObj.put("hasPassword", true)
                        }

                        if (currentEmail.isNotEmpty() && !currentEmail.endsWith("@royaltv.local")) {
                            val jwt = prefs.getString("auth_jwt_token", "") ?: ""
                            Thread {
                                try {
                                    val payload = JSONObject().apply {
                                        put("email", currentEmail)
                                        put("username", currentUsername)
                                        put("password", p1)
                                    }
                                    val reqBuilder = Request.Builder()
                                        .url("${AppConfig.REYZO_API_URL}/user/profile")
                                        .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                                    if (jwt.isNotEmpty()) reqBuilder.header("Authorization", "Bearer $jwt")
                                    httpClient.newCall(reqBuilder.build()).execute().close()
                                } catch (_: Exception) {}
                            }.start()
                        }

                        sheet.dismiss()
                        refreshProfileHeader()
                        Toast.makeText(hostContext, hostContext.getString(R.string.profile_pass_saved), Toast.LENGTH_SHORT).show()
                    }
                )
            )
            sheet.show()
        }

        // Change Photo Sheet (CineMax)
        val openPhotoSheet = View.OnClickListener {
            val (sheet, root) = createStyledSheet(hostContext)
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_avatar_title),
                    subtitle = hostContext.getString(R.string.profile_avatar_sub),
                    onClose = { sheet.dismiss() }
                )
            )
            val (secWrap, secCard) = cu.makeSettingsSection(hostContext)
            secCard.addView(
                cu.makeSettingsNavRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_avatar_pick),
                    iconRes = R.drawable.ic_auth_camera,
                    badgeColor = cm.BadgeBlue
                ) {
                    sheet.dismiss()
                    val pick = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                    if (photoPickLauncher != null) photoPickLauncher.launch(pick)
                    else hostActivity?.startActivityForResult(pick, 7701)
                }
            )
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(
                cu.makeSettingsNavRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_avatar_remove),
                    iconRes = R.drawable.ic_wt_close,
                    badgeColor = cm.BadgeRed
                ) {
                    sheet.dismiss()
                    AvatarStorageHelper.clearAvatar(hostContext, FriendsManager.getCurrentUserKey(hostContext))
                    updateCurrentAccountInStorage(hostContext) { accObj ->
                        accObj.put("photoUri", "")
                        accObj.put("avatar", "")
                    }
                    refreshProfileHeader()
                }
            )
            root.addView(secWrap)
            sheet.show()
        }
        rootView.findViewById<View>(R.id.flUserProfileAvatar)?.setOnClickListener(openPhotoSheet)
        rootView.findViewById<View>(R.id.btnChangeProfilePhoto)?.setOnClickListener(openPhotoSheet)

        // 1A. Edit Display Name Sheet (CineMax)
        val openEditDisplayNameSheet = {
            val acc = getCurrentAccountObject(prefs)
            val currentDisplay = acc?.optString("fullName")?.takeIf { it.isNotEmpty() }
                ?: prefs.getString("current_display_name", null)?.takeIf { it.isNotEmpty() }
                ?: acc?.optString("username")?.takeIf { it.isNotEmpty() }
                ?: prefs.getString("current_user", "") ?: ""

            val (sheet, root) = createStyledSheet(hostContext)
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_edit_display_name),
                    subtitle = hostContext.getString(R.string.profile_edit_display_name_sub),
                    onClose = { sheet.dismiss() }
                )
            )
            val etDisplay = cu.makeInputField(
                hostContext,
                hostContext.getString(R.string.profile_edit_display_name_hint),
                initialValue = currentDisplay
            )
            root.addView(etDisplay)
            root.addView(
                makeActionPairRow(
                    cancelLabel = hostContext.getString(R.string.common_cancel),
                    primaryLabel = hostContext.getString(R.string.common_save),
                    onCancel = { sheet.dismiss() },
                    onPrimary = {
                        val newDisplay = etDisplay.text.toString().trim()
                        if (newDisplay.length < 2) {
                            Toast.makeText(hostContext, hostContext.getString(R.string.profile_name_too_short), Toast.LENGTH_SHORT).show()
                            return@makeActionPairRow
                        }
                        updateCurrentAccountInStorage(hostContext) { accObj ->
                            accObj.put("fullName", newDisplay)
                        }
                        sheet.dismiss()
                        refreshProfileHeader()
                        Toast.makeText(hostContext, hostContext.getString(R.string.profile_edit_display_name_saved), Toast.LENGTH_SHORT).show()
                    }
                )
            )
            sheet.show()
        }

        // 1B. Edit Username (@handle) Sheet (CineMax) — locked to once every 15 days
        val openEditUsernameSheet = {
            val acc = getCurrentAccountObject(prefs)
            val currentUsername = acc?.optString("username") ?: prefs.getString("current_user", "") ?: ""
            val currentEmail = acc?.optString("email") ?: prefs.getString("current_email", "") ?: ""
            val lastChangedAt = acc?.optLong("usernameLastChangedAt", 0L)
                ?: prefs.getLong("username_last_changed_${currentEmail.ifEmpty { currentUsername }}", 0L)
            val cooldownMs = 15L * 24L * 60L * 60L * 1000L
            val elapsedMs = System.currentTimeMillis() - lastChangedAt
            val remainingMs = if (lastChangedAt > 0L) (cooldownMs - elapsedMs).coerceAtLeast(0L) else 0L
            val remainingDays = if (remainingMs > 0L) ((remainingMs + 86_399_999L) / 86_400_000L).toInt() else 0

            val (sheet, root) = createStyledSheet(hostContext)
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_edit_username),
                    subtitle = if (remainingDays > 0) hostContext.getString(R.string.profile_edit_username_cooldown, remainingDays)
                    else hostContext.getString(R.string.profile_edit_username_sub),
                    onClose = { sheet.dismiss() }
                )
            )

            val etNewHandle = cu.makeInputField(
                hostContext,
                hostContext.getString(R.string.profile_edit_username_hint),
                initialValue = currentUsername
            )
            if (remainingDays > 0) {
                etNewHandle.isEnabled = false
                etNewHandle.isFocusable = false
                etNewHandle.setTextColor(cm.TextDim)
            }
            root.addView(etNewHandle)

            if (remainingDays > 0) {
                root.addView(cu.makeButton(hostContext, hostContext.getString(R.string.common_close), primary = false) {
                    sheet.dismiss()
                }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12) })
            } else {
                root.addView(
                    makeActionPairRow(
                        cancelLabel = hostContext.getString(R.string.common_cancel),
                        primaryLabel = hostContext.getString(R.string.common_save),
                        onCancel = { sheet.dismiss() },
                        onPrimary = {
                            val newHandle = etNewHandle.text.toString().trim().removePrefix("@").lowercase(Locale.US)
                            if (!Regex("^[a-z0-9_.]{3,24}$").matches(newHandle)) {
                                Toast.makeText(hostContext, hostContext.getString(R.string.profile_edit_username_invalid), Toast.LENGTH_SHORT).show()
                                return@makeActionPairRow
                            }
                            if (newHandle.equals(currentUsername, ignoreCase = true)) {
                                sheet.dismiss()
                                return@makeActionPairRow
                            }
                            val arr = JSONArray(prefs.getString("registered_users", "[]"))
                            for (i in 0 until arr.length()) {
                                val o = arr.getJSONObject(i)
                                val em = o.optString("email", "")
                                val un = o.optString("username", "")
                                if (!em.equals(currentEmail, ignoreCase = true) && un.equals(newHandle, ignoreCase = true)) {
                                    Toast.makeText(hostContext, hostContext.getString(R.string.profile_username_taken), Toast.LENGTH_SHORT).show()
                                    return@makeActionPairRow
                                }
                            }
                            val oldUserKey = FriendsManager.getCurrentUserKey(hostContext)
                            val now = System.currentTimeMillis()
                            updateCurrentAccountInStorage(hostContext) { accObj ->
                                accObj.put("username", newHandle)
                                accObj.put("usernameLastChangedAt", now)
                            }
                            prefs.edit().putLong("username_last_changed_${currentEmail.ifEmpty { newHandle }}", now).apply()
                            val newUserKey = FriendsManager.getCurrentUserKey(hostContext)
                            AvatarStorageHelper.migrateAvatar(hostContext, oldUserKey, newUserKey, currentEmail)
                            val migratedFile = AvatarStorageHelper.getLocalAvatarFile(hostContext, newUserKey)
                            if (migratedFile.exists() && migratedFile.length() > 100) {
                                updateCurrentAccountInStorage(hostContext) { accObj ->
                                    accObj.put("photoUri", Uri.fromFile(migratedFile).toString())
                                }
                            }
                            sheet.dismiss()
                            refreshProfileHeader()
                            Toast.makeText(hostContext, hostContext.getString(R.string.profile_edit_username_saved), Toast.LENGTH_SHORT).show()
                        }
                    )
                )
            }
            sheet.show()
        }

        // Hub sheet for the compact "Edit" button in Profile Header (CineMax)
        val openEditProfileHub = View.OnClickListener {
            val (sheet, root) = createStyledSheet(hostContext)
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_edit_profile_title),
                    subtitle = hostContext.getString(R.string.profile_edit_profile_sub),
                    onClose = { sheet.dismiss() }
                )
            )
            val (secWrap, secCard) = cu.makeSettingsSection(hostContext)
            secCard.addView(cu.makeSettingsNavRow(hostContext, hostContext.getString(R.string.profile_edit_display_name), iconRes = R.drawable.ic_auth_edit, badgeColor = cm.BadgeBlue) {
                sheet.dismiss(); openEditDisplayNameSheet()
            })
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(cu.makeSettingsNavRow(hostContext, hostContext.getString(R.string.profile_edit_username), iconRes = R.drawable.ic_set_friends, badgeColor = cm.BadgeViolet) {
                sheet.dismiss(); openEditUsernameSheet()
            })
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(cu.makeSettingsNavRow(hostContext, hostContext.getString(R.string.profile_avatar_title), iconRes = R.drawable.ic_auth_camera, badgeColor = cm.BadgeEmerald) {
                sheet.dismiss(); openPhotoSheet.onClick(root)
            })
            root.addView(secWrap)
            sheet.show()
        }
        rootView.findViewById<View>(R.id.btnEditProfileInfo)?.setOnClickListener(openEditProfileHub)

        // Notifications Preferences Sheet (100% literal CineMax NotificationsAndTooltip.kt + SettingsToggleRow + PermissionDialog)
        rootView.findViewById<View>(R.id.cardSectionNotifPrefs)?.setOnClickListener {
            val nc = com.primeott.app.presentation.common.ReyzoNotificationCenter
            val (sheet, root) = createStyledSheet(
                context = hostContext,
                scrollable = true,
                pinnedDoneLabel = pTr("تم", "Terminé", "Done")
            )
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.settings_notif_title),
                    subtitle = hostContext.getString(R.string.settings_notif_sheet_sub),
                    onClose = { sheet.dismiss() }
                )
            )

            // System Notifications Off Warning Banner (literal from NotificationsAndTooltip.kt: #F87171 @ 14% + 35% border)
            if (!nc.hasSystemPermission(hostContext)) {
                val warnColor = 0xFFF87171.toInt()
                root.addView(TextView(hostContext).apply {
                    text = pTr(
                        "إشعارات الهاتف مطفأة · لن يصلك شيء خارج التطبيق",
                        "Notifications système désactivées · Aucune alerte hors de l'app",
                        "Phone notifications are off · You won't receive alerts outside the app"
                    )
                    setTextColor(warnColor)
                    textSize = 12f
                    typeface = fontBold
                    background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = dp(16).toFloat()
                        setColor(cm.alpha(warnColor, 0.14f))
                        setStroke(dp(1).coerceAtLeast(1), cm.alpha(warnColor, 0.35f))
                    }
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(14) }
                    setOnClickListener {
                        cu.showPermissionDialog(
                            context = hostContext,
                            title = pTr("الإشعارات", "Notifications", "Notifications"),
                            subtitle = pTr(
                                "حتى لا يفوتك شيء مما تتابعه — بلا إزعاج، ويمكنك اختيار ما يصلك من الإعدادات.",
                                "Ne manquez rien — sans spam, personnalisable à tout moment.",
                                "Never miss a release — no spam, and you control what arrives."
                            ),
                            bullets = listOf(
                                pTr("إشعارات وتحديثات REYZO TV", "Actualités et mises à jour REYZO TV", "REYZO TV news & updates"),
                                pTr("دعوات المشاهدة من أصدقائك", "Invitations Watch Together", "Watch Party invites from friends"),
                                pTr("طلبات الصداقة الجديدة", "Nouvelles demandes d'amis", "New friend requests"),
                                pTr("اكتمال تحميلاتك", "Téléchargements terminés", "Completed downloads")
                            ),
                            onAllow = {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && hostActivity != null) {
                                    androidx.core.app.ActivityCompat.requestPermissions(
                                        hostActivity,
                                        arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                                        912
                                    )
                                }
                            }
                        )
                    }
                })
            }

            val (secWrap, secCard) = cu.makeSettingsSection(hostContext, pTr("تفضيلات التنبيهات", "Préférences", "Preferences"))
            fun addNotifRow(title: String, initial: Boolean, divider: Boolean, onChange: (Boolean) -> Unit) {
                secCard.addView(cu.makeSettingsToggleRow(hostContext, title, checked = initial, onCheckedChange = onChange))
                if (divider) secCard.addView(cu.makeSettingsDivider(hostContext))
            }

            addNotifRow(hostContext.getString(R.string.settings_notif_master), nc.isMasterEnabled(hostContext), true) { enabled ->
                nc.setMasterEnabled(hostContext, enabled)
                if (enabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !nc.hasSystemPermission(hostContext)) {
                    hostActivity?.let {
                        androidx.core.app.ActivityCompat.requestPermissions(
                            it,
                            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                            912
                        )
                    }
                }
                refreshProfileHeader()
            }
            addNotifRow(hostContext.getString(R.string.settings_notif_admin), nc.isAdminAlertsEnabled(hostContext), true) {
                nc.setAdminAlertsEnabled(hostContext, it); refreshProfileHeader()
            }
            addNotifRow(hostContext.getString(R.string.settings_notif_invites), nc.isRoomInvitesEnabled(hostContext), true) {
                nc.setRoomInvitesEnabled(hostContext, it); refreshProfileHeader()
            }
            addNotifRow(hostContext.getString(R.string.settings_notif_friends), nc.isFriendRequestsEnabled(hostContext), true) {
                nc.setFriendRequestsEnabled(hostContext, it); refreshProfileHeader()
            }
            addNotifRow(hostContext.getString(R.string.settings_notif_sound), nc.isSoundEnabled(hostContext), true) {
                nc.setSoundEnabled(hostContext, it)
            }
            addNotifRow(hostContext.getString(R.string.settings_notif_vibrate), nc.isVibrateEnabled(hostContext), false) {
                nc.setVibrateEnabled(hostContext, it)
            }
            root.addView(secWrap)

            root.addView(
                makeActionPairRow(
                    cancelLabel = hostContext.getString(R.string.settings_notif_system_btn),
                    primaryLabel = hostContext.getString(R.string.settings_notif_test_btn),
                    onCancel = {
                        runCatching {
                            val intent = Intent().apply {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                    action = android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                                    putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, hostContext.packageName)
                                } else {
                                    action = android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                    data = Uri.parse("package:${hostContext.packageName}")
                                }
                            }
                            hostContext.startActivity(intent)
                        }
                    },
                    onPrimary = {
                        if (nc.postTestNotification(hostContext)) {
                            Toast.makeText(hostContext, hostContext.getString(R.string.settings_notif_test_sent), Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(hostContext, hostContext.getString(R.string.settings_notif_perm_needed), Toast.LENGTH_LONG).show()
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && hostActivity != null) {
                                androidx.core.app.ActivityCompat.requestPermissions(
                                    hostActivity,
                                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                                    912
                                )
                            }
                        }
                    }
                )
            )

            sheet.setOnDismissListener { refreshProfileHeader() }
            sheet.show()
        }

        // 1. Account & Security Sheet (CineMax)
        rootView.findViewById<View>(R.id.cardSectionAccount)?.setOnClickListener {
            val acc = getCurrentAccountObject(prefs)
            val isGuest = prefs.getBoolean("is_guest", false)
            val email = acc?.optString("email")?.takeIf { it.isNotEmpty() }
                ?: prefs.getString("current_email", "") ?: ""
            val hasPass = acc?.optBoolean("hasPassword", true) ?: true
            val isGoogleNoPass = !isGuest && !hasPass && email.contains("@") && !email.endsWith("@royaltv.local")

            val (sheet, root) = createStyledSheet(hostContext)
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_sec_account),
                    subtitle = if (email.isNotBlank() && !email.endsWith("@royaltv.local")) email else hostContext.getString(R.string.profile_sec_account_sub),
                    onClose = { sheet.dismiss() }
                )
            )
            val (secWrap, secCard) = cu.makeSettingsSection(hostContext)
            if (isGoogleNoPass) {
                secCard.addView(
                    cu.makeSettingsNavRow(
                        context = hostContext,
                        title = hostContext.getString(R.string.profile_create_pass_google),
                        iconRes = R.drawable.ic_wt_lock,
                        badgeColor = cm.BadgeRed
                    ) {
                        sheet.dismiss()
                        showCreateOrChangePasswordSheet(isCreatingFirstTime = true)
                    }
                )
                secCard.addView(cu.makeSettingsDivider(hostContext))
            }
            secCard.addView(cu.makeSettingsNavRow(hostContext, hostContext.getString(R.string.profile_edit_display_name), iconRes = R.drawable.ic_auth_edit, badgeColor = cm.BadgeBlue) {
                sheet.dismiss(); openEditDisplayNameSheet()
            })
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(cu.makeSettingsNavRow(hostContext, hostContext.getString(R.string.profile_edit_username), iconRes = R.drawable.ic_set_friends, badgeColor = cm.BadgeViolet) {
                sheet.dismiss(); openEditUsernameSheet()
            })
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(cu.makeSettingsNavRow(hostContext, hostContext.getString(R.string.profile_avatar_title), iconRes = R.drawable.ic_auth_camera, badgeColor = cm.BadgeEmerald) {
                sheet.dismiss(); openPhotoSheet.onClick(root)
            })
            if (!isGoogleNoPass) {
                secCard.addView(cu.makeSettingsDivider(hostContext))
                secCard.addView(
                    cu.makeSettingsNavRow(
                        context = hostContext,
                        title = hostContext.getString(if (hasPass) R.string.profile_pass_change_title else R.string.profile_pass_set_title),
                        iconRes = R.drawable.ic_wt_lock,
                        badgeColor = cm.BadgeTeal
                    ) {
                        sheet.dismiss()
                        showCreateOrChangePasswordSheet(isCreatingFirstTime = !hasPass)
                    }
                )
            }
            root.addView(secWrap)
            sheet.show()
        }

        // 2. Player Settings Sheet (100% literal CineMax Player + Gestures Bottom Sheet with iOS switches, chips & pinned Done)
        rootView.findViewById<View>(R.id.cardSectionPlayback)?.setOnClickListener {
            cu.showPlayerSettingsBottomSheet(hostContext) {
                refreshProfileHeader()
            }
        }
        rootView.findViewById<View>(R.id.tileQuickFriends)?.setOnClickListener {
            FriendsBottomSheet.show(hostContext)
        }

        // 3. Audio & Voice Chat Sheet (CineMax)
        rootView.findViewById<View>(R.id.cardSectionAudioNotif)?.setOnClickListener {
            val acc = getCurrentAccountObject(prefs)
            var voice = acc?.optBoolean("voiceClear", true) ?: true
            var autoAudio = acc?.optBoolean("autoAudio", true) ?: true

            val (sheet, root) = createStyledSheet(
                context = hostContext,
                scrollable = false,
                pinnedDoneLabel = pTr("تم", "Terminé", "Done"),
                onPinnedDone = {
                    updateCurrentAccountInStorage(hostContext) { accObj ->
                        accObj.put("voiceClear", voice)
                        accObj.put("autoAudio", autoAudio)
                    }
                    refreshProfileHeader()
                    Toast.makeText(hostContext, hostContext.getString(R.string.settings_saved_toast), Toast.LENGTH_SHORT).show()
                }
            )
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.settings_audio_title),
                    subtitle = hostContext.getString(R.string.settings_audio_sheet_sub),
                    onClose = { sheet.dismiss() }
                )
            )

            val (secWrap, secCard) = cu.makeSettingsSection(hostContext)
            secCard.addView(
                cu.makeSettingsToggleRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.settings_audio_voice_clear),
                    subtitle = pTr("تقليل الضوضاء وتحسين نقاء الصوت في الغرف", "Réduction du bruit et voix cristalline", "Noise reduction & crystal-clear voice chat"),
                    checked = voice
                ) { voice = it }
            )
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(
                cu.makeSettingsToggleRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.settings_audio_autoplay),
                    subtitle = pTr("تشغيل الصوت تلقائياً عند دخول الأفلام والمباشر", "Démarrer l'audio automatiquement à la lecture", "Automatically unmute audio on playback"),
                    checked = autoAudio
                ) { autoAudio = it }
            )
            root.addView(secWrap)
            sheet.show()
        }

        // 4. Language & Cache Sheet (CineMax)
        rootView.findViewById<View>(R.id.cardSectionLanguageApp)?.setOnClickListener {
            val currentLang = SessionManager.getLanguage(hostContext)
            val (sheet, root) = createStyledSheet(
                context = hostContext,
                scrollable = false,
                pinnedDoneLabel = pTr("تم", "Terminé", "Done")
            )
            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_sec_lang),
                    subtitle = pTr("اختر لغة التطبيق والترجمة أو نظّف الذاكرة المؤقتة", "Choisissez la langue de l'app ou videz le cache", "Choose app language or clear temporary cache"),
                    onClose = { sheet.dismiss() }
                )
            )
            val langs = listOf(
                Triple("ar", "العربية", "الجزائر / العربية"),
                Triple("fr", "Français", "France / Français"),
                Triple("en", "English", "United Kingdom / English")
            )
            langs.forEach { (code, label, sub) ->
                root.addView(
                    cu.makeOptionRow(
                        context = hostContext,
                        title = label,
                        subtitle = sub,
                        selected = currentLang == code
                    ) {
                        updateCurrentAccountInStorage(hostContext) { it.put("appLang", code) }
                        OttRepository.clearLanguageDependentCaches(hostContext)
                        sheet.dismiss()
                        Toast.makeText(hostContext, hostContext.getString(R.string.profile_lang_saved), Toast.LENGTH_SHORT).show()
                        com.primeott.app.presentation.common.LocaleHelper.setAppLanguage(
                            context = hostContext,
                            langCode = code,
                            restartToMain = true,
                            hostActivity = hostActivity
                        )
                        com.primeott.app.presentation.common.ReyzoNotificationCenter.ensureChannels(hostContext)
                    }
                )
            }

            root.addView(
                cu.makeButton(hostContext, hostContext.getString(R.string.profile_clear_cache), primary = false, heightDp = 46) {
                    try { hostContext.cacheDir.deleteRecursively() } catch (_: Exception) {}
                    OttRepository.clearLanguageDependentCaches(hostContext)
                    sheet.dismiss()
                    Toast.makeText(hostContext, hostContext.getString(R.string.profile_cache_cleared), Toast.LENGTH_SHORT).show()
                }.apply {
                    (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(8)
                }
            )
            sheet.show()
        }

        // 4b. Official Telegram Channel (direct button)
        rootView.findViewById<View>(R.id.cardSectionTelegramChannel)?.setOnClickListener {
            val tgUrl = SessionManager.TELEGRAM_CHANNEL_URL.ifBlank { "https://t.me/reyzo_official" }
            runCatching { hostContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tgUrl))) }
        }

        // 5. Support & About Sheet (CineMax)
        rootView.findViewById<View>(R.id.cardSectionSupport)?.setOnClickListener {
            val (sheet, root) = createStyledSheet(
                context = hostContext,
                scrollable = false,
                pinnedDoneLabel = pTr("تم", "Terminé", "Done")
            )
            val versionLabel = hostContext.getString(R.string.profile_version_label, com.primeott.app.BuildConfig.VERSION_NAME)

            root.addView(
                cu.makeSheetHeader(
                    context = hostContext,
                    title = hostContext.getString(R.string.profile_sec_support),
                    subtitle = versionLabel,
                    onClose = { sheet.dismiss() }
                )
            )

            val (secWrap, secCard) = cu.makeSettingsSection(hostContext)
            secCard.addView(
                cu.makeSettingsNavRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.support_card_telegram_channel),
                    subtitle = AuthUiHelper.telegramChannelHandle(),
                    iconRes = R.drawable.ic_telegram_channel,
                    badgeColor = cm.TelegramBlue
                ) {
                    sheet.dismiss()
                    AuthUiHelper.openTelegramChannel(hostContext)
                }
            )
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(
                cu.makeSettingsNavRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.support_card_telegram_support),
                    subtitle = AuthUiHelper.telegramSupportHandle(),
                    iconRes = R.drawable.ic_auth_help,
                    badgeColor = cm.BadgeSky
                ) {
                    sheet.dismiss()
                    AuthUiHelper.openTelegramSupport(hostContext)
                }
            )
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(
                cu.makeSettingsNavRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.support_card_email),
                    subtitle = AuthUiHelper.SUPPORT_EMAIL,
                    iconRes = R.drawable.ic_auth_mail,
                    badgeColor = cm.BadgeViolet
                ) {
                    sheet.dismiss()
                    AuthUiHelper.openSupportEmail(hostContext)
                }
            )
            secCard.addView(cu.makeSettingsDivider(hostContext))
            secCard.addView(
                cu.makeSettingsNavRow(
                    context = hostContext,
                    title = hostContext.getString(R.string.updater_check_now),
                    subtitle = versionLabel,
                    iconRes = R.drawable.ic_download_cloud,
                    badgeColor = cm.BadgeEmerald,
                    trailingBadge = "v${com.primeott.app.BuildConfig.VERSION_NAME}"
                ) {
                    sheet.dismiss()
                    Toast.makeText(hostContext, hostContext.getString(R.string.updater_checking), Toast.LENGTH_SHORT).show()
                    CoroutineScope(Dispatchers.Main).launch {
                        OttRepository.syncWithCloudflare(SessionManager.getLanguage(hostContext), forceRefresh = true)
                        val updateUrl = SessionManager.REMOTE_UPDATE_URL.trim()
                        val latestName = SessionManager.LATEST_VERSION_NAME.trim()
                        val hasUpdate = SessionManager.hasAvailableUpdate(
                            com.primeott.app.BuildConfig.VERSION_CODE,
                            com.primeott.app.BuildConfig.VERSION_NAME
                        )
                        val act = hostActivity ?: (hostContext as? Activity)
                        if (hasUpdate && updateUrl.isNotEmpty() && act != null) {
                            com.primeott.app.presentation.common.InAppUpdater.startUpdate(
                                activity = act,
                                rawUrl = updateUrl,
                                versionLabel = latestName.ifBlank { "v${SessionManager.MIN_VERSION_CODE}" },
                                isForce = false
                            )
                        } else {
                            Toast.makeText(
                                hostContext,
                                hostContext.getString(R.string.updater_up_to_date, com.primeott.app.BuildConfig.VERSION_NAME),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
            root.addView(secWrap)
            sheet.show()
        }

        // Full-Screen My List Page (Movies & Series ONLY)
        val openMyListAction = View.OnClickListener {
            com.primeott.app.presentation.sections.ContinueWatchingAndMyListPages.showMyListFullPage(
                ctx = hostContext,
                onOpenVod = { vod ->
                    PrimeVodExtractor.prefetchForVod(vod)
                    hostContext.startActivity(Intent(hostContext, ContentDetailActivity::class.java).apply {
                        putExtra(ContentDetailActivity.EXTRA_VOD, vod)
                    })
                },
                onDataChanged = { refreshProfileHeader() }
            )
        }
        rootView.findViewById<View>(R.id.tileQuickFavorites)?.apply {
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
                view = this,
                scaleOnFocus = 1.04f,
                cornerRadiusDp = 12f,
                makeFocusable = true
            )
            setOnClickListener(openMyListAction)
        }
        rootView.findViewById<View>(R.id.tileCardLibrary)?.setOnClickListener(openMyListAction)

        // Full-Screen Continue Watching / History Page
        val openHistoryAction = View.OnClickListener {
            com.primeott.app.presentation.sections.ContinueWatchingAndMyListPages.showContinueWatchingFullPage(
                ctx = hostContext,
                onOpenEntry = { entry ->
                    val vod = VodItem(
                        id = entry.id,
                        title = entry.title,
                        category = if (entry.isSeries) "Series" else "Movie",
                        rating = entry.rating,
                        year = entry.year,
                        posterUrl = entry.posterUrl,
                        backdropUrl = entry.backdropUrl,
                        streamUrls = emptyList(),
                        isSeries = entry.isSeries,
                        savedPositionMs = entry.positionMs,
                        totalDurationMs = entry.durationMs
                    )
                    PrimeVodExtractor.prefetchForVod(vod)
                    hostContext.startActivity(Intent(hostContext, ContentDetailActivity::class.java).apply {
                        putExtra(ContentDetailActivity.EXTRA_VOD, vod)
                    })
                },
                onDataChanged = { refreshProfileHeader() }
            )
        }
        rootView.findViewById<View>(R.id.tileQuickHistory)?.apply {
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
                view = this,
                scaleOnFocus = 1.04f,
                cornerRadiusDp = 12f,
                makeFocusable = true
            )
            setOnClickListener(openHistoryAction)
        }
        rootView.findViewById<View>(R.id.tileCardHistory)?.setOnClickListener(openHistoryAction)

        // Quick Shortcut Tile -> Full-Screen CineMax Downloads Center
        rootView.findViewById<View>(R.id.tileCardDownloads)?.setOnClickListener {
            hostContext.startActivity(
                com.primeott.app.presentation.downloads.DownloadsActivity.createIntent(hostContext)
            )
        }

        // Downloads Settings Row -> 1:1 CineMax Downloads Settings Bottom Sheet (Screenshot 192708)
        rootView.findViewById<View>(R.id.cardSectionDownloads)?.apply {
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
                view = this,
                scaleOnFocus = 1.02f,
                cornerRadiusDp = 12f,
                makeFocusable = true
            )
            setOnClickListener {
                cu.showDownloadsSettingsBottomSheet(hostContext) {
                    refreshProfileHeader()
                }
            }
        }

        // Friends Card
        rootView.findViewById<View>(R.id.cardSectionFriends)?.setOnClickListener {
            FriendsBottomSheet.show(hostContext)
        }

        // Logout Confirm Dialog (100% literal CineMaxConfirmDialog)
        rootView.findViewById<View>(R.id.btnLogoutFromProfile)?.setOnClickListener {
            cu.showConfirmDialog(
                context = hostContext,
                title = hostContext.getString(R.string.profile_logout),
                message = hostContext.getString(R.string.profile_logout_confirm_sub),
                confirmText = hostContext.getString(R.string.profile_logout_confirm_yes),
                cancelText = hostContext.getString(R.string.common_cancel),
                isDestructive = true,
                onConfirm = {
                    com.primeott.app.presentation.friends.FriendsManager.sendOfflineAsync(hostContext)
                    prefs.edit()
                        .putBoolean("session_active", false)
                        .putBoolean("is_guest", false)
                        .remove("current_user")
                        .remove("current_account_email")
                        .remove("auth_jwt_token")
                        .apply()
                    val i = Intent(hostContext, LoginActivity::class.java).apply {
                        putExtra("force_login", true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    hostContext.startActivity(i)
                    hostActivity?.finish()
                }
            )
        }
    }

    fun handlePickedPhoto(context: Context, rootView: View?, uri: Uri?) {
        if (uri == null) return
        val userKey = FriendsManager.getCurrentUserKey(context)
        val savedFile = AvatarStorageHelper.compressSaveAndUpload(context, userKey, uri)
        if (savedFile == null) {
            Toast.makeText(context, context.getString(R.string.friends_err_op_failed), Toast.LENGTH_SHORT).show()
            return
        }

        updateCurrentAccountInStorage(context) { accObj ->
            accObj.put("photoUri", savedFile.absolutePath)
        }

        if (rootView != null) {
            val iv = rootView.findViewById<ImageView>(R.id.ivUserProfilePhoto)
            val tv = rootView.findViewById<TextView>(R.id.tvUserProfileAvatarEmoji)
            AvatarStorageHelper.loadAvatarInto(context, userKey, iv, tv, "R")
        }
        Toast.makeText(context, context.getString(R.string.settings_saved_toast), Toast.LENGTH_SHORT).show()
    }
}

class ProfileSettingsActivity : AppCompatActivity() {

    private val photoLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val root = findViewById<View>(R.id.profilePullToRefresh) ?: findViewById(R.id.rootProfileSettings)
            ProfileSettingsBinder.handlePickedPhoto(this, root, res.data?.data)
        }
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.primeott.app.presentation.common.LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.fragment_profile_settings)
        com.primeott.app.presentation.common.LocaleHelper.applyLayoutDirection(this)
        val root = findViewById<View>(R.id.profilePullToRefresh) ?: findViewById(R.id.rootProfileSettings)
        val scroll = findViewById<View>(R.id.rootProfileSettings) ?: root
        val inner = findViewById<View>(R.id.profileSettingsContent)
        applyTabletCenteredPadding(root)
        com.primeott.app.presentation.common.KeyboardInsetsHelper.attachScrollableImeSupport(
            scrollContainer = scroll,
            scrollContent = inner
        )
        ProfileSettingsBinder.bind(this, root, this, isStandalone = true, photoPickLauncher = photoLauncher)
    }

    override fun onResume() {
        super.onResume()
        com.primeott.app.presentation.common.InAppUpdater.resumePendingInstallIfAllowed(this)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        findViewById<View>(R.id.profilePullToRefresh)?.let { applyTabletCenteredPadding(it) }
    }

    private fun applyTabletCenteredPadding(root: View) {
        val inner = root.findViewById<View>(R.id.profileSettingsContent) ?: return
        com.primeott.app.presentation.common.DeviceDisplayUtils.applyCenteredMaxWidthPadding(inner, maxContentWidthDp = 600, baseHorizontalDp = 16)
    }
}

class ProfileSettingsFragment : Fragment() {
    private var rootViewRef: View? = null

    private val photoLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && context != null) {
            ProfileSettingsBinder.handlePickedPhoto(requireContext(), rootViewRef, res.data?.data)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_profile_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        rootViewRef = view
        applyTabletCenteredPadding(view)
        val scroll = view.findViewById<View>(R.id.rootProfileSettings) ?: view
        val inner = view.findViewById<View>(R.id.profileSettingsContent)
        com.primeott.app.presentation.common.KeyboardInsetsHelper.attachScrollableImeSupport(
            scrollContainer = scroll,
            scrollContent = inner
        )
        ProfileSettingsBinder.bind(requireContext(), view, activity, isStandalone = false, photoPickLauncher = photoLauncher)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        rootViewRef?.let { applyTabletCenteredPadding(it) }
    }

    private fun applyTabletCenteredPadding(root: View) {
        val inner = root.findViewById<View>(R.id.profileSettingsContent) ?: return
        com.primeott.app.presentation.common.DeviceDisplayUtils.applyCenteredMaxWidthPadding(inner, maxContentWidthDp = 600, baseHorizontalDp = 16)
    }
}