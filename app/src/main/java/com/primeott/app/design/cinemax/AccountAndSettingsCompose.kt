package com.primeott.app.design.cinemax

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeott.app.BuildConfig
import com.primeott.app.MainActivity
import com.primeott.app.data.local.UserPreferencesManager
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.presentation.ai.ReyzoAiActivity
import com.primeott.app.presentation.auth.LoginActivity
import com.primeott.app.presentation.auth.ProfileSettingsActivity
import com.primeott.app.presentation.auth.RegisterActivity
import com.primeott.app.presentation.common.BottomBarStyleManager
import com.primeott.app.presentation.common.PublicProfileSheet
import com.primeott.app.presentation.common.ReyzoNotificationCenter
import com.primeott.app.presentation.common.ReyzoWrappedAndReferralSheet
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.downloads.DownloadsActivity
import com.primeott.app.presentation.friends.FriendsBottomSheet
import com.primeott.app.presentation.friends.FriendsManager
import com.primeott.app.presentation.sections.ContinueWatchingAndMyListPages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class AccountSubPage {
    Hub,
    Appearance,
    Notifications,
    Player,
    Privacy,
}

private data class SettingsNavSpec(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val iconPath: String,
    val badgeColor: Color,
    val trailingBadge: String? = null,
)

private object AccountColors {
    val BadgeRed = Color(0xFFE50914)
    val BadgeBlue = Color(0xFF3B82F6)
    val BadgeSky = Color(0xFF0EA5E9)
    val BadgeEmerald = Color(0xFF10B981)
    val BadgeTeal = Color(0xFF14B8A6)
    val BadgeViolet = Color(0xFF8B5CF6)
    val BadgePurple = Color(0xFFA855F7)
    val BadgePink = Color(0xFFEC4899)
    val BadgeAmber = Color(0xFFF59E0B)
    val BadgeSlate = Color(0xFF64748B)
    val DangerBg = Color(0x1FDC2626)
    val DangerBorder = Color(0x4DDC2626)
    val DangerText = Color(0xFFFCA5A5)
}

private fun trAcc(lang: String, ar: String, fr: String, en: String): String = when (lang) {
    "fr" -> fr
    "en" -> en
    else -> ar
}

@Composable
fun AccountAndSettingsComposeRoot(
    hostActivity: Activity?,
    refreshTick: Int = 0,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subPage by remember { mutableStateOf(AccountSubPage.Hub) }
    var localTick by remember { mutableIntStateOf(0) }
    val combinedTick = refreshTick + localTick
    val lang = remember(combinedTick) { SessionManager.getLanguage(context) }

    BackHandler(enabled = subPage != AccountSubPage.Hub) {
        subPage = AccountSubPage.Hub
    }

    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            if (targetState != AccountSubPage.Hub) {
                (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 6 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { it / 6 } + fadeOut())
            }
        },
        label = "account_subpage_nav",
    ) { page ->
        when (page) {
            AccountSubPage.Hub -> AccountHubScreen(
                context = context,
                hostActivity = hostActivity,
                lang = lang,
                refreshKey = combinedTick,
                onNavigateSubPage = { subPage = it },
                onRefreshCompleted = { localTick++ },
                onTriggerSync = { done ->
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching { OttRepository.syncWithCloudflare(lang, forceRefresh = true) }
                        }
                        localTick++
                        done()
                    }
                },
            )
            AccountSubPage.Appearance -> AppearanceFullScreen(
                context = context,
                lang = lang,
                onBack = { subPage = AccountSubPage.Hub },
            )
            AccountSubPage.Notifications -> NotificationsFullScreen(
                context = context,
                lang = lang,
                onBack = { subPage = AccountSubPage.Hub },
            )
            AccountSubPage.Player -> PlayerSettingsFullScreen(
                context = context,
                lang = lang,
                onBack = { subPage = AccountSubPage.Hub },
            )
            AccountSubPage.Privacy -> PrivacyLockFullScreen(
                context = context,
                hostActivity = hostActivity,
                lang = lang,
                onBack = { subPage = AccountSubPage.Hub },
            )
        }
    }
}

@Composable
private fun AccountHubScreen(
    context: Context,
    hostActivity: Activity?,
    lang: String,
    refreshKey: Int,
    onNavigateSubPage: (AccountSubPage) -> Unit,
    onRefreshCompleted: () -> Unit,
    onTriggerSync: (onFinished: () -> Unit) -> Unit,
) {
    val authPrefs = remember(refreshKey) {
        context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
    }
    val isGuest = remember(refreshKey) {
        authPrefs.getBoolean("is_guest", false) ||
            authPrefs.getString("current_user", "").isNullOrBlank()
    }
    val username = remember(refreshKey) {
        authPrefs.getString("current_user", "")?.ifBlank { SessionManager.getUserName(context) } ?: ""
    }
    val displayName = remember(refreshKey) {
        SessionManager.getUserName(context).ifBlank { username.ifBlank { "REYZO" } }
    }
    val historyCount = remember(refreshKey) { SessionManager.getWatchHistoryList(context).size }
    val myListCount = remember(refreshKey) { SessionManager.getFavoriteVodList(context).size }
    val downloadsCount = remember(refreshKey) { SessionManager.getDownloadedMovies(context).size }
    val currentStyleName = remember(refreshKey) {
        val styleId = UserPreferencesManager.getBottomBarStyle(context)
        BottomBarStyleManager.ALL_STYLES.firstOrNull { it.id == styleId }?.let {
            when (lang) {
                "fr" -> it.nameFr
                "en" -> it.nameEn
                else -> it.nameAr
            }
        } ?: "CineMax Glass"
    }
    val langLabel = when (lang) {
        "fr" -> "Français"
        "en" -> "English"
        else -> "العربية"
    }

    val openSignIn = {
        showCineMaxAuthBottomSheet(
            context = context,
            initialRegister = false,
            onOpenFullLogin = {
                context.startActivity(Intent(context, LoginActivity::class.java).apply {
                    putExtra("force_login", true)
                })
            },
            onOpenFullRegister = {
                context.startActivity(Intent(context, RegisterActivity::class.java))
            },
        )
    }
    val openRegister = {
        showCineMaxAuthBottomSheet(
            context = context,
            initialRegister = true,
            onOpenFullLogin = {
                context.startActivity(Intent(context, LoginActivity::class.java).apply {
                    putExtra("force_login", true)
                })
            },
            onOpenFullRegister = {
                context.startActivity(Intent(context, RegisterActivity::class.java))
            },
        )
    }

    ReyzoComposePullToRefresh(
        refreshingText = trAcc(lang, "جارٍ التحديث...", "Actualisation...", "Refreshing..."),
        doneText = trAcc(lang, "تم التحديث", "Mis à jour", "Updated"),
        pullHintText = trAcc(lang, "اسحب للتحديث", "Tirer pour actualiser", "Pull to refresh"),
        onRefresh = onTriggerSync,
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Page Header ("حسابي")
            Text(
                text = trAcc(lang, "حسابي", "Mon compte", "Account"),
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ReyzoCineMaxFontFamily,
                modifier = Modifier.padding(horizontal = 2.dp),
            )

            // 1. Guest Mode OR Logged-in Profile Header Card
            if (isGuest) {
                GuestHeaderCard(
                    lang = lang,
                    onCreateAccount = openRegister,
                    onSignIn = openSignIn,
                )
            } else {
                LoggedInProfileCard(
                    displayName = displayName,
                    username = username,
                    lang = lang,
                    onEditClick = {
                        context.startActivity(Intent(context, ProfileSettingsActivity::class.java))
                    },
                )
            }

            // 2. Three Quick Shortcut Cards (السجل / قوائمي / التحميلات) — exact CineMax 192908 match
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickShortcutCard(
                    title = trAcc(lang, "السجل", "Historique", "History"),
                    subtitle = if (historyCount > 0) {
                        trAcc(lang, "$historyCount أعمال", "$historyCount titres", "$historyCount items")
                    } else {
                        trAcc(lang, "آخر ما شاهدته", "Récents", "Recently watched")
                    },
                    iconPath = CineMaxIconPaths.HISTORY,
                    onClick = {
                        ContinueWatchingAndMyListPages.showContinueWatchingFullPage(
                            ctx = context,
                            onOpenEntry = { entry ->
                                val vod = com.primeott.app.domain.model.VodItem(
                                    id = entry.id,
                                    title = entry.title,
                                    category = if (entry.isSeries) "Series" else "Movie",
                                    rating = entry.rating,
                                    year = entry.year,
                                    posterUrl = entry.posterUrl,
                                    backdropUrl = entry.backdropUrl,
                                    streamUrls = emptyList(),
                                    isSeries = entry.isSeries,
                                )
                                context.startActivity(
                                    Intent(context, ContentDetailActivity::class.java)
                                        .putExtra(ContentDetailActivity.EXTRA_VOD, vod)
                                )
                            },
                            onDataChanged = onRefreshCompleted,
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickShortcutCard(
                    title = trAcc(lang, "قوائمي", "Ma liste", "My List"),
                    subtitle = when {
                        myListCount > 0 -> trAcc(lang, "$myListCount محفوظ", "$myListCount enregistrés", "$myListCount saved")
                        isGuest -> trAcc(lang, "سجّل الدخول", "Se connecter", "Sign in")
                        else -> trAcc(lang, "فارغة", "Vide", "Empty")
                    },
                    iconPath = CineMaxIconPaths.BOOKMARK,
                    onClick = {
                        ContinueWatchingAndMyListPages.showMyListFullPage(
                            ctx = context,
                            onOpenVod = { vod ->
                                context.startActivity(
                                    Intent(context, ContentDetailActivity::class.java)
                                        .putExtra(ContentDetailActivity.EXTRA_VOD, vod)
                                )
                            },
                            onDataChanged = onRefreshCompleted,
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                QuickShortcutCard(
                    title = trAcc(lang, "التحميلات", "Téléchargements", "Downloads"),
                    subtitle = if (downloadsCount > 0) {
                        trAcc(lang, "$downloadsCount محمّل", "$downloadsCount fichiers", "$downloadsCount saved")
                    } else {
                        trAcc(lang, "لا شيء بعد", "Aucun", "Nothing yet")
                    },
                    iconPath = CineMaxIconPaths.DOWNLOAD,
                    onClick = {
                        context.startActivity(DownloadsActivity.createIntent(context))
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // 3. Section: المشاهدة (Watching)
            CineMaxSettingsGroupCard(title = trAcc(lang, "المشاهدة", "Visionnage", "Watching")) {
                val watchingItems = listOf(
                    SettingsNavSpec(
                        id = "stats",
                        title = trAcc(lang, "إحصاءاتك", "Vos statistiques", "Your Stats"),
                        subtitle = trAcc(lang, "وقتك وعاداتك وتصنيفاتك من السجل كله", "Temps de visionnage et favoris", "Watch time, streaks & genres"),
                        iconPath = CineMaxIconPaths.STATS,
                        badgeColor = AccountColors.BadgeViolet,
                    ),
                    SettingsNavSpec(
                        id = "player",
                        title = trAcc(lang, "المشغّل", "Lecteur", "Player"),
                        subtitle = trAcc(lang, "الجودة، الترجمة، التشغيل التلقائي والإيماءات", "Qualité, sous-titres et lecture auto", "Quality, subtitles, autoplay & gestures"),
                        iconPath = CineMaxIconPaths.PLAY,
                        badgeColor = AccountColors.BadgeRed,
                    ),
                    SettingsNavSpec(
                        id = "downloads",
                        title = trAcc(lang, "التحميلات", "Téléchargements", "Downloads"),
                        subtitle = trAcc(lang, "مساحة الهاتف، التحميل الذكي والملفات المحمّلة", "Stockage, téléchargement intelligent", "Storage, smart downloads & offline files"),
                        iconPath = CineMaxIconPaths.DOWNLOAD,
                        badgeColor = AccountColors.BadgeEmerald,
                    ),
                    SettingsNavSpec(
                        id = "rooms",
                        title = trAcc(lang, "رومات المشاهدة", "Salons Watch Together", "Watch Rooms"),
                        subtitle = trAcc(lang, "شاهد مع أصدقائك بصوت متزامن", "Regardez ensemble en direct", "Watch live with friends in sync"),
                        iconPath = CineMaxIconPaths.WATCH_PARTY,
                        badgeColor = AccountColors.BadgePink,
                    ),
                    SettingsNavSpec(
                        id = "ai",
                        title = trAcc(lang, "مساعد Reyzo AI", "Assistant Reyzo AI", "Reyzo AI Assistant"),
                        subtitle = trAcc(lang, "اقتراحات ذكية حسب ذوقك السينمائي", "Recommandations personnalisées", "Smart picks tailored to your taste"),
                        iconPath = CineMaxIconPaths.AI_BRAIN,
                        badgeColor = AccountColors.BadgeSky,
                    ),
                )
                watchingItems.forEachIndexed { idx, item ->
                    CineMaxSettingsNavRow(item = item) {
                        when (item.id) {
                            "stats" -> {
                                if (isGuest) {
                                    openSignIn()
                                } else {
                                    val handle = FriendsManager.getCurrentUserKey(context)
                                    if (handle.isNotBlank()) PublicProfileSheet.show(context, handle)
                                    else ReyzoWrappedAndReferralSheet.generateAndShareWrappedStoryCard(context)
                                }
                            }
                            "player" -> onNavigateSubPage(AccountSubPage.Player)
                            "downloads" -> context.startActivity(DownloadsActivity.createIntent(context))
                            "rooms" -> (hostActivity as? MainActivity)?.findViewById<android.view.View>(com.primeott.app.R.id.navTabMatches)?.performClick()
                            "ai" -> context.startActivity(ReyzoAiActivity.createIntent(context))
                        }
                    }
                    if (idx < watchingItems.lastIndex) CineMaxSettingsDivider()
                }
            }

            // 4. Section: التطبيق (App)
            CineMaxSettingsGroupCard(title = trAcc(lang, "التطبيق", "Application", "App")) {
                val appItems = listOf(
                    SettingsNavSpec(
                        id = "notifications",
                        title = trAcc(lang, "الإشعارات", "Notifications", "Notifications"),
                        subtitle = trAcc(lang, "الحلقات الجديدة، الدعوات وتنبيهات النظام", "Alertes, invitations et mises à jour", "New episodes, invites & system alerts"),
                        iconPath = CineMaxIconPaths.BELL,
                        badgeColor = AccountColors.BadgeRed,
                    ),
                    SettingsNavSpec(
                        id = "appearance",
                        title = trAcc(lang, "المظهر", "Apparence", "Appearance"),
                        subtitle = "${if (CineMaxComposeColors.isHaloStyle) trAcc(lang, "هالة", "Halo", "Halo") else trAcc(lang, "صافي", "Épuré", "Clean")} · ${CineMaxComposeColors.currentAccent.localizedName(lang)}",
                        iconPath = CineMaxIconPaths.PALETTE,
                        badgeColor = AccountColors.BadgePurple,
                        trailingBadge = CineMaxComposeColors.currentAccent.localizedName(lang),
                    ),
                    SettingsNavSpec(
                        id = "bottom_bar",
                        title = trAcc(lang, "شريط التنقل السفلي", "Barre de navigation", "Bottom Navigation Bar"),
                        subtitle = currentStyleName,
                        iconPath = CineMaxIconPaths.NAV_BAR,
                        badgeColor = AccountColors.BadgeBlue,
                    ),
                    SettingsNavSpec(
                        id = "language",
                        title = trAcc(lang, "اللغة", "Langue", "Language"),
                        subtitle = trAcc(lang, "العربية، الفرنسية، الإنجليزية", "Arabe, Français, Anglais", "Arabic, French, English"),
                        iconPath = CineMaxIconPaths.GLOBE,
                        badgeColor = AccountColors.BadgeTeal,
                        trailingBadge = langLabel,
                    ),
                    SettingsNavSpec(
                        id = "privacy",
                        title = trAcc(lang, "القفل والخصوصية", "Verrouillage et confidentialité", "Lock & Privacy"),
                        subtitle = trAcc(lang, "قفل التطبيق وإخفاء المعاينة", "Verrouillage et confidentialité", "App lock & recents privacy"),
                        iconPath = CineMaxIconPaths.LOCK,
                        badgeColor = AccountColors.BadgeAmber,
                    ),
                )
                appItems.forEachIndexed { idx, item ->
                    CineMaxSettingsNavRow(item = item) {
                        when (item.id) {
                            "notifications" -> onNavigateSubPage(AccountSubPage.Notifications)
                            "appearance" -> onNavigateSubPage(AccountSubPage.Appearance)
                            "bottom_bar" -> BottomBarStyleManager.showBottomBarPickerSheet(context) {
                                onRefreshCompleted()
                            }
                            "language" -> showLanguageComposeSheet(context, hostActivity, lang)
                            "privacy" -> onNavigateSubPage(AccountSubPage.Privacy)
                        }
                    }
                    if (idx < appItems.lastIndex) CineMaxSettingsDivider()
                }
            }

            // 5. Section: متقدم (Advanced)
            CineMaxSettingsGroupCard(title = trAcc(lang, "متقدم", "Avancé", "Advanced")) {
                val advItems = listOf(
                    SettingsNavSpec(
                        id = "friends",
                        title = trAcc(lang, "الأصدقاء والدعوات", "Amis et invitations", "Friends & Invites"),
                        subtitle = trAcc(lang, "أضف أصدقاءك وشارك رومات المشاهدة", "Gérez vos amis Watch Together", "Manage friends & room invites"),
                        iconPath = CineMaxIconPaths.FRIENDS,
                        badgeColor = AccountColors.BadgeSky,
                    ),
                    SettingsNavSpec(
                        id = "storage",
                        title = trAcc(lang, "النظام والتخزين", "Système et stockage", "System & Storage"),
                        subtitle = trAcc(lang, "إدارة ذاكرة التخزين المؤقت والمساحة", "Cache et espace de stockage", "Cache management & storage info"),
                        iconPath = CineMaxIconPaths.STORAGE,
                        badgeColor = AccountColors.BadgeSlate,
                    ),
                    SettingsNavSpec(
                        id = "about",
                        title = trAcc(lang, "حول Reyzo TV", "À propos de Reyzo TV", "About Reyzo TV"),
                        subtitle = "${trAcc(lang, "الإصدار", "Version", "Version")} ${BuildConfig.VERSION_NAME}",
                        iconPath = CineMaxIconPaths.INFO,
                        badgeColor = AccountColors.BadgeBlue,
                    ),
                )
                advItems.forEachIndexed { idx, item ->
                    CineMaxSettingsNavRow(item = item) {
                        when (item.id) {
                            "friends" -> FriendsBottomSheet.show(context)
                            "storage" -> showCacheStorageComposeSheet(context, lang)
                            "about" -> showAboutReyzoComposeSheet(context, lang)
                        }
                    }
                    if (idx < advItems.lastIndex) CineMaxSettingsDivider()
                }
            }

            // 6. Sign Out Button (only when logged in)
            if (!isGuest) {
                val dangerShape = RoundedCornerShape(16.dp)
                val logoutIcon = rememberSvgIcon(CineMaxIconPaths.LOGOUT, filled = false, strokeWidth = 2.1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dangerShape)
                        .background(AccountColors.DangerBg, dangerShape)
                        .border(1.dp, AccountColors.DangerBorder, dangerShape)
                        .clickable {
                            showCineMaxConfirmComposeDialog(
                                context = context,
                                title = trAcc(lang, "تسجيل الخروج؟", "Se déconnecter ?", "Sign out?"),
                                message = trAcc(
                                    lang,
                                    "ستعود إلى وضع الزائر ويمكنك تسجيل الدخول مجدداً في أي وقت.",
                                    "Vous repasserez en mode invité et pourrez vous reconnecter à tout moment.",
                                    "You will switch back to Guest Mode and can sign back in anytime.",
                                ),
                                confirmText = trAcc(lang, "تسجيل الخروج", "Déconnexion", "Sign Out"),
                                cancelText = trAcc(lang, "إلغاء", "Annuler", "Cancel"),
                                isDestructive = true,
                                onConfirm = {
                                    authPrefs.edit()
                                        .putBoolean("is_guest", true)
                                        .remove("current_user")
                                        .remove("current_email")
                                        .remove("current_account_email")
                                        .apply()
                                    onRefreshCompleted()
                                },
                            )
                        }
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = logoutIcon,
                        contentDescription = null,
                        tint = AccountColors.DangerText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = trAcc(lang, "تسجيل الخروج", "Déconnexion", "Sign Out"),
                        color = AccountColors.DangerText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }

            // Bottom clearance for FloatingGlassBottomBar
            Spacer(modifier = Modifier.height(92.dp))
        }
    }
}

@Composable
private fun GuestHeaderCard(
    lang: String,
    onCreateAccount: () -> Unit,
    onSignIn: () -> Unit,
) {
    val cardShape = RoundedCornerShape(22.dp)
    val userIcon = rememberSvgIcon(CineMaxIconPaths.ACCOUNT, filled = false, strokeWidth = 1.9f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(CineMaxComposeColors.surface, cardShape)
            .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(Color(0xFF202026), CircleShape)
                .border(1.dp, Color(0x18FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = userIcon,
                contentDescription = null,
                tint = CineMaxComposeColors.TextSecondary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = trAcc(lang, "لم تسجّل الدخول", "Non connecté", "Not Signed In"),
            color = CineMaxComposeColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ReyzoCineMaxFontFamily,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = trAcc(
                lang,
                "سجّل الدخول لتفعيل المفضلة والتقييم ومزامنة السجل مع حسابك",
                "Connectez-vous pour synchroniser vos favoris, votre historique et vos listes",
                "Sign in to sync your favorites, watch history, and lists across devices",
            ),
            color = CineMaxComposeColors.TextMuted,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
            fontFamily = ReyzoCineMaxFontFamily,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Glossy White CTA ("إنشاء حساب")
            ReyzoGlossyWhiteButton(
                text = trAcc(lang, "إنشاء حساب", "Créer un compte", "Create Account"),
                onClick = onCreateAccount,
                height = 48.dp,
                modifier = Modifier.weight(1f),
            )
            // Dark Glass Pill ("تسجيل الدخول")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1C1C22), CircleShape)
                    .border(1.dp, Color(0x26FFFFFF), CircleShape)
                    .clickable(onClick = onSignIn),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = trAcc(lang, "تسجيل الدخول", "Connexion", "Sign In"),
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }
        }
    }
}

@Composable
private fun LoggedInProfileCard(
    displayName: String,
    username: String,
    lang: String,
    onEditClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CineMaxComposeColors.surface, shape)
            .border(1.dp, CineMaxComposeColors.HairlineBorder, shape)
            .clickable(onClick = onEditClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .cinemaxHaloChip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = displayName.firstOrNull()?.uppercase() ?: "R",
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ReyzoCineMaxFontFamily,
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayName,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ReyzoCineMaxFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "@$username · REYZO",
                color = CineMaxComposeColors.TextMuted,
                fontSize = 12.sp,
                fontFamily = ReyzoCineMaxFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .cinemaxHaloChip(CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = trAcc(lang, "تعديل", "Modifier", "Edit"),
                color = CineMaxComposeColors.haloOrTextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ReyzoCineMaxFontFamily,
            )
        }
    }
}

@Composable
private fun QuickShortcutCard(
    title: String,
    subtitle: String,
    iconPath: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val icon = rememberSvgIcon(iconPath, filled = false, strokeWidth = 2.0f)
    Column(
        modifier = modifier
            .clip(shape)
            .background(CineMaxComposeColors.surface, shape)
            .border(1.dp, CineMaxComposeColors.HairlineBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = CineMaxComposeColors.accentPrimary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = CineMaxComposeColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ReyzoCineMaxFontFamily,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = CineMaxComposeColors.TextMuted,
            fontSize = 11.sp,
            fontFamily = ReyzoCineMaxFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CineMaxSettingsGroupCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardShape = RoundedCornerShape(20.dp)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = CineMaxComposeColors.TextDim,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = ReyzoCineMaxFontFamily,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(CineMaxComposeColors.surface, cardShape)
                .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape),
            content = content,
        )
    }
}

@Composable
private fun CineMaxSettingsNavRow(
    item: SettingsNavSpec,
    onClick: () -> Unit,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val iconShape = RoundedCornerShape(10.dp)
    val rowIcon = rememberSvgIcon(item.iconPath, filled = false, strokeWidth = 2.0f)
    val chevronIcon = rememberSvgIcon(
        if (isRtl) CineMaxIconPaths.CHEVRON_LEFT else CineMaxIconPaths.CHEVRON_RIGHT,
        filled = false,
        strokeWidth = 2.0f,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Solid vibrant rounded-square vector badge (matches Screenshot 192908)
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(item.badgeColor, iconShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = rowIcon,
                contentDescription = item.title,
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = ReyzoCineMaxFontFamily,
            )
            if (!item.subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = item.subtitle,
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!item.trailingBadge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .background(Color(0x16FFFFFF), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = item.trailingBadge,
                    color = CineMaxComposeColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }
        }
        Icon(
            imageVector = chevronIcon,
            contentDescription = null,
            tint = CineMaxComposeColors.TextDim,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
fun CineMaxSettingsToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    checkedTrackColor: Color = CineMaxComposeColors.SuccessGreen,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = ReyzoCineMaxFontFamily,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        ReyzoIosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            checkedTrackColor = checkedTrackColor,
        )
    }
}

@Composable
fun CineMaxSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 1.dp,
        color = Color(0x0FFFFFFF),
    )
}

// =============================================================================
// FULL-SCREEN SUBPAGE 1: APPEARANCE ("المظهر") — Exact match to Screenshot 193251
// =============================================================================
@Composable
private fun AppearanceFullScreen(
    context: Context,
    lang: String,
    onBack: () -> Unit,
) {
    val cardShape = RoundedCornerShape(20.dp)
    val accent = CineMaxComposeColors.accentPrimary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding(),
    ) {
        CineMaxSubPageTopBar(
            title = trAcc(lang, "المظهر", "Apparence", "Appearance"),
            onBackClick = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CineMaxComposeColors.surface, cardShape)
                    .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape)
                    .padding(16.dp),
            ) {
                // 1. Style ("الأسلوب")
                Text(
                    text = trAcc(lang, "الأسلوب", "Style", "Style"),
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Text(
                    text = trAcc(lang, "كم يظهر لون الواجهة في التطبيق", "Intensité de la couleur d'accent", "How prominent the accent color appears"),
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StylePreviewTile(
                        title = trAcc(lang, "هالة", "Halo", "Halo"),
                        subtitle = trAcc(lang, "اللون في المختار والعناوين والأيقونات", "Couleur sur titres et icônes", "Accent on highlights, titles & icons"),
                        isHaloCard = true,
                        isSelected = CineMaxComposeColors.isHaloStyle,
                        accent = accent,
                        onClick = { CineMaxComposeColors.updateHalo(context, true) },
                        modifier = Modifier.weight(1f),
                    )
                    StylePreviewTile(
                        title = trAcc(lang, "صافي", "Épuré", "Clean"),
                        subtitle = trAcc(lang, "هادئ: اللون في الشارات والتقدّم فقط", "Calme : badges et progression", "Minimal: badges & progress only"),
                        isHaloCard = false,
                        isSelected = !CineMaxComposeColors.isHaloStyle,
                        accent = accent,
                        onClick = { CineMaxComposeColors.updateHalo(context, false) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                CineMaxSettingsDivider()
                Spacer(modifier = Modifier.height(16.dp))

                // 2. Mode ("الوضع")
                Text(
                    text = trAcc(lang, "الوضع", "Mode", "Mode"),
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReyzoPillChip(
                        label = trAcc(lang, "داكن", "Sombre", "Dark"),
                        selected = !CineMaxComposeColors.isOled,
                        onClick = { CineMaxComposeColors.updateOled(context, false) },
                    )
                    ReyzoPillChip(
                        label = trAcc(lang, "أسود كامل (OLED)", "Noir pur (OLED)", "Pure Black (OLED)"),
                        selected = CineMaxComposeColors.isOled,
                        onClick = { CineMaxComposeColors.updateOled(context, true) },
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                CineMaxSettingsDivider()
                Spacer(modifier = Modifier.height(16.dp))

                // 3. Accent Color ("لون الواجهة") — 3x2 Swatch Grid
                Text(
                    text = trAcc(lang, "لون الواجهة", "Couleur d'accent", "Interface Color"),
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Text(
                    text = trAcc(lang, "يتغيّر في التطبيق كله فوراً، والخلفية الداكنة تبقى كما هي", "S'applique instantanément partout", "Updates instantly across the entire app"),
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(12.dp))

                CineMaxComposeColors.AllAccents.chunked(3).forEach { rowAccents ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowAccents.forEach { preset ->
                            AccentSwatchTile(
                                accent = preset,
                                label = preset.localizedName(lang),
                                isSelected = preset == CineMaxComposeColors.currentAccent,
                                onClick = { CineMaxComposeColors.updateAccent(context, preset) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Bottom Bar Style Selector Shortcut Card
            CineMaxSettingsGroupCard(title = trAcc(lang, "شريط التنقل", "Navigation", "Navigation")) {
                CineMaxSettingsNavRow(
                    item = SettingsNavSpec(
                        id = "nav_bar_picker",
                        title = trAcc(lang, "تخصيص شريط التنقل السفلي", "Style de barre inférieure", "Customize Bottom Bar"),
                        subtitle = trAcc(lang, "اختر من بين 19+ تصميماً بما فيها الزجاج العائم #2", "19+ styles dont Verre Flottant #2", "Choose from 19+ styles including Floating Glass #2"),
                        iconPath = CineMaxIconPaths.NAV_BAR,
                        badgeColor = AccountColors.BadgeBlue,
                    ),
                ) {
                    BottomBarStyleManager.showBottomBarPickerSheet(context) {}
                }
            }

            Spacer(modifier = Modifier.height(92.dp))
        }
    }
}

@Composable
private fun StylePreviewTile(
    title: String,
    subtitle: String,
    isHaloCard: Boolean,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val previewShape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF16161A), shape)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accent else Color(0x14FFFFFF),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(previewShape)
                .background(
                    if (isHaloCard) {
                        Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), CineMaxComposeColors.DarkBackground))
                    } else {
                        Brush.verticalGradient(listOf(CineMaxComposeColors.DarkBackground, CineMaxComposeColors.DarkBackground))
                    },
                )
                .padding(8.dp),
        ) {
            // Mini mock pill row matching Screenshot 193251
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(26.dp)
                        .height(14.dp)
                        .background(if (isHaloCard) accent else Color.White, CircleShape),
                )
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(14.dp)
                        .background(Color(0x26FFFFFF), CircleShape),
                )
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(14.dp)
                        .background(Color(0x26FFFFFF), CircleShape),
                )
            }
            // Bottom 3dp progress bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color(0x1FFFFFFF), CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(3.dp)
                        .background(accent, CircleShape),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = CineMaxComposeColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ReyzoCineMaxFontFamily,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = CineMaxComposeColors.TextMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontFamily = ReyzoCineMaxFontFamily,
        )
    }
}

@Composable
private fun AccentSwatchTile(
    accent: CineMaxComposeAccent,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val previewShape = RoundedCornerShape(10.dp)
    val icon = rememberSvgIcon(
        pathData = if (isSelected) CineMaxIconPaths.CHECK else CineMaxIconPaths.PLAY,
        filled = !isSelected,
        strokeWidth = if (isSelected) 2.5f else 1.5f,
    )
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF16161A), shape)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accent.primary else Color(0x14FFFFFF),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(previewShape)
                .background(Brush.horizontalGradient(listOf(accent.dark, accent.primary.copy(alpha = 0.45f)))),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(accent.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(accent.primary, CircleShape),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = CineMaxComposeColors.TextPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = ReyzoCineMaxFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// =============================================================================
// FULL-SCREEN SUBPAGE 2: NOTIFICATIONS ("الإشعارات") — Matches NotificationsAndTooltip.kt
// =============================================================================
@Composable
private fun NotificationsFullScreen(
    context: Context,
    lang: String,
    onBack: () -> Unit,
) {
    val systemEnabled = remember { ReyzoNotificationCenter.hasSystemPermission(context) }
    var masterEnabled by remember { mutableStateOf(ReyzoNotificationCenter.isMasterEnabled(context)) }
    var adminAlerts by remember { mutableStateOf(ReyzoNotificationCenter.isAdminAlertsEnabled(context)) }
    var roomInvites by remember { mutableStateOf(ReyzoNotificationCenter.isRoomInvitesEnabled(context)) }
    var friendRequests by remember { mutableStateOf(ReyzoNotificationCenter.isFriendRequestsEnabled(context)) }
    var soundOn by remember { mutableStateOf(ReyzoNotificationCenter.isSoundEnabled(context)) }
    var vibrateOn by remember { mutableStateOf(ReyzoNotificationCenter.isVibrateEnabled(context)) }
    var checkedLabel by remember { mutableStateOf(trAcc(lang, "الآن", "À l'instant", "Just now")) }
    val bellIcon = rememberSvgIcon(CineMaxIconPaths.BELL, filled = false, strokeWidth = 1.8f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding(),
    ) {
        CineMaxSubPageTopBar(
            title = trAcc(lang, "الإشعارات", "Notifications", "Notifications"),
            onBackClick = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!systemEnabled) {
                val warnShape = RoundedCornerShape(16.dp)
                val warnRed = Color(0xFFF87171)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(warnShape)
                        .background(warnRed.copy(alpha = 0.14f), warnShape)
                        .border(1.dp, warnRed.copy(alpha = 0.35f), warnShape)
                        .clickable {
                            runCatching {
                                val intent = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        }
                        .padding(14.dp),
                ) {
                    Text(
                        text = trAcc(
                            lang,
                            "إشعارات الهاتف مطفأة · اضغط لتفعيلها حتى تصلك التنبيهات خارج التطبيق",
                            "Notifications système désactivées · Appuyez pour activer",
                            "System notifications are off · Tap to enable outside-app alerts",
                        ),
                        color = warnRed,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }

            CineMaxSettingsGroupCard(title = trAcc(lang, "تفضيلات الإشعارات", "Préférences", "Preferences")) {
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "تفعيل الإشعارات", "Activer les notifications", "Enable Notifications"),
                    subtitle = trAcc(lang, "استلام كل التنبيهات داخل وخارج التطبيق", "Recevoir toutes les alertes", "Receive alerts inside and outside the app"),
                    checked = masterEnabled,
                    onCheckedChange = {
                        masterEnabled = it
                        ReyzoNotificationCenter.setMasterEnabled(context, it)
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "تنبيهات التحديثات والإعلانات", "Annonces et mises à jour", "Updates & Announcements"),
                    checked = adminAlerts,
                    onCheckedChange = {
                        adminAlerts = it
                        ReyzoNotificationCenter.setAdminAlertsEnabled(context, it)
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "دعوات رومات المشاهدة", "Invitations aux salons", "Watch Room Invites"),
                    checked = roomInvites,
                    onCheckedChange = {
                        roomInvites = it
                        ReyzoNotificationCenter.setRoomInvitesEnabled(context, it)
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "طلبات الصداقة", "Demandes d'amis", "Friend Requests"),
                    checked = friendRequests,
                    onCheckedChange = {
                        friendRequests = it
                        ReyzoNotificationCenter.setFriendRequestsEnabled(context, it)
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "صوت التنبيه", "Son", "Notification Sound"),
                    checked = soundOn,
                    onCheckedChange = {
                        soundOn = it
                        ReyzoNotificationCenter.setSoundEnabled(context, it)
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "الاهتزاز", "Vibration", "Vibration"),
                    checked = vibrateOn,
                    onCheckedChange = {
                        vibrateOn = it
                        ReyzoNotificationCenter.setVibrateEnabled(context, it)
                    },
                )
            }

            // Status / Empty Card
            val emptyShape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(emptyShape)
                    .background(CineMaxComposeColors.surface, emptyShape)
                    .border(1.dp, CineMaxComposeColors.HairlineBorder, emptyShape)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(Color(0x14FFFFFF), CircleShape)
                        .border(1.dp, Color(0x1FFFFFFF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = bellIcon,
                        contentDescription = null,
                        tint = CineMaxComposeColors.TextSecondary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = trAcc(lang, "أنت على اطلاع بكل جديد", "Vous êtes à jour", "You're all caught up"),
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${trAcc(lang, "آخر تحقّق:", "Dernière vérification :", "Last checked:")} $checkedLabel",
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(14.dp))
                ReyzoPillChip(
                    label = trAcc(lang, "تحقّق الآن", "Vérifier maintenant", "Check Now"),
                    selected = true,
                    onClick = {
                        ReyzoNotificationCenter.scheduleQuickBackgroundCheck(context, 1L)
                        checkedLabel = trAcc(lang, "تم التحقق الآن", "Vérifié à l'instant", "Checked just now")
                    },
                )
            }

            Spacer(modifier = Modifier.height(92.dp))
        }
    }
}

// =============================================================================
// FULL-SCREEN SUBPAGE 3: PLAYER SETTINGS ("المشغّل") — Exact match to Screenshot 193015
// =============================================================================
@Composable
private fun PlayerSettingsFullScreen(
    context: Context,
    lang: String,
    onBack: () -> Unit,
) {
    val playerPrefs = remember { context.getSharedPreferences("cmx_player", Context.MODE_PRIVATE) }
    var autoNext by remember { mutableStateOf(UserPreferencesManager.isAutoPlayNextEpisode(context)) }
    var autoIntro by remember { mutableStateOf(playerPrefs.getBoolean("auto_intro", true)) }
    var swipeGestures by remember { mutableStateOf(playerPrefs.getBoolean("g_hseek", true)) }
    var vertGestures by remember { mutableStateOf(playerPrefs.getBoolean("g_vert", true)) }
    var boostAudio by remember { mutableStateOf(playerPrefs.getBoolean("boost", false)) }
    var showAiOrb by remember { mutableStateOf(UserPreferencesManager.isShowFloatingAiOrb(context)) }
    var qualityIdx by remember { mutableIntStateOf(UserPreferencesManager.getPreferredQualityIdx(context)) }
    var subLang by remember { mutableStateOf(UserPreferencesManager.getPreferredSubtitleLang(context)) }

    val qualityOptions = listOf(
        0 to trAcc(lang, "تلقائي", "Auto", "Auto"),
        1 to "1080p",
        2 to "720p",
        3 to "480p",
    )
    val subOptions = listOf(
        "ar" to trAcc(lang, "العربية", "Arabe", "Arabic"),
        "en" to "English",
        "fr" to "Français",
        "off" to trAcc(lang, "إيقاف", "Désactivé", "Off"),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding(),
    ) {
        CineMaxSubPageTopBar(
            title = trAcc(lang, "المشغّل", "Lecteur", "Player"),
            onBackClick = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CineMaxSettingsGroupCard(title = trAcc(lang, "التشغيل والجودة", "Lecture et qualité", "Playback & Quality")) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = trAcc(lang, "الجودة المفضلة", "Qualité préférée", "Preferred Quality"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        qualityOptions.forEach { (idx, label) ->
                            ReyzoPillChip(
                                label = label,
                                selected = qualityIdx == idx,
                                onClick = {
                                    qualityIdx = idx
                                    context.getSharedPreferences("reyzo_user_prefs", Context.MODE_PRIVATE)
                                        .edit().putInt("preferred_quality_idx", idx).apply()
                                },
                            )
                        }
                    }
                }
                CineMaxSettingsDivider()
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = trAcc(lang, "لغة الترجمة الافتراضية", "Langue des sous-titres", "Default Subtitle Language"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        subOptions.forEach { (code, label) ->
                            ReyzoPillChip(
                                label = label,
                                selected = subLang == code,
                                onClick = {
                                    subLang = code
                                    context.getSharedPreferences("reyzo_user_prefs", Context.MODE_PRIVATE)
                                        .edit().putString("preferred_subtitle_lang", code).apply()
                                },
                            )
                        }
                    }
                }
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "تشغيل الحلقة التالية تلقائياً", "Épisode suivant automatique", "Auto-Play Next Episode"),
                    subtitle = trAcc(lang, "تجهيز وتشغيل الحلقة التالية عند النهاية", "Enchaîne automatiquement l'épisode suivant", "Automatically starts the next episode"),
                    checked = autoNext,
                    onCheckedChange = {
                        autoNext = it
                        UserPreferencesManager.setAutoPlayNextEpisode(context, it)
                        playerPrefs.edit().putBoolean("auto_next", it).apply()
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "تخطّي المقدمة تلقائياً", "Passer l'intro automatiquement", "Auto-Skip Intro"),
                    checked = autoIntro,
                    onCheckedChange = {
                        autoIntro = it
                        playerPrefs.edit().putBoolean("auto_intro", it).apply()
                    },
                )
            }

            CineMaxSettingsGroupCard(title = trAcc(lang, "الإيماءات والصوت", "Gestes et audio", "Gestures & Audio")) {
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "سحب أفقي للتقديم والتأخير", "Glissement horizontal", "Horizontal Seek Gesture"),
                    checked = swipeGestures,
                    onCheckedChange = {
                        swipeGestures = it
                        playerPrefs.edit().putBoolean("g_hseek", it).apply()
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "سحب عمودي للسطوع والصوت", "Glissement vertical luminosité/volume", "Vertical Brightness & Volume"),
                    checked = vertGestures,
                    onCheckedChange = {
                        vertGestures = it
                        playerPrefs.edit().putBoolean("g_vert", it).apply()
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "تعزيز الصوت", "Amplification audio", "Audio Boost"),
                    checked = boostAudio,
                    onCheckedChange = {
                        boostAudio = it
                        playerPrefs.edit().putBoolean("boost", it).apply()
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "زر Reyzo AI العائم", "Bouton flottant Reyzo AI", "Floating Reyzo AI Button"),
                    checked = showAiOrb,
                    onCheckedChange = {
                        showAiOrb = it
                        UserPreferencesManager.setShowFloatingAiOrb(context, it)
                    },
                )
            }

            Spacer(modifier = Modifier.height(92.dp))
        }
    }
}

// =============================================================================
// FULL-SCREEN SUBPAGE 4: LOCK & PRIVACY ("القفل والخصوصية") — Exact match to Screenshot 193347
// =============================================================================
@Composable
private fun PrivacyLockFullScreen(
    context: Context,
    hostActivity: Activity?,
    lang: String,
    onBack: () -> Unit,
) {
    val lockPrefs = remember { context.getSharedPreferences("cmx_lock", Context.MODE_PRIVATE) }
    var lockMode by remember {
        mutableStateOf(
            lockPrefs.getString("mode", null)
                ?: if (lockPrefs.getBoolean("app", false)) "bio" else "none",
        )
    }
    var lockScope by remember { mutableStateOf(lockPrefs.getString("scope", "all") ?: "all") }
    var hideRecent by remember { mutableStateOf(lockPrefs.getBoolean("recent", false)) }

    fun persistLock(mode: String = lockMode, scope: String = lockScope, recent: Boolean = hideRecent) {
        lockPrefs.edit()
            .putString("mode", mode)
            .putBoolean("app", mode != "none")
            .putString("scope", scope)
            .putBoolean("recent", recent)
            .apply()
        val window = hostActivity?.window ?: (context as? Activity)?.window
        if (recent) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val modeOptions = listOf(
        "none" to trAcc(lang, "بلا قفل", "Aucun", "No Lock"),
        "bio" to trAcc(lang, "البصمة أو الوجه", "Biométrie", "Biometrics"),
        "pin" to trAcc(lang, "رمز PIN", "Code PIN", "PIN Code"),
    )
    val scopeOptions = listOf(
        "all" to trAcc(lang, "التطبيق كله", "Toute l'application", "Entire App"),
        "history" to trAcc(lang, "سجل المشاهدة فقط", "Historique uniquement", "Watch History Only"),
    )
    val cardShape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding(),
    ) {
        CineMaxSubPageTopBar(
            title = trAcc(lang, "القفل والخصوصية", "Verrouillage et confidentialité", "Lock & Privacy"),
            onBackClick = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(CineMaxComposeColors.surface, cardShape)
                    .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape),
            ) {
                // 1. قفل التطبيق
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = trAcc(lang, "قفل التطبيق", "Verrouillage de l'application", "App Lock"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = trAcc(
                            lang,
                            "اختر طريقة لحماية ما تشاهده",
                            "Choisissez comment protéger ce que vous regardez",
                            "Choose how to protect what you watch",
                        ),
                        color = CineMaxComposeColors.TextMuted,
                        fontSize = 12.5.sp,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        modeOptions.forEach { (key, label) ->
                            ReyzoPillChip(
                                label = label,
                                selected = lockMode == key,
                                onClick = {
                                    lockMode = key
                                    persistLock(mode = key)
                                },
                            )
                        }
                    }
                }

                CineMaxSettingsDivider()

                // 2. ما الذي يُقفل
                val scopeEnabled = lockMode != "none"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (scopeEnabled) 1f else 0.42f)
                        .padding(16.dp),
                ) {
                    Text(
                        text = trAcc(lang, "ما الذي يُقفل", "Ce qui est verrouillé", "What gets locked"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        scopeOptions.forEach { (key, label) ->
                            ReyzoPillChip(
                                label = label,
                                selected = lockScope == key,
                                onClick = {
                                    if (scopeEnabled) {
                                        lockScope = key
                                        persistLock(scope = key)
                                    }
                                },
                            )
                        }
                    }
                }

                CineMaxSettingsDivider()

                // 3. إخفاء المحتوى في التطبيقات الأخيرة
                CineMaxSettingsToggleRow(
                    title = trAcc(
                        lang,
                        "إخفاء المحتوى في التطبيقات الأخيرة",
                        "Masquer le contenu dans les apps récentes",
                        "Hide content in recent apps",
                    ),
                    subtitle = trAcc(
                        lang,
                        "تظهر شاشة فارغة بدل ما تشاهده عند التنقل بين التطبيقات (وتُمنع لقطات الشاشة)",
                        "Affiche un écran vide lors du changement d'application (bloque les captures d'écran)",
                        "Shows a blank screen when switching apps (and blocks screenshots)",
                    ),
                    checked = hideRecent,
                    onCheckedChange = {
                        hideRecent = it
                        persistLock(recent = it)
                    },
                )
            }

            Spacer(modifier = Modifier.height(92.dp))
        }
    }
}

// =============================================================================
// COMPOSE POPUP SHEETS FOR SETTINGS (LANGUAGE, CACHE/STORAGE, PRIVACY, ABOUT, AUTH, CONFIRM)
// =============================================================================
fun showLanguageComposeSheet(
    context: Context,
    hostActivity: Activity?,
    currentLang: String,
) {
    showCineMaxComposeBottomSheet(context) { dismiss ->
        var selected by remember { mutableStateOf(currentLang) }
        val options = listOf(
            Triple("ar", "العربية", "واجهة عربية كاملة مع اتجاه RTL"),
            Triple("fr", "Français", "Interface complète en français"),
            Triple("en", "English", "Full English interface"),
        )
        CineMaxBottomSheetFrame(
            title = trAcc(selected, "لغة التطبيق", "Langue de l'application", "App Language"),
            subtitle = trAcc(selected, "اختر لغتك المفضلة للتطبيق وترجمة الأفلام", "Choisissez la langue de l'interface", "Choose your preferred interface language"),
            doneText = trAcc(selected, "تم", "Terminé", "Done"),
            onDone = {
                dismiss()
                if (selected != currentLang) {
                    SessionManager.setLanguage(context, selected)
                    hostActivity?.recreate()
                }
            },
            onClose = dismiss,
        ) {
            options.forEach { (code, name, desc) ->
                val isSelected = selected == code
                val shape = RoundedCornerShape(16.dp)
                val checkIcon = rememberSvgIcon(CineMaxIconPaths.CHECK, filled = false, strokeWidth = 2.5f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (isSelected) CineMaxComposeColors.accentPrimary.copy(alpha = 0.16f) else Color(0xFF1A1A20),
                            shape,
                        )
                        .border(
                            1.dp,
                            if (isSelected) CineMaxComposeColors.accentPrimary else Color(0x18FFFFFF),
                            shape,
                        )
                        .clickable { selected = code }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            color = CineMaxComposeColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = ReyzoCineMaxFontFamily,
                        )
                        Text(
                            text = desc,
                            color = CineMaxComposeColors.TextMuted,
                            fontSize = 12.sp,
                            fontFamily = ReyzoCineMaxFontFamily,
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(CineMaxComposeColors.accentPrimary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(checkIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun calculateDirSizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    dir.walkTopDown().forEach { f -> if (f.isFile) total += f.length() }
    return total
}

fun showCacheStorageComposeSheet(context: Context, lang: String) {
    showCineMaxComposeBottomSheet(context) { dismiss ->
        var cacheBytes by remember { mutableStateOf(calculateDirSizeBytes(context.cacheDir)) }
        val formattedCache = remember(cacheBytes) {
            val mb = cacheBytes / (1024.0 * 1024.0)
            String.format(java.util.Locale.US, "%.1f MB", mb)
        }
        CineMaxBottomSheetFrame(
            title = trAcc(lang, "النظام والتخزين", "Système et stockage", "System & Storage"),
            subtitle = trAcc(lang, "إدارة الملفات المؤقتة لتسريع التطبيق", "Gérez le cache temporaire", "Manage temporary cache files"),
            doneText = trAcc(lang, "تم", "Terminé", "Done"),
            onDone = dismiss,
            onClose = dismiss,
        ) {
            val cardShape = RoundedCornerShape(18.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1A1A20), cardShape)
                    .border(1.dp, Color(0x18FFFFFF), cardShape)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trAcc(lang, "الذاكرة المؤقتة (Cache)", "Cache temporaire", "Temporary Cache"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Text(
                        text = formattedCache,
                        color = CineMaxComposeColors.TextMuted,
                        fontSize = 13.sp,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
                ReyzoPillChip(
                    label = trAcc(lang, "مسح الكاش", "Vider", "Clear Cache"),
                    selected = true,
                    onClick = {
                        runCatching {
                            context.cacheDir?.listFiles()?.forEach { f ->
                                if (f.name != "reyzo_vod_media_cache") f.deleteRecursively()
                            }
                        }
                        cacheBytes = calculateDirSizeBytes(context.cacheDir)
                        Toast.makeText(
                            context,
                            trAcc(lang, "تم مسح الذاكرة المؤقتة بنجاح", "Cache vidé avec succès", "Cache cleared"),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
            }
        }
    }
}

fun showPrivacyLockComposeSheet(context: Context, lang: String) {
    val lockPrefs = context.getSharedPreferences("cmx_lock", Context.MODE_PRIVATE)
    showCineMaxComposeBottomSheet(context) { dismiss ->
        var lockEnabled by remember { mutableStateOf(lockPrefs.getBoolean("app", false)) }
        var hideRecent by remember { mutableStateOf(lockPrefs.getBoolean("recent", false)) }
        CineMaxBottomSheetFrame(
            title = trAcc(lang, "القفل والخصوصية", "Verrouillage et confidentialité", "Lock & Privacy"),
            doneText = trAcc(lang, "تم", "Terminé", "Done"),
            onDone = dismiss,
            onClose = dismiss,
        ) {
            CineMaxSettingsGroupCard(title = trAcc(lang, "الحماية", "Protection", "Protection")) {
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "قفل التطبيق عند الفتح", "Verrouiller à l'ouverture", "Lock App on Launch"),
                    checked = lockEnabled,
                    onCheckedChange = {
                        lockEnabled = it
                        lockPrefs.edit().putBoolean("app", it).apply()
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trAcc(lang, "إخفاء المعاينة في المهام الأخيرة", "Masquer dans les apps récentes", "Hide in Recent Apps"),
                    checked = hideRecent,
                    onCheckedChange = {
                        hideRecent = it
                        lockPrefs.edit().putBoolean("recent", it).apply()
                    },
                )
            }
        }
    }
}

fun showAboutReyzoComposeSheet(context: Context, lang: String) {
    showCineMaxComposeBottomSheet(context) { dismiss ->
        CineMaxBottomSheetFrame(
            title = trAcc(lang, "حول Reyzo TV", "À propos de Reyzo TV", "About Reyzo TV"),
            subtitle = "Reyzo TV v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
            doneText = trAcc(lang, "تم", "Terminé", "Done"),
            onDone = dismiss,
            onClose = dismiss,
        ) {
            val tgUrl = SessionManager.TELEGRAM_CHANNEL_URL.ifBlank { "https://t.me/reyzo_official" }
            val tgIcon = rememberSvgIcon(CineMaxIconPaths.TELEGRAM, filled = false, strokeWidth = 2.0f)
            val rowShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(Color(0xFF1A1A20), rowShape)
                    .border(1.dp, Color(0xFF2AABEE).copy(alpha = 0.35f), rowShape)
                    .clickable {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tgUrl)))
                        }
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color(0xFF2AABEE), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(tgIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trAcc(lang, "قناة Reyzo TV على تيليجرام", "Chaîne Telegram Reyzo TV", "Reyzo TV Telegram Channel"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Text(
                        text = trAcc(lang, "التحديثات المباشرة والدعم الفني", "Mises à jour et support", "Live updates & community support"),
                        color = CineMaxComposeColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }
        }
    }
}

fun showCineMaxAuthBottomSheet(
    context: Context,
    initialRegister: Boolean = false,
    onOpenFullLogin: () -> Unit,
    onOpenFullRegister: () -> Unit,
) {
    val lang = SessionManager.getLanguage(context)
    showCineMaxComposeBottomSheet(context) { dismiss ->
        var isReg by remember { mutableStateOf(initialRegister) }
        val googleIcon = rememberSvgIcon(CineMaxIconPaths.GOOGLE_G, filled = true, strokeWidth = 0.5f)
        CineMaxBottomSheetFrame(
            title = if (isReg) trAcc(lang, "إنشاء حساب جديد", "Créer un compte", "Create Account")
            else trAcc(lang, "تسجيل الدخول", "Connexion", "Sign In"),
            subtitle = trAcc(
                lang,
                "سجّل الدخول لمزامنة مفضلتك وسجل مشاهداتك على كل أجهزتك",
                "Synchronisez vos favoris et votre historique sur tous vos appareils",
                "Sign in to sync your favorites and watch history across devices",
            ),
            doneText = null,
            onDone = null,
            onClose = dismiss,
        ) {
            // Segmented pill switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(Color(0x14FFFFFF), CircleShape)
                    .border(1.dp, Color(0x1FFFFFFF), CircleShape)
                    .padding(3.dp),
            ) {
                listOf(
                    false to trAcc(lang, "تسجيل الدخول", "Connexion", "Sign In"),
                    true to trAcc(lang, "حساب جديد", "Inscription", "Sign Up"),
                ).forEach { (regTab, label) ->
                    val active = isReg == regTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(CircleShape)
                            .then(if (active) Modifier.cinemaxAccentSurface(CircleShape) else Modifier)
                            .clickable { isReg = regTab },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else CineMaxComposeColors.TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = ReyzoCineMaxFontFamily,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            ReyzoGlossyWhiteButton(
                text = if (isReg) trAcc(lang, "المتابعة لإنشاء الحساب", "Continuer l'inscription", "Continue to Sign Up")
                else trAcc(lang, "المتابعة لتسجيل الدخول", "Continuer la connexion", "Continue to Sign In"),
                onClick = {
                    dismiss()
                    if (isReg) onOpenFullRegister() else onOpenFullLogin()
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(Color(0x14FFFFFF), CircleShape)
                    .border(1.dp, Color(0x2EFFFFFF), CircleShape)
                    .clickable {
                        dismiss()
                        onOpenFullLogin()
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(googleIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = trAcc(lang, "المتابعة بحساب Google", "Continuer avec Google", "Continue with Google"),
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }
        }
    }
}

fun showCineMaxConfirmComposeDialog(
    context: Context,
    title: String,
    message: String,
    confirmText: String,
    cancelText: String = "إلغاء",
    isDestructive: Boolean = true,
    cancelable: Boolean = true,
    onConfirm: () -> Unit,
    onCancel: () -> Unit = {},
): android.app.Dialog {
    return showCineMaxComposeDialog(context = context, cancelable = cancelable) { dismiss ->
        val shape = RoundedCornerShape(26.dp)
        val confirmBg = if (isDestructive) Color(0x24E50914) else CineMaxComposeColors.accentPrimary
        val confirmFg = if (isDestructive) Color(0xFFFF6B70) else Color.White
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .cinemaxSolidSheet(shape)
                .padding(22.dp),
        ) {
            Text(
                text = title,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ReyzoCineMaxFontFamily,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                color = CineMaxComposeColors.TextMuted,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                fontFamily = ReyzoCineMaxFontFamily,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(Color(0x16FFFFFF), CircleShape)
                        .clickable {
                            dismiss()
                            onCancel()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = cancelText,
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(CircleShape)
                        .background(confirmBg, CircleShape)
                        .clickable {
                            dismiss()
                            onConfirm()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = confirmText,
                        color = confirmFg,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }
        }
    }
}
