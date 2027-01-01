package com.primeott.app.design.cinemax

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AppStrings
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.friends.FriendsManager
import com.primeott.app.presentation.watch.WatchRoomActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NotificationItemUi(
    val id: String,
    val title: String,
    val body: String,
    val timeLabel: String,
    val roomCode: String? = null,
)

/**
 * Full-Screen Notifications Activity ("الإشعارات") — strictly Full Screen, never a Popup.
 * Matches CineMax Notifications screen with real system notification status banner,
 * Check Now refresh, clean vector bell empty state, and Notifications Settings Bottom Sheet.
 */
class CineMaxNotificationsActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        CineMaxColors.loadFromPrefs(this)
        LocaleHelper.applyLayoutDirection(this)

        setContent {
            CineMaxTheme {
                NotificationsFullScreen(
                    onBack = { finish() },
                    onOpenSystemNotificationSettings = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                        }
                        runCatching { startActivity(intent) }
                    },
                    onOpenSettingsSheet = { showNotificationsSettingsSheet(this) },
                )
            }
        }
    }
}

fun showNotificationsSettingsSheet(context: Context) {
    val prefs = context.getSharedPreferences("cmx_notif", Context.MODE_PRIVATE)
    CineMaxComposeHost.showBottomSheet(context) { dismiss ->
        var newEpisodes by remember { mutableStateOf(prefs.getBoolean("new_ep", true)) }
        var downloadsDone by remember { mutableStateOf(prefs.getBoolean("dl_done", true)) }
        var roomInvites by remember { mutableStateOf(prefs.getBoolean("room_invites", true)) }
        var appUpdates by remember { mutableStateOf(prefs.getBoolean("app_updates", true)) }

        CineMaxBottomSheetFrame(
            title = AppStrings.get(context, "إعدادات الإشعارات", "Paramètres des notifications", "Notification Settings"),
            doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
            onDone = {
                prefs.edit()
                    .putBoolean("new_ep", newEpisodes)
                    .putBoolean("dl_done", downloadsDone)
                    .putBoolean("room_invites", roomInvites)
                    .putBoolean("app_updates", appUpdates)
                    .apply()
                dismiss()
            },
        ) {
            CineMaxSettingsGroupCard {
                CineMaxToggleRow(
                    title = AppStrings.get(context, "الحلقات الجديدة", "Nouveaux épisodes", "New Episodes"),
                    subtitle = AppStrings.get(context, "تنبيه عند صدور حلقات جديدة لمسلسلاتك", "Alertes pour vos séries suivies", "Alerts when tracked shows air new episodes"),
                    checked = newEpisodes,
                    onCheckedChange = { newEpisodes = it },
                )
                CineMaxSettingsDivider()
                CineMaxToggleRow(
                    title = AppStrings.get(context, "اكتمال التحميلات", "Téléchargements terminés", "Completed Downloads"),
                    checked = downloadsDone,
                    onCheckedChange = { downloadsDone = it },
                )
                CineMaxSettingsDivider()
                CineMaxToggleRow(
                    title = AppStrings.get(context, "دعوات رومات المشاهدة", "Invitations Watch Together", "Watch Party Invites"),
                    checked = roomInvites,
                    onCheckedChange = { roomInvites = it },
                )
                CineMaxSettingsDivider()
                CineMaxToggleRow(
                    title = AppStrings.get(context, "أخبار وتحديثات REYZO", "Actualités et mises à jour REYZO", "REYZO News & Updates"),
                    checked = appUpdates,
                    onCheckedChange = { appUpdates = it },
                )
            }
        }
    }
}

@Composable
private fun NotificationsFullScreen(
    onBack: () -> Unit,
    onOpenSystemNotificationSettings: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSystemEnabled = remember { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    var isChecking by remember { mutableStateOf(false) }
    var lastCheckedText by remember {
        mutableStateOf(AppStrings.get(context, "لم نتحقّق بعد", "Pas encore vérifié", "Not checked yet"))
    }
    var notifications by remember {
        mutableStateOf(
            buildList {
                if (SessionManager.ANNOUNCEMENT_TEXT.isNotBlank()) {
                    add(
                        NotificationItemUi(
                            id = "announcement",
                            title = AppStrings.get(context, "إعلان REYZO", "Annonce REYZO", "REYZO Announcement"),
                            body = SessionManager.ANNOUNCEMENT_TEXT,
                            timeLabel = AppStrings.get(context, "الآن", "Maintenant", "Now"),
                        ),
                    )
                }
            },
        )
    }

    fun runCheckNow() {
        if (isChecking) return
        scope.launch {
            isChecking = true
            val invites = runCatching { FriendsManager.sendHeartbeat(context) }.getOrDefault(emptyList())
            delay(450L)
            val list = mutableListOf<NotificationItemUi>()
            if (SessionManager.ANNOUNCEMENT_TEXT.isNotBlank()) {
                list.add(
                    NotificationItemUi(
                        id = "announcement",
                        title = AppStrings.get(context, "إعلان REYZO", "Annonce REYZO", "REYZO Announcement"),
                        body = SessionManager.ANNOUNCEMENT_TEXT,
                        timeLabel = AppStrings.get(context, "الآن", "Maintenant", "Now"),
                    ),
                )
            }
            invites.forEach { inv ->
                list.add(
                    NotificationItemUi(
                        id = inv.inviteId,
                        title = AppStrings.get(context, "دعوة غرفة مشاهدة من ${inv.fromDisplayName}", "Invitation de ${inv.fromDisplayName}", "Watch invite from ${inv.fromDisplayName}"),
                        body = "${inv.roomName} · ${inv.roomCode}",
                        timeLabel = AppStrings.get(context, "مباشر", "En direct", "Live"),
                        roomCode = inv.roomCode,
                    ),
                )
            }
            notifications = list
            lastCheckedText = SimpleDateFormat("HH:mm", Locale.US).format(Date())
            isChecking = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .cinemaxHaloChip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.ChevronEnd,
                        contentDescription = null,
                        tint = CineMaxColors.TextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = AppStrings.get(context, "الإشعارات", "Notifications", "Notifications"),
                    color = CineMaxColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CineMaxFontFamily,
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0x16FFFFFF), CircleShape)
                    .border(1.dp, Color(0x1FFFFFFF), CircleShape)
                    .clickable(onClick = onOpenSettingsSheet)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
            ) {
                Text(
                    text = AppStrings.get(context, "إعدادات الإشعارات", "Paramètres", "Settings"),
                    color = CineMaxColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CineMaxFontFamily,
                )
            }
        }

        // System Notifications Warning Banner
        if (!isSystemEnabled) {
            val warnShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(warnShape)
                    .background(Color(0x24F87171), warnShape)
                    .border(1.dp, Color(0x55F87171), warnShape)
                    .clickable(onClick = onOpenSystemNotificationSettings)
                    .padding(13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = CineMaxVectorIcons.Warning,
                    contentDescription = null,
                    tint = Color(0xFFF87171),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = AppStrings.get(
                        context,
                        "إشعارات الهاتف مطفأة · لن يصلك شيء خارج التطبيق",
                        "Notifications système désactivées",
                        "System notifications are off · Tap to enable",
                    ),
                    color = Color(0xFFF87171),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CineMaxFontFamily,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Status & Check Now Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isChecking) {
                    AppStrings.get(context, "جارٍ التحقّق من الجديد…", "Vérification…", "Checking for updates…")
                } else {
                    AppStrings.get(context, "آخر تحقّق: $lastCheckedText", "Dernière vérif. : $lastCheckedText", "Last check: $lastCheckedText")
                },
                color = CineMaxColors.TextDim,
                fontSize = 12.sp,
                fontFamily = CineMaxFontFamily,
            )
            Text(
                text = if (isChecking) {
                    AppStrings.get(context, "جارٍ التحقّق…", "En cours…", "Checking…")
                } else {
                    AppStrings.get(context, "تحقّق الآن", "Vérifier", "Check now")
                },
                color = CineMaxColors.haloOrTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CineMaxFontFamily,
                modifier = Modifier.clickable(enabled = !isChecking, onClick = { runCheckNow() }),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (notifications.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .background(Color(0x14FFFFFF), CircleShape)
                        .border(1.dp, Color(0x1FFFFFFF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.Bell,
                        contentDescription = null,
                        tint = CineMaxColors.TextMuted,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = AppStrings.get(context, "لا إشعارات بعد", "Aucune notification", "No notifications yet"),
                    color = CineMaxColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = AppStrings.get(
                        context,
                        "ستجد هنا الحلقات الجديدة من مسلسلاتك ودعوات رومات المشاهدة وتنبيهات REYZO.",
                        "Retrouvez ici les nouveaux épisodes, invitations et annonces REYZO.",
                        "You will see new episodes, watch party invites, and REYZO updates here.",
                    ),
                    color = CineMaxColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    fontFamily = CineMaxFontFamily,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                notifications.forEach { n ->
                    val cardShape = RoundedCornerShape(18.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(CineMaxColors.surface, cardShape)
                            .border(1.dp, CineMaxColors.HairlineBorder, cardShape)
                            .clickable(enabled = !n.roomCode.isNullOrBlank()) {
                                val code = n.roomCode ?: return@clickable
                                context.startActivity(
                                    Intent(context, WatchRoomActivity::class.java).apply {
                                        putExtra(WatchRoomActivity.EXTRA_ROOM_CODE, code)
                                    },
                                )
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .cinemaxHaloChip(RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (n.roomCode != null) CineMaxVectorIcons.Friends else CineMaxVectorIcons.Bell,
                                contentDescription = null,
                                tint = CineMaxColors.accentLight,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = n.title,
                                color = CineMaxColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CineMaxFontFamily,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = n.body,
                                color = CineMaxColors.TextMuted,
                                fontSize = 12.sp,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                        Text(
                            text = n.timeLabel,
                            color = CineMaxColors.TextDim,
                            fontSize = 11.sp,
                            fontFamily = CineMaxFontFamily,
                        )
                    }
                }
            }
        }
    }
}
