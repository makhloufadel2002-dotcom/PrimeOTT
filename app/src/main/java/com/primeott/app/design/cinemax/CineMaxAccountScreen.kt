package com.primeott.app.design.cinemax

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeott.app.BuildConfig
import com.primeott.app.MainActivity
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.presentation.auth.AvatarStorageHelper
import com.primeott.app.presentation.auth.LoginActivity
import com.primeott.app.presentation.auth.ProfileSettingsBinder
import com.primeott.app.presentation.auth.RegisterActivity
import com.primeott.app.presentation.common.AppStrings
import com.primeott.app.presentation.friends.FriendsBottomSheet
import com.primeott.app.presentation.friends.FriendsManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Full-Screen Account & Settings Screen ("حسابي") matching CineMax screenshots 100%:
 * - Wrapped in ReyzoPullToRefreshBox (custom glowing ring + orbiting dot around Reyzo R)
 * - Guest Card (إنشاء حساب + تسجيل الدخول) OR Logged-in Profile Card (avatar/photo + @handle copy + edit)
 * - 3 Quick Shortcut Cards: السجل / قوائمي / التحميلات
 * - Watching / App / Advanced grouped settings merging all PrimeOTT features with IBM Plex Arabic
 * - Appearance, Downloads, and Notifications open strictly as Full-Screen Activities
 */
@Composable
fun CineMaxAccountScreen(
    hostActivity: Activity?,
    isStandalone: Boolean,
    photoPickLauncher: ActivityResultLauncher<Intent>? = null,
    externalRefreshKey: Int = 0,
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val combinedTick = refreshTick + externalRefreshKey

    val prefs = remember(combinedTick) {
        context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
    }
    val isGuest = prefs.getBoolean("is_guest", false) || !prefs.getBoolean("session_active", false)
    val currentUser = prefs.getString("current_user", "") ?: ""
    val currentEmail = prefs.getString("current_account_email", null)
        ?: prefs.getString("current_email", "") ?: ""
    val friendHandle = remember(combinedTick) { FriendsManager.getCurrentUserKey(context) }

    val accObj = remember(combinedTick) { findCurrentAccountJson(prefs) }
    val displayName = accObj?.optString("username")?.takeIf { it.isNotBlank() } ?: currentUser.ifBlank { "REYZO" }
    val prefQualityIdx = accObj?.optInt("prefQualityIdx", 0) ?: 0
    val hasPassword = accObj?.optBoolean("hasPassword", true) ?: true

    val favCount = remember(combinedTick) { SessionManager.getFavoriteIds(context).size }
    val historyCount = remember(combinedTick) { SessionManager.getWatchHistoryList(context).size }
    val dlCount = remember(combinedTick) { DownloadsPrefsManager.loadDownloads(context).size }
    val langCode = remember(combinedTick) { SessionManager.getLanguage(context) }
    val langLabel = when (langCode) {
        "fr" -> "Français"
        "en" -> "English"
        else -> "العربية"
    }
    val qualityLabel = when (prefQualityIdx) {
        1 -> "1080p Full HD"
        2 -> "720p HD"
        3 -> "480p"
        else -> AppStrings.get(context, "تلقائي", "Auto", "Auto")
    }

    val avatarBitmap = remember(combinedTick, friendHandle) {
        val file = AvatarStorageHelper.getLocalAvatarFile(context, friendHandle)
        if (file.exists() && file.length() > 100) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }

    fun openAuth(registerMode: Boolean) {
        CineMaxPopups.showAuthSheet(
            context = context,
            initialRegisterMode = registerMode,
            onOpenFullLogin = {
                context.startActivity(Intent(context, LoginActivity::class.java).apply {
                    putExtra("force_login", true)
                })
            },
            onOpenFullRegister = {
                context.startActivity(Intent(context, RegisterActivity::class.java))
            },
            onQuickSubmit = { isReg, username, email, pass ->
                if (username.length < 3) {
                    Toast.makeText(
                        context,
                        AppStrings.get(context, "أدخل اسم مستخدم صالح (3 أحرف على الأقل)", "Nom d'utilisateur invalide", "Enter a valid username (3+ chars)"),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@showAuthSheet false
                }
                if (pass.length < 6) {
                    Toast.makeText(
                        context,
                        AppStrings.get(context, "كلمة المرور يجب أن تكون 6 أحرف على الأقل", "6 caractères minimum", "Password must be at least 6 chars"),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@showAuthSheet false
                }
                val finalEmail = email.ifBlank { "${username.lowercase(Locale.US)}@reyzo.tv" }
                val arr = JSONArray(prefs.getString("registered_users", "[]"))
                if (isReg) {
                    val obj = JSONObject().apply {
                        put("email", finalEmail)
                        put("username", username)
                        put("fullName", username)
                        put("password", pass)
                        put("hasPassword", true)
                    }
                    arr.put(obj)
                    prefs.edit()
                        .putBoolean("session_active", true)
                        .putBoolean("is_guest", false)
                        .putString("current_user", username)
                        .putString("current_email", finalEmail)
                        .putString("current_account_email", finalEmail)
                        .putString("registered_users", arr.toString())
                        .apply()
                } else {
                    var matched: JSONObject? = null
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val un = o.optString("username")
                        val em = o.optString("email")
                        if (un.equals(username, true) || em.equals(username, true)) {
                            matched = o
                            break
                        }
                    }
                    val chosenName = matched?.optString("username")?.ifBlank { username } ?: username
                    val chosenEmail = matched?.optString("email")?.ifBlank { finalEmail } ?: finalEmail
                    prefs.edit()
                        .putBoolean("session_active", true)
                        .putBoolean("is_guest", false)
                        .putString("current_user", chosenName)
                        .putString("current_email", chosenEmail)
                        .putString("current_account_email", chosenEmail)
                        .apply()
                }
                refreshTick++
                Toast.makeText(
                    context,
                    AppStrings.get(context, "تم تسجيل الدخول بنجاح", "Connecté avec succès", "Signed in successfully"),
                    Toast.LENGTH_SHORT,
                ).show()
                true
            },
        )
    }

    fun openAccountManageSheet() {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "معلومات الحساب والأمان", "Compte et sécurité", "Account & Security"),
                subtitle = "@$friendHandle",
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = dismiss,
            ) {
                CineMaxSettingsGroupCard {
                    CineMaxSettingsNavRow(
                        title = AppStrings.get(context, "تعديل اسم المستخدم", "Modifier le pseudo", "Edit Username"),
                        subtitle = displayName,
                        icon = CineMaxVectorIcons.Edit,
                        badgeColor = Color(0xFF3B82F6),
                        onClick = {
                            dismiss()
                            CineMaxPopups.showEditUsernameSheet(
                                context = context,
                                currentEmail = currentEmail,
                                currentUsername = displayName,
                            ) { newName ->
                                if (newName.length < 3) {
                                    Toast.makeText(context, AppStrings.get(context, "الاسم يجب أن يكون 3 أحرف على الأقل", "Minimum 3 caractères", "At least 3 characters"), Toast.LENGTH_SHORT).show()
                                    false
                                } else {
                                    val oldKey = FriendsManager.getCurrentUserKey(context)
                                    updateAccountField(context) {
                                        it.put("username", newName)
                                        it.put("fullName", newName)
                                    }
                                    val newKey = FriendsManager.getCurrentUserKey(context)
                                    AvatarStorageHelper.migrateAvatar(context, oldKey, newKey, currentEmail)
                                    refreshTick++
                                    Toast.makeText(context, AppStrings.get(context, "تم تحديث اسم المستخدم", "Pseudo mis à jour", "Username updated"), Toast.LENGTH_SHORT).show()
                                    true
                                }
                            }
                        },
                    )
                    CineMaxSettingsDivider()
                    CineMaxSettingsNavRow(
                        title = AppStrings.get(context, "تغيير الصورة الشخصية", "Photo de profil", "Change Profile Photo"),
                        icon = CineMaxVectorIcons.Camera,
                        badgeColor = Color(0xFF8B5CF6),
                        onClick = {
                            dismiss()
                            val pick = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                            if (photoPickLauncher != null) {
                                photoPickLauncher.launch(pick)
                            } else {
                                @Suppress("DEPRECATION")
                                hostActivity?.startActivityForResult(pick, 7701)
                            }
                        },
                    )
                    CineMaxSettingsDivider()
                    CineMaxSettingsNavRow(
                        title = if (hasPassword) {
                            AppStrings.get(context, "تغيير كلمة المرور", "Changer le mot de passe", "Change Password")
                        } else {
                            AppStrings.get(context, "تعيين كلمة مرور للحساب", "Définir un mot de passe", "Set Account Password")
                        },
                        icon = CineMaxVectorIcons.Key,
                        badgeColor = Color(0xFF10B981),
                        onClick = {
                            dismiss()
                            CineMaxPopups.showPasswordSheet(
                                context = context,
                                isFirstTime = !hasPassword,
                                username = displayName,
                            ) { p1, p2 ->
                                if (p1.length < 6) {
                                    Toast.makeText(context, AppStrings.get(context, "كلمة المرور 6 أحرف على الأقل", "6 caractères minimum", "Min 6 characters"), Toast.LENGTH_SHORT).show()
                                    false
                                } else if (p1 != p2) {
                                    Toast.makeText(context, AppStrings.get(context, "كلمتا المرور غير متطابقتين", "Mots de passe différents", "Passwords do not match"), Toast.LENGTH_SHORT).show()
                                    false
                                } else {
                                    updateAccountField(context) {
                                        it.put("password", p1)
                                        it.put("hasPassword", true)
                                    }
                                    refreshTick++
                                    Toast.makeText(context, AppStrings.get(context, "تم حفظ كلمة المرور", "Mot de passe enregistré", "Password saved"), Toast.LENGTH_SHORT).show()
                                    true
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    ReyzoPullToRefreshBox(
        onRefresh = {
            OttRepository.initFavorites(context)
            runCatching { OttRepository.syncWithCloudflare() }
            refreshTick++
        },
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Title Row ("حسابي")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isStandalone) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .cinemaxHaloChip(CircleShape)
                                .clickable { hostActivity?.finish() },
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
                    }
                    Text(
                        text = AppStrings.get(context, "حسابي", "Mon compte", "Account"),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                }
            }

            // 1. Profile Header Card (Guest Mode vs Logged-in Profile)
            val cardShape = RoundedCornerShape(22.dp)
            if (isGuest) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(CineMaxColors.surface, cardShape)
                        .border(1.dp, CineMaxColors.HairlineBorder, cardShape)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color(0x18FFFFFF), CircleShape)
                            .border(1.dp, Color(0x22FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CineMaxVectorIcons.User,
                            contentDescription = null,
                            tint = CineMaxColors.TextMuted,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = AppStrings.get(context, "لم تسجّل الدخول", "Non connecté", "Not signed in"),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = AppStrings.get(
                            context,
                            "سجّل الدخول لتفعيل المفضلة والتقييم ومزامنة السجل مع حسابك",
                            "Connectez-vous pour synchroniser vos favoris et votre historique",
                            "Sign in to enable favorites, ratings, and sync your watch history",
                        ),
                        color = CineMaxColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        fontFamily = CineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Glossy white primary CTA ("إنشاء حساب")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(CineMaxColors.GlossyCtaGradient), CircleShape)
                                .clickable { openAuth(registerMode = true) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = AppStrings.get(context, "إنشاء حساب", "S'inscrire", "Sign Up"),
                                color = CineMaxColors.GlossyCtaText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                        // Dark bordered secondary CTA ("تسجيل الدخول")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(Color(0x16FFFFFF), CircleShape)
                                .border(1.dp, Color(0x28FFFFFF), CircleShape)
                                .clickable { openAuth(registerMode = false) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = AppStrings.get(context, "تسجيل الدخول", "Connexion", "Sign In"),
                                color = CineMaxColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(CineMaxColors.surface, cardShape)
                        .border(1.dp, CineMaxColors.HairlineBorder, cardShape)
                        .clickable { openAccountManageSheet() }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .cinemaxHaloChip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap,
                                contentDescription = displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                text = displayName.trim().take(1).uppercase(Locale.getDefault()).ifEmpty { "R" },
                                color = CineMaxColors.TextPrimary,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            color = CineMaxColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CineMaxFontFamily,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "@$friendHandle",
                                color = CineMaxColors.TextMuted,
                                fontSize = 12.sp,
                                fontFamily = CineMaxFontFamily,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x18FFFFFF), CircleShape)
                                    .clickable {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("ReyzoHandle", friendHandle))
                                        Toast.makeText(
                                            context,
                                            AppStrings.get(context, "تم نسخ المعرّف (@$friendHandle)", "ID copié (@$friendHandle)", "Copied @$friendHandle"),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = CineMaxVectorIcons.Copy,
                                    contentDescription = null,
                                    tint = CineMaxColors.TextSecondary,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(CineMaxColors.SuccessGreen, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get(context, "حساب REYZO · متزامن الآن", "Compte REYZO · Synchronisé", "REYZO Account · Synced"),
                                color = CineMaxColors.SuccessGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .cinemaxHaloChip(CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = AppStrings.get(context, "تعديل", "Modifier", "Edit"),
                            color = CineMaxColors.haloOrTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CineMaxFontFamily,
                        )
                    }
                }
            }

            // 2. Three Quick Shortcut Cards (السجل / قوائمي / التحميلات)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AccountShortcutCard(
                    icon = CineMaxVectorIcons.History,
                    title = AppStrings.get(context, "السجل", "Historique", "History"),
                    subtitle = if (historyCount > 0) {
                        AppStrings.get(context, "$historyCount أعمال", "$historyCount vus", "$historyCount watched")
                    } else {
                        AppStrings.get(context, "آخر ما شاهدته", "Récemment vu", "Recently watched")
                    },
                    onClick = {
                        (hostActivity as? MainActivity)?.navigateToTab("HOME")
                            ?: Toast.makeText(context, AppStrings.get(context, "السجل: $historyCount", "Historique : $historyCount", "History: $historyCount"), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                )
                AccountShortcutCard(
                    icon = CineMaxVectorIcons.Bookmark,
                    title = AppStrings.get(context, "قوائمي", "Ma liste", "My Lists"),
                    subtitle = if (favCount > 0) {
                        AppStrings.get(context, "$favCount مفضلة", "$favCount favoris", "$favCount saved")
                    } else {
                        AppStrings.get(context, "الأفلام والمسلسلات", "Films & Séries", "Movies & Shows")
                    },
                    onClick = {
                        (hostActivity as? MainActivity)?.navigateToTab("LIBRARY")
                    },
                    modifier = Modifier.weight(1f),
                )
                AccountShortcutCard(
                    icon = CineMaxVectorIcons.Download,
                    title = AppStrings.get(context, "التحميلات", "Téléch.", "Downloads"),
                    subtitle = if (dlCount > 0) {
                        AppStrings.get(context, "$dlCount ملفات", "$dlCount fichiers", "$dlCount items")
                    } else {
                        AppStrings.get(context, "لا شيء بعد", "Aucun", "Nothing yet")
                    },
                    onClick = {
                        context.startActivity(Intent(context, CineMaxDownloadsActivity::class.java))
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // 3. Section: المشاهدة (Watching)
            CineMaxSettingsGroupCard(title = AppStrings.get(context, "المشاهدة", "Lecture", "Watching")) {
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "إحصاءاتك", "Vos statistiques", "Your Stats"),
                    subtitle = AppStrings.get(
                        context,
                        "$historyCount مشاهدة · $favCount في المفضلة",
                        "$historyCount vus · $favCount favoris",
                        "$historyCount watched · $favCount favorites",
                    ),
                    icon = CineMaxVectorIcons.Stats,
                    badgeColor = Color(0xFF8B5CF6),
                    onClick = {
                        CineMaxPopups.showNoticeDialog(
                            context = context,
                            type = CineMaxNoticeType.Event,
                            title = AppStrings.get(context, "إحصاءات المشاهدة", "Statistiques", "Viewing Stats"),
                            body = AppStrings.get(
                                context,
                                "الأعمال في سجل المشاهدة: $historyCount\nالمفضلة المحفوظة: $favCount\nالتحميلات المحفوظة: $dlCount\nجودة البث المفضلة: $qualityLabel",
                                "Historique : $historyCount\nFavoris : $favCount\nTéléchargements : $dlCount\nQualité : $qualityLabel",
                                "Watch History: $historyCount\nSaved Favorites: $favCount\nSaved Downloads: $dlCount\nPreferred Quality: $qualityLabel",
                            ),
                            primaryActionText = AppStrings.get(context, "حسناً", "OK", "OK"),
                            isForceUpdate = true,
                            onPrimaryAction = {},
                        )
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "المشغّل", "Lecteur", "Player"),
                    subtitle = qualityLabel,
                    icon = CineMaxVectorIcons.PlayOutline,
                    badgeColor = Color(0xFFE50914),
                    onClick = {
                        CineMaxPopups.showPlayerSettingsSheet(
                            context = context,
                            initialQualityIdx = prefQualityIdx,
                        ) { nextIdx ->
                            updateAccountField(context) { it.put("prefQualityIdx", nextIdx) }
                            refreshTick++
                        }
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "الترجمة", "Sous-titres", "Subtitles"),
                    subtitle = AppStrings.get(context, "كلاسيكي · آي بي إم بلكس · متوسط", "IBM Plex Arabic · Moyen", "Classic · IBM Plex Arabic"),
                    icon = CineMaxVectorIcons.Subtitles,
                    badgeColor = Color(0xFFF59E0B),
                    onClick = { CineMaxPopups.showSubtitlesStyleSheet(context) },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "التحميلات", "Téléchargements", "Downloads"),
                    subtitle = AppStrings.get(context, "مساحة الهاتف، الجودة، والتحميل الذكي", "Stockage, qualité et téléchargement intelligent", "Storage, quality, and smart downloads"),
                    icon = CineMaxVectorIcons.Download,
                    badgeColor = Color(0xFF10B981),
                    onClick = { context.startActivity(Intent(context, CineMaxDownloadsActivity::class.java)) },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "الأصدقاء ورومات المشاهدة", "Amis et Watch Together", "Friends & Watch Rooms"),
                    subtitle = AppStrings.get(context, "شاهد مع أصدقائك ودعوات الغرف", "Regardez avec vos amis", "Watch together & room invites"),
                    icon = CineMaxVectorIcons.Friends,
                    badgeColor = Color(0xFFEC4899),
                    onClick = { FriendsBottomSheet.show(context) },
                )
            }

            // 4. Section: التطبيق (App)
            CineMaxSettingsGroupCard(title = AppStrings.get(context, "التطبيق", "Application", "App")) {
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "الإشعارات", "Notifications", "Notifications"),
                    subtitle = AppStrings.get(context, "الحلقات الجديدة ودعوات الغرف", "Nouveaux épisodes et invitations", "New episodes & watch invites"),
                    icon = CineMaxVectorIcons.Bell,
                    badgeColor = Color(0xFFE50914),
                    onClick = { context.startActivity(Intent(context, CineMaxNotificationsActivity::class.java)) },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "المظهر", "Apparence", "Appearance"),
                    subtitle = AppStrings.get(context, "الأسلوب، الوضع، لون الواجهة وشريط التنقل", "Style, OLED, thème et barre inférieure", "Style, OLED, accent color & bottom bar"),
                    icon = CineMaxVectorIcons.Palette,
                    badgeColor = Color(0xFFA855F7),
                    trailingBadge = CineMaxColors.currentAccent.localizedName(context),
                    onClick = { context.startActivity(Intent(context, CineMaxAppearanceActivity::class.java)) },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "القفل والخصوصية", "Verrouillage et confidentialité", "Lock & Privacy"),
                    subtitle = AppStrings.get(context, "قفل التطبيق وإخفاء شاشة المهام الأخيرة", "Verrouillage et protection", "App lock & hide recent preview"),
                    icon = CineMaxVectorIcons.Lock,
                    badgeColor = Color(0xFF14B8A6),
                    onClick = { CineMaxPopups.showLockAndPrivacySheet(context) },
                )
            }

            // 5. Section: متقدم (Advanced)
            CineMaxSettingsGroupCard(title = AppStrings.get(context, "متقدم", "Avancé", "Advanced")) {
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "اللغة وذاكرة التخزين", "Langue et cache", "Language & Cache"),
                    subtitle = AppStrings.get(context, "تبديل اللغة (AR / FR / EN) وتنظيف الكاش", "Changer la langue et vider le cache", "Switch language & clear cache"),
                    icon = CineMaxVectorIcons.Globe,
                    badgeColor = Color(0xFF3B82F6),
                    trailingBadge = langLabel,
                    onClick = {
                        CineMaxPopups.showLanguageAndCacheSheet(
                            context = context,
                            hostActivity = hostActivity,
                            onLanguageSelected = { code ->
                                updateAccountField(context) { it.put("appLang", code) }
                            },
                        )
                    },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "السيرفر والاتصال", "Serveur et vitesse", "Server & Speed"),
                    subtitle = AppStrings.get(context, "مصدر البث واختبار سرعة الاتصال", "Source de diffusion et test réseau", "Stream source & connection speed test"),
                    icon = CineMaxVectorIcons.Server,
                    badgeColor = Color(0xFF0EA5E9),
                    onClick = { CineMaxPopups.showServerAndSpeedSheet(context) },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsNavRow(
                    title = AppStrings.get(context, "حول REYZO", "À propos de REYZO", "About REYZO"),
                    subtitle = AppStrings.get(context, "الإصدار، التحديثات، والدعم الفني", "Version, mises à jour et support", "Version, updates & support"),
                    icon = CineMaxVectorIcons.Info,
                    badgeColor = Color(0xFF64748B),
                    trailingBadge = "v${BuildConfig.VERSION_NAME}",
                    onClick = { CineMaxPopups.showAboutAndSupportSheet(context) },
                )
            }

            // 6. Sign Out Button (for logged-in users)
            if (!isGuest) {
                val dangerShape = RoundedCornerShape(18.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dangerShape)
                        .background(CineMaxColors.DangerBg, dangerShape)
                        .border(1.dp, CineMaxColors.DangerBorder, dangerShape)
                        .clickable {
                            CineMaxPopups.showConfirmDialog(
                                context = context,
                                title = AppStrings.get(context, "تسجيل الخروج؟", "Déconnexion ?", "Sign out?"),
                                message = AppStrings.get(
                                    context,
                                    "يمكنك العودة لحسابك في أي وقت عبر شاشة الدخول.",
                                    "Vous pourrez vous reconnecter à tout moment.",
                                    "You can sign back into your account anytime.",
                                ),
                                confirmText = AppStrings.get(context, "تسجيل الخروج", "Déconnexion", "Sign Out"),
                                isDestructive = true,
                                onConfirm = {
                                    prefs.edit()
                                        .putBoolean("session_active", false)
                                        .putBoolean("is_guest", false)
                                        .remove("current_user")
                                        .remove("current_account_email")
                                        .apply()
                                    val i = Intent(context, LoginActivity::class.java).apply {
                                        putExtra("force_login", true)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                    }
                                    context.startActivity(i)
                                    hostActivity?.finish()
                                },
                            )
                        }
                        .padding(vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.Logout,
                        contentDescription = null,
                        tint = CineMaxColors.DangerText,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = AppStrings.get(context, "تسجيل الخروج", "Déconnexion", "Sign Out"),
                        color = CineMaxColors.DangerText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isStandalone) 24.dp else 96.dp))
        }
    }
}

@Composable
private fun AccountShortcutCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(CineMaxColors.surface, shape)
            .border(1.dp, CineMaxColors.HairlineBorder, shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = CineMaxColors.accentLight,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = CineMaxColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CineMaxFontFamily,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = CineMaxColors.TextMuted,
            fontSize = 11.sp,
            fontFamily = CineMaxFontFamily,
            maxLines = 1,
        )
    }
}

private fun findCurrentAccountJson(prefs: android.content.SharedPreferences): JSONObject? {
    val currentEmail = (prefs.getString("current_account_email", null)
        ?: prefs.getString("current_email", null) ?: "").trim().lowercase(Locale.US)
    val currentUser = prefs.getString("current_user", "") ?: ""
    val arr = JSONArray(prefs.getString("registered_users", "[]"))
    for (i in 0 until arr.length()) {
        val u = arr.optJSONObject(i) ?: continue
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

private fun updateAccountField(context: Context, updater: (JSONObject) -> Unit) {
    val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
    val currentEmail = (prefs.getString("current_account_email", null)
        ?: prefs.getString("current_email", null) ?: "").trim().lowercase(Locale.US)
    val currentUser = prefs.getString("current_user", "") ?: ""
    val arr = JSONArray(prefs.getString("registered_users", "[]"))
    var found = false
    for (i in 0 until arr.length()) {
        val u = arr.optJSONObject(i) ?: continue
        val em = u.optString("email", "").trim().lowercase(Locale.US)
        val un = u.optString("username", "")
        if ((currentEmail.isNotEmpty() && em == currentEmail) ||
            (currentEmail.isEmpty() && un.equals(currentUser, ignoreCase = true))
        ) {
            updater(u)
            found = true
            prefs.edit()
                .putString("current_user", u.optString("username", currentUser))
                .putString("registered_users", arr.toString())
                .apply()
            break
        }
    }
    if (!found && currentUser.isNotEmpty()) {
        val obj = JSONObject().apply {
            put("email", currentEmail.ifEmpty { "$currentUser@royaltv.local" })
            put("username", currentUser)
            put("fullName", currentUser)
        }
        updater(obj)
        arr.put(obj)
        prefs.edit()
            .putString("current_user", obj.optString("username", currentUser))
            .putString("registered_users", arr.toString())
            .apply()
    }
}
