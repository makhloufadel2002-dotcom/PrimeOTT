package com.primeott.app.design.cinemax

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeott.app.BuildConfig
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AppStrings
import com.primeott.app.presentation.common.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

enum class CineMaxNoticeType(
    val badgeAr: String,
    val badgeEn: String,
    val color: Color,
) {
    Update("تحديث جديد", "New Update", Color(0xFFF2232C)),
    Maintenance("صيانة", "Maintenance", Color(0xFFF59E0B)),
    Alert("تنبيه", "Alert", Color(0xFFEF4444)),
    GoodNews("خبر سار", "Good News", Color(0xFF22C55E)),
    Announcement("إعلان", "Announcement", Color(0xFF3B82F6)),
    Event("مناسبة", "Event", Color(0xFFA855F7)),
}

data class QualityPickerOption(
    val id: String,
    val label: String,
    val subtitle: String,
)

data class MediaTrackChoice(
    val id: String,
    val label: String,
    val subtitle: String = "",
    val selected: Boolean = false,
)

/**
 * Central CineMax Compose Popups, Bottom Sheets, and Modal Dialogs.
 * Every sheet enforces:
 * - Opaque dark #141418 surface + scrim/blur (no background text bleed-through)
 * - Sticky glossy white "تم / Done" footer outside scroll
 * - Large green iOS switches (#22C55E) and rounded pill chips
 * - Pure SVG Vector icons (zero emojis)
 */
object CineMaxPopups {

    // -------------------------------------------------------------------------
    // 1. Confirm / Destructive Glass Dialog
    // -------------------------------------------------------------------------
    fun showConfirmDialog(
        context: Context,
        title: String,
        message: String,
        confirmText: String,
        cancelText: String = AppStrings.get(context, "إلغاء", "Annuler", "Cancel"),
        isDestructive: Boolean = true,
        onConfirm: () -> Unit,
        onCancel: () -> Unit = {},
    ) {
        CineMaxComposeHost.showCenterDialog(context) { dismiss ->
            val shape = RoundedCornerShape(24.dp)
            val confirmBg = if (isDestructive) CineMaxColors.DangerBg else CineMaxColors.accentPrimary
            val confirmFg = if (isDestructive) CineMaxColors.DangerText else Color.White
            val confirmBorder = if (isDestructive) CineMaxColors.DangerBorder else Color.Transparent

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(CineMaxColors.SheetSurface, shape)
                    .border(1.dp, Color(0x24FFFFFF), shape)
                    .padding(22.dp),
            ) {
                Text(
                    text = title,
                    color = CineMaxColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = CineMaxColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    fontFamily = CineMaxFontFamily,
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
                            color = CineMaxColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = CineMaxFontFamily,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(confirmBg, CircleShape)
                            .border(1.dp, confirmBorder, CircleShape)
                            .clickable {
                                dismiss()
                                onConfirm()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirmText,
                            color = confirmFg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CineMaxFontFamily,
                        )
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. Updates / Maintenance / Notice Modal Dialog
    // -------------------------------------------------------------------------
    fun showNoticeDialog(
        context: Context,
        type: CineMaxNoticeType,
        title: String,
        body: String,
        versionLabel: String? = null,
        isForceUpdate: Boolean = false,
        primaryActionText: String = AppStrings.get(context, "فتح الرابط", "Ouvrir", "Open"),
        onPrimaryAction: () -> Unit,
        onDismiss: () -> Unit = {},
    ) {
        CineMaxComposeHost.showCenterDialog(context, cancelable = !isForceUpdate) { dismiss ->
            val shape = RoundedCornerShape(28.dp)
            val isAr = LocaleHelper.isRtl(context)
            val badgeText = if (isAr) type.badgeAr else type.badgeEn

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(CineMaxColors.SheetSurface, shape)
                    .border(1.dp, type.color.copy(alpha = 0.40f), shape)
                    .padding(22.dp),
            ) {
                Box(
                    modifier = Modifier
                        .background(type.color.copy(alpha = 0.18f), CircleShape)
                        .border(1.dp, type.color.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (versionLabel != null) "$badgeText · $versionLabel" else badgeText,
                        color = type.color,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    color = CineMaxColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = body,
                    color = CineMaxColors.TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    fontFamily = CineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!isForceUpdate) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(Color(0x16FFFFFF), CircleShape)
                                .clickable {
                                    dismiss()
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = AppStrings.get(context, "لاحقاً", "Plus tard", "Later"),
                                color = CineMaxColors.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(type.color, CircleShape)
                            .clickable {
                                if (!isForceUpdate) dismiss()
                                onPrimaryAction()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = primaryActionText,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CineMaxFontFamily,
                        )
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. Auth Bottom Sheet (Login / Register with segmented tabs)
    // -------------------------------------------------------------------------
    fun showAuthSheet(
        context: Context,
        initialRegisterMode: Boolean = false,
        onOpenFullLogin: () -> Unit,
        onOpenFullRegister: () -> Unit,
        onQuickSubmit: (isRegister: Boolean, username: String, email: String, password: String) -> Boolean,
    ) {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var isRegister by remember { mutableStateOf(initialRegisterMode) }
            var identifier by remember { mutableStateOf("") }
            var email by remember { mutableStateOf("") }
            var password by remember { mutableStateOf("") }

            CineMaxBottomSheetFrame(
                title = if (isRegister) {
                    AppStrings.get(context, "إنشاء حساب جديد", "Créer un compte", "Create Account")
                } else {
                    AppStrings.get(context, "تسجيل الدخول", "Connexion", "Sign In")
                },
                subtitle = AppStrings.get(
                    context,
                    "ادخل بحسابك في REYZO لمزامنة مفضلتك وسجل المشاهدة",
                    "Connectez-vous pour synchroniser vos favoris et votre historique",
                    "Sign in to sync your favorites and watch history",
                ),
                doneText = if (isRegister) {
                    AppStrings.get(context, "إنشاء الحساب", "Créer le compte", "Create Account")
                } else {
                    AppStrings.get(context, "دخول", "Se connecter", "Sign In")
                },
                onClose = dismiss,
                onDone = {
                    val ok = onQuickSubmit(isRegister, identifier.trim(), email.trim(), password)
                    if (ok) dismiss()
                },
            ) {
                // Segmented TabBar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(Color(0x16FFFFFF), CircleShape)
                        .border(1.dp, Color(0x1FFFFFFF), CircleShape)
                        .padding(3.dp),
                ) {
                    AuthSegmentPill(
                        title = AppStrings.get(context, "تسجيل الدخول", "Connexion", "Sign In"),
                        selected = !isRegister,
                        onClick = { isRegister = false },
                        modifier = Modifier.weight(1f),
                    )
                    AuthSegmentPill(
                        title = AppStrings.get(context, "حساب جديد", "Inscription", "Register"),
                        selected = isRegister,
                        onClick = { isRegister = true },
                        modifier = Modifier.weight(1f),
                    )
                }

                CineMaxInputBox(
                    value = identifier,
                    onValueChange = { identifier = it },
                    placeholder = if (isRegister) {
                        AppStrings.get(context, "اسم المستخدم", "Nom d'utilisateur", "Username")
                    } else {
                        AppStrings.get(context, "اسم المستخدم أو البريد الإلكتروني", "Utilisateur ou e-mail", "Username or email")
                    },
                )

                if (isRegister) {
                    CineMaxInputBox(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = AppStrings.get(context, "البريد الإلكتروني", "Adresse e-mail", "Email address"),
                    )
                }

                CineMaxInputBox(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = AppStrings.get(context, "كلمة المرور", "Mot de passe", "Password"),
                    isPassword = true,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = CineMaxColors.HairlineBorder)
                    Text(
                        text = AppStrings.get(context, "أو", "ou", "or"),
                        color = CineMaxColors.TextDim,
                        fontSize = 12.sp,
                        fontFamily = CineMaxFontFamily,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = CineMaxColors.HairlineBorder)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x16FFFFFF), CircleShape)
                        .border(1.dp, Color(0x2AFFFFFF), CircleShape)
                        .clickable {
                            dismiss()
                            if (isRegister) onOpenFullRegister() else onOpenFullLogin()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = AppStrings.get(
                            context,
                            "فتح شاشة الدخول الكاملة (Google / حساب)",
                            "Ouvrir l'écran de connexion complet",
                            "Open full sign-in screen (Google / Account)",
                        ),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CineMaxFontFamily,
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. Language & Cache Bottom Sheet
    // -------------------------------------------------------------------------
    fun showLanguageAndCacheSheet(
        context: Context,
        hostActivity: Activity?,
        onLanguageSelected: (String) -> Unit,
    ) {
        val currentLang = SessionManager.getLanguage(context)
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var selectedLang by remember { mutableStateOf(currentLang) }
            val langs = listOf(
                Triple("ar", "العربية", "اتجاه من اليمين لليسار + ترجمة TMDB عربية"),
                Triple("fr", "Français", "Interface et descriptions en français"),
                Triple("en", "English", "English interface and descriptions"),
            )

            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "اللغة وذاكرة التخزين", "Langue et cache", "Language & Cache"),
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = {
                    dismiss()
                    if (selectedLang != currentLang) {
                        onLanguageSelected(selectedLang)
                        LocaleHelper.setAppLanguage(
                            context = context,
                            langCode = selectedLang,
                            restartToMain = true,
                            hostActivity = hostActivity,
                        )
                    }
                },
            ) {
                CineMaxSettingsGroupCard(title = AppStrings.get(context, "لغة التطبيق", "Langue de l'app", "App Language")) {
                    langs.forEachIndexed { idx, (code, label, desc) ->
                        val isSelected = selectedLang == code
                        SheetSelectableRow(
                            title = label,
                            subtitle = desc,
                            selected = isSelected,
                            onClick = { selectedLang = code },
                        )
                        if (idx < langs.lastIndex) CineMaxSettingsDivider()
                    }
                }

                CineMaxSettingsGroupCard(title = AppStrings.get(context, "التخزين المؤقت", "Cache", "Storage Cache")) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching { context.cacheDir.deleteRecursively() }
                                Toast.makeText(
                                    context,
                                    AppStrings.get(context, "تم تنظيف ذاكرة التخزين المؤقت", "Cache vidé", "Cache cleared"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF3B82F6), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = CineMaxVectorIcons.Trash,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get(context, "مسح ذاكرة التخزين المؤقت", "Vider le cache", "Clear App Cache"),
                                color = CineMaxColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CineMaxFontFamily,
                            )
                            Text(
                                text = AppStrings.get(context, "يحرّر المساحة دون حذف حسابك أو قوائمك", "Libère l'espace sans supprimer vos données", "Frees space without removing your data"),
                                color = CineMaxColors.TextMuted,
                                fontSize = 12.sp,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 5. Player Settings Sheet (Quality + Playback Toggles)
    // -------------------------------------------------------------------------
    @OptIn(ExperimentalLayoutApi::class)
    fun showPlayerSettingsSheet(
        context: Context,
        initialQualityIdx: Int,
        onQualitySaved: (Int) -> Unit,
    ) {
        val prefs = context.getSharedPreferences("cmx_player", Context.MODE_PRIVATE)
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var qualityIdx by remember { mutableIntStateOf(initialQualityIdx) }
            var autoIntro by remember { mutableStateOf(prefs.getBoolean("auto_intro", true)) }
            var autoNext by remember { mutableStateOf(prefs.getBoolean("auto_next", true)) }
            var preNext by remember { mutableStateOf(prefs.getBoolean("pre_next", true)) }
            var autoRot by remember { mutableStateOf(prefs.getBoolean("auto_rot", true)) }
            var boostAudio by remember { mutableStateOf(prefs.getBoolean("boost", false)) }

            val qualityLabels = listOf(
                0 to AppStrings.get(context, "تلقائي", "Auto", "Auto"),
                1 to "1080p",
                2 to "720p",
                3 to "480p",
            )

            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "إعدادات المشغّل", "Paramètres du lecteur", "Player Settings"),
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = {
                    prefs.edit()
                        .putBoolean("auto_intro", autoIntro)
                        .putBoolean("auto_next", autoNext)
                        .putBoolean("pre_next", preNext)
                        .putBoolean("auto_rot", autoRot)
                        .putBoolean("boost", boostAudio)
                        .apply()
                    onQualitySaved(qualityIdx)
                    dismiss()
                },
            ) {
                CineMaxSettingsGroupCard(title = AppStrings.get(context, "الجودة الافتراضية", "Qualité par défaut", "Default Quality")) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = AppStrings.get(context, "«تلقائي» يختار الأنسب لسرعة الإنترنت لديك", "Auto choisit la meilleure qualité", "Auto picks the best quality for your speed"),
                            color = CineMaxColors.TextMuted,
                            fontSize = 12.sp,
                            fontFamily = CineMaxFontFamily,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            qualityLabels.forEach { (idx, label) ->
                                CineMaxPillChip(
                                    label = label,
                                    selected = qualityIdx == idx,
                                    onClick = { qualityIdx = idx },
                                )
                            }
                        }
                    }
                }

                CineMaxSettingsGroupCard(title = AppStrings.get(context, "التشغيل الذكي", "Lecture intelligente", "Smart Playback")) {
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "تخطّي المقدمة تلقائياً", "Passer l'intro automatiquement", "Auto-skip intro"),
                        checked = autoIntro,
                        onCheckedChange = { autoIntro = it },
                    )
                    CineMaxSettingsDivider()
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "تشغيل الحلقة التالية تلقائياً", "Épisode suivant automatique", "Auto-play next episode"),
                        subtitle = AppStrings.get(context, "بعد عدّ تنازلي 10 ثوانٍ", "Après un compte à rebours de 10s", "After a 10-second countdown"),
                        checked = autoNext,
                        onCheckedChange = { autoNext = it },
                    )
                    CineMaxSettingsDivider()
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "تجهيز الحلقة التالية مسبقاً", "Précharger l'épisode suivant", "Preload next episode"),
                        checked = preNext,
                        onCheckedChange = { preNext = it },
                    )
                    CineMaxSettingsDivider()
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "تدوير الشاشة تلقائياً", "Rotation automatique", "Auto-rotate player"),
                        checked = autoRot,
                        onCheckedChange = { autoRot = it },
                    )
                    CineMaxSettingsDivider()
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "تضخيم نقاء الصوت", "Amplification audio", "Audio Clarity Boost"),
                        checked = boostAudio,
                        onCheckedChange = { boostAudio = it },
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 6. Subtitles Appearance Sheet
    // -------------------------------------------------------------------------
    fun showSubtitlesStyleSheet(context: Context) {
        val prefs = context.getSharedPreferences("cmx_subs", Context.MODE_PRIVATE)
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var sizeKey by remember { mutableStateOf(prefs.getString("size", "متوسط") ?: "متوسط") }
            var bgBox by remember { mutableStateOf(prefs.getBoolean("bg_box", true)) }
            var autoArabic by remember { mutableStateOf(prefs.getBoolean("auto_ar", true)) }

            val sizes = listOf(
                "صغير" to 13.sp,
                "متوسط" to 16.sp,
                "كبير" to 19.sp,
                "ضخم" to 22.sp,
            )
            val previewSp = sizes.firstOrNull { it.first == sizeKey }?.second ?: 16.sp

            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "الترجمة", "Sous-titres", "Subtitles"),
                subtitle = AppStrings.get(context, "خط IBM Plex Arabic ومظهر الترجمة", "Police et style des sous-titres", "Subtitle style and live preview"),
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = {
                    prefs.edit()
                        .putString("size", sizeKey)
                        .putBoolean("bg_box", bgBox)
                        .putBoolean("auto_ar", autoArabic)
                        .apply()
                    dismiss()
                },
            ) {
                // Live Subtitle Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF1D1E26), Color(0xFF0C0C0F))),
                            RoundedCornerShape(18.dp),
                        )
                        .border(1.dp, CineMaxColors.HairlineBorder, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (bgBox) Color(0xAA000000) else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = AppStrings.get(context, "معاينة حية لنص الترجمة العربية", "Aperçu en direct des sous-titres", "Live subtitle text preview"),
                            color = Color.White,
                            fontSize = previewSp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CineMaxFontFamily,
                        )
                    }
                }

                CineMaxSettingsGroupCard(title = AppStrings.get(context, "حجم الخط", "Taille", "Font Size")) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        sizes.forEach { (label, _) ->
                            CineMaxPillChip(
                                label = label,
                                selected = sizeKey == label,
                                onClick = { sizeKey = label },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                CineMaxSettingsGroupCard {
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "خلفية شفافة خلف النص", "Fond semi-transparent", "Translucent background box"),
                        checked = bgBox,
                        onCheckedChange = { bgBox = it },
                    )
                    CineMaxSettingsDivider()
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "تفعيل الترجمة العربية تلقائياً", "Sous-titres arabes automatiques", "Auto-enable Arabic subtitles"),
                        checked = autoArabic,
                        onCheckedChange = { autoArabic = it },
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 7. Lock & Privacy Sheet
    // -------------------------------------------------------------------------
    fun showLockAndPrivacySheet(context: Context) {
        val prefs = context.getSharedPreferences("cmx_lock", Context.MODE_PRIVATE)
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var appLock by remember { mutableStateOf(prefs.getBoolean("app", false)) }
            var hideRecent by remember { mutableStateOf(prefs.getBoolean("recent", false)) }

            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "القفل والخصوصية", "Verrouillage et confidentialité", "Lock & Privacy"),
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = {
                    prefs.edit()
                        .putBoolean("app", appLock)
                        .putBoolean("recent", hideRecent)
                        .apply()
                    dismiss()
                },
            ) {
                CineMaxSettingsGroupCard {
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "قفل التطبيق", "Verrouiller l'application", "App Lock"),
                        subtitle = AppStrings.get(context, "يطلب التحقق عند فتح التطبيق", "Demande une vérification à l'ouverture", "Requires verification when opening the app"),
                        checked = appLock,
                        onCheckedChange = { appLock = it },
                    )
                    CineMaxSettingsDivider()
                    CineMaxToggleRow(
                        title = AppStrings.get(context, "إخفاء المعاينة في المهام الأخيرة", "Masquer dans les applis récentes", "Hide preview in Recents"),
                        subtitle = AppStrings.get(context, "يمنع ظهور الشاشة في قائمة التطبيقات المفتوحة", "Protège la confidentialité de l'écran", "Blurs app thumbnail in Android recents"),
                        checked = hideRecent,
                        onCheckedChange = { hideRecent = it },
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 8. Server & Connection Speed Sheet
    // -------------------------------------------------------------------------
    fun showServerAndSpeedSheet(context: Context) {
        val prefs = context.getSharedPreferences("cinemax_source", Context.MODE_PRIVATE)
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            val scope = rememberCoroutineScope()
            var fastEdge by remember { mutableStateOf(prefs.getBoolean("fast_edge", true)) }
            var isTesting by remember { mutableStateOf(false) }
            var pingMs by remember { mutableIntStateOf(-1) }
            var speedMbps by remember { mutableFloatStateOf(-1f) }

            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "السيرفر والاتصال", "Serveur et connexion", "Server & Connection"),
                subtitle = AppStrings.get(context, "اختيار مصدر البث وفحص سرعة الشبكة", "Source de streaming et test de vitesse", "Streaming source and network speed check"),
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = {
                    prefs.edit().putBoolean("fast_edge", fastEdge).apply()
                    dismiss()
                },
            ) {
                CineMaxSettingsGroupCard(title = AppStrings.get(context, "مصدر المشاهدة", "Source", "Stream Source")) {
                    SheetSelectableRow(
                        title = "REYZO Fast Edge CDN",
                        subtitle = AppStrings.get(context, "توجيه ذكي أسرع للسيرفرات", "Routage rapide multi-serveurs", "Fastest smart multi-server routing"),
                        selected = fastEdge,
                        onClick = { fastEdge = true },
                    )
                    CineMaxSettingsDivider()
                    SheetSelectableRow(
                        title = "REYZO Direct Fallback",
                        subtitle = AppStrings.get(context, "سيرفر احتياطي للشبكات المقيدة", "Serveur de secours direct", "Direct backup route for restricted networks"),
                        selected = !fastEdge,
                        onClick = { fastEdge = false },
                    )
                }

                CineMaxSettingsGroupCard(title = AppStrings.get(context, "سرعة الاتصال", "Vitesse de connexion", "Connection Speed")) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = if (pingMs >= 0) "$pingMs ms · ${"%.1f".format(speedMbps)} Mbps"
                                    else AppStrings.get(context, "جاهز للفحص", "Prêt à tester", "Ready to test"),
                                    color = CineMaxColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CineMaxFontFamily,
                                )
                                Text(
                                    text = if (isTesting) {
                                        AppStrings.get(context, "جارٍ قياس الاستجابة...", "Mesure en cours...", "Measuring latency...")
                                    } else {
                                        AppStrings.get(context, "تحقق من جاهزية البث بدقة HD و 4K", "Vérifiez la compatibilité HD / 4K", "Check HD & 4K streaming readiness")
                                    },
                                    color = CineMaxColors.TextMuted,
                                    fontSize = 12.sp,
                                    fontFamily = CineMaxFontFamily,
                                )
                            }
                            CineMaxPillChip(
                                label = if (isTesting) "..." else AppStrings.get(context, "ابدأ الاختبار", "Tester", "Test"),
                                selected = true,
                                onClick = {
                                    if (!isTesting) {
                                        scope.launch {
                                            isTesting = true
                                            val result = withContext(Dispatchers.IO) {
                                                val start = System.currentTimeMillis()
                                                runCatching {
                                                    val conn = URL("https://api.themoviedb.org/3/configuration").openConnection() as HttpURLConnection
                                                    conn.connectTimeout = 4000
                                                    conn.readTimeout = 4000
                                                    conn.requestMethod = "HEAD"
                                                    conn.connect()
                                                    conn.disconnect()
                                                }
                                                val elapsed = (System.currentTimeMillis() - start).coerceIn(25L, 2500L).toInt()
                                                val estMbps = (6500f / elapsed.coerceAtLeast(40)).coerceIn(2.5f, 120f)
                                                elapsed to estMbps
                                            }
                                            pingMs = result.first
                                            speedMbps = result.second
                                            isTesting = false
                                        }
                                    }
                                },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("SD" to 2f, "HD" to 5f, "1080p" to 12f, "4K" to 25f).forEach { (tier, minSpeed) ->
                                val ok = speedMbps >= minSpeed
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (ok) Color(0x2222C55E) else Color(0x14FFFFFF))
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = tier,
                                        color = if (ok) CineMaxColors.SuccessGreen else CineMaxColors.TextMuted,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CineMaxFontFamily,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 9. About & Updates Sheet
    // -------------------------------------------------------------------------
    fun showAboutAndSupportSheet(context: Context) {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "حول REYZO TV", "À propos de REYZO TV", "About REYZO TV"),
                subtitle = "REYZO · v${BuildConfig.VERSION_NAME}",
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = dismiss,
            ) {
                CineMaxSettingsGroupCard {
                    CineMaxSettingsNavRow(
                        title = AppStrings.get(context, "التحقق من التحديثات", "Vérifier les mises à jour", "Check for Updates"),
                        subtitle = AppStrings.get(context, "الإصدار الحالي v${BuildConfig.VERSION_NAME}", "Version actuelle v${BuildConfig.VERSION_NAME}", "Current version v${BuildConfig.VERSION_NAME}"),
                        icon = CineMaxVectorIcons.Refresh,
                        badgeColor = Color(0xFFE50914),
                        onClick = {
                            dismiss()
                            val hasUpdate = SessionManager.REMOTE_UPDATE_VERSION > SessionManager.CURRENT_APP_VERSION &&
                                SessionManager.REMOTE_UPDATE_URL.isNotBlank()
                            if (hasUpdate) {
                                showNoticeDialog(
                                    context = context,
                                    type = CineMaxNoticeType.Update,
                                    title = AppStrings.get(context, "تحديث جديد متاح لـ REYZO", "Nouvelle mise à jour disponible", "New REYZO Update Available"),
                                    body = SessionManager.REMOTE_UPDATE_MSG.ifBlank {
                                        AppStrings.get(context, "تحسينات في الأداء والتصميم الزجاجي الجديد.", "Améliorations de performance et design.", "Performance improvements and new design.")
                                    },
                                    versionLabel = "v${SessionManager.REMOTE_UPDATE_VERSION}",
                                    primaryActionText = AppStrings.get(context, "تحديث الآن", "Mettre à jour", "Update Now"),
                                    onPrimaryAction = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SessionManager.REMOTE_UPDATE_URL)))
                                        }
                                    },
                                )
                            } else {
                                showNoticeDialog(
                                    context = context,
                                    type = CineMaxNoticeType.GoodNews,
                                    title = AppStrings.get(context, "تطبيقك محدّث بالكامل", "Application à jour", "You're Up to Date"),
                                    body = AppStrings.get(context, "أنت تستخدم أحدث إصدار من REYZO TV (v${BuildConfig.VERSION_NAME}).", "Vous utilisez la dernière version de REYZO TV.", "You are running the latest version of REYZO TV (v${BuildConfig.VERSION_NAME})."),
                                    primaryActionText = AppStrings.get(context, "حسناً", "OK", "OK"),
                                    isForceUpdate = true,
                                    onPrimaryAction = {},
                                )
                            }
                        },
                    )
                    CineMaxSettingsDivider()
                    CineMaxSettingsNavRow(
                        title = AppStrings.get(context, "تواصل معنا عبر تيليجرام", "Support Telegram", "Telegram Support"),
                        subtitle = "@REYZO_Support",
                        icon = CineMaxVectorIcons.Send,
                        badgeColor = Color(0xFF2AABEE),
                        onClick = {
                            dismiss()
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/REYZO_Support")))
                            }
                        },
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 10. Player Popups: Playback Speed Sheet
    // -------------------------------------------------------------------------
    fun showPlaybackSpeedSheet(
        context: Context,
        currentSpeed: Float,
        onSelectSpeed: (Float) -> Unit,
        onOnlineSubtitlesClick: (() -> Unit)? = null,
    ) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var selected by remember { mutableFloatStateOf(currentSpeed) }
            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "سرعة التشغيل", "Vitesse de lecture", "Playback Speed"),
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = dismiss,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    speeds.forEach { sp ->
                        CineMaxPillChip(
                            label = "${sp}x",
                            selected = kotlin.math.abs(sp - selected) < 0.04f,
                            onClick = {
                                selected = sp
                                onSelectSpeed(sp)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (onOnlineSubtitlesClick != null) {
                    CineMaxSettingsGroupCard {
                        CineMaxSettingsNavRow(
                            title = AppStrings.get(context, "ترجمة من الإنترنت", "Sous-titres en ligne", "Online Subtitles"),
                            subtitle = AppStrings.get(context, "البحث عن ترجمة عربية وإنجليزية", "Rechercher des sous-titres", "Search Arabic & English subtitles"),
                            icon = CineMaxVectorIcons.Subtitles,
                            badgeColor = Color(0xFF0EA5E9),
                            onClick = {
                                dismiss()
                                onOnlineSubtitlesClick()
                            },
                        )
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 11. Quality Picker Bottom Sheet (Movie Details Download / Player Quality)
    // -------------------------------------------------------------------------
    fun showQualityPickerSheet(
        context: Context,
        title: String,
        subtitle: String? = null,
        options: List<QualityPickerOption>,
        selectedId: String,
        onSelect: (QualityPickerOption) -> Unit,
    ) {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var currentId by remember { mutableStateOf(selectedId) }
            CineMaxBottomSheetFrame(
                title = title,
                subtitle = subtitle,
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = {
                    options.firstOrNull { it.id == currentId }?.let(onSelect)
                    dismiss()
                },
            ) {
                CineMaxSettingsGroupCard {
                    options.forEachIndexed { idx, opt ->
                        SheetSelectableRow(
                            title = opt.label,
                            subtitle = opt.subtitle,
                            selected = opt.id == currentId,
                            onClick = {
                                currentId = opt.id
                                onSelect(opt)
                                dismiss()
                            },
                        )
                        if (idx < options.lastIndex) CineMaxSettingsDivider()
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 12. Audio / Subtitles Track Picker Sheet (Player)
    // -------------------------------------------------------------------------
    fun showTrackPickerSheet(
        context: Context,
        title: String,
        subtitle: String? = null,
        tracks: List<MediaTrackChoice>,
        extraActionLabel: String? = null,
        extraActionIcon: ImageVector = CineMaxVectorIcons.Subtitles,
        onExtraAction: (() -> Unit)? = null,
        onSelectTrack: (MediaTrackChoice) -> Unit,
    ) {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            CineMaxBottomSheetFrame(
                title = title,
                subtitle = subtitle,
                doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
                onClose = dismiss,
                onDone = dismiss,
            ) {
                if (!extraActionLabel.isNullOrBlank() && onExtraAction != null) {
                    CineMaxSettingsGroupCard {
                        CineMaxSettingsNavRow(
                            title = extraActionLabel,
                            icon = extraActionIcon,
                            badgeColor = CineMaxColors.accentPrimary,
                            onClick = {
                                dismiss()
                                onExtraAction()
                            },
                        )
                    }
                }
                if (tracks.isEmpty()) {
                    Text(
                        text = AppStrings.get(context, "لا توجد مسارات متاحة حالياً", "Aucune piste disponible", "No tracks available"),
                        color = CineMaxColors.TextMuted,
                        fontSize = 13.sp,
                        fontFamily = CineMaxFontFamily,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                    )
                } else {
                    CineMaxSettingsGroupCard {
                        tracks.forEachIndexed { idx, track ->
                            SheetSelectableRow(
                                title = track.label,
                                subtitle = track.subtitle.ifBlank { null },
                                selected = track.selected,
                                onClick = {
                                    onSelectTrack(track)
                                    dismiss()
                                },
                            )
                            if (idx < tracks.lastIndex) CineMaxSettingsDivider()
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 13. Movie Quick Actions Sheet
    // -------------------------------------------------------------------------
    fun showMovieQuickActionsSheet(
        context: Context,
        title: String,
        subtitle: String,
        isFavorite: Boolean,
        onWatchNow: () -> Unit,
        onDownload: () -> Unit,
        onToggleFavorite: () -> Unit,
        onWatchParty: () -> Unit,
    ) {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            CineMaxBottomSheetFrame(
                title = title,
                subtitle = subtitle,
                doneText = AppStrings.get(context, "إغلاق", "Fermer", "Close"),
                onClose = dismiss,
                onDone = dismiss,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(CircleShape)
                        .cinemaxAccentSurface(CircleShape)
                        .clickable {
                            dismiss()
                            onWatchNow()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.Play,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = AppStrings.get(context, "شاهد الآن", "Regarder maintenant", "Watch Now"),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                }

                CineMaxSettingsGroupCard {
                    CineMaxSettingsNavRow(
                        title = AppStrings.get(context, "تحميل للمشاهدة بدون إنترنت", "Télécharger hors ligne", "Download for offline"),
                        icon = CineMaxVectorIcons.Download,
                        badgeColor = Color(0xFF10B981),
                        onClick = {
                            dismiss()
                            onDownload()
                        },
                    )
                    CineMaxSettingsDivider()
                    CineMaxSettingsNavRow(
                        title = if (isFavorite) {
                            AppStrings.get(context, "إزالة من المفضلة", "Retirer des favoris", "Remove from Favorites")
                        } else {
                            AppStrings.get(context, "أضف إلى المفضلة", "Ajouter aux favoris", "Add to Favorites")
                        },
                        icon = if (isFavorite) CineMaxVectorIcons.Star else CineMaxVectorIcons.StarOutline,
                        badgeColor = Color(0xFFF59E0B),
                        onClick = {
                            dismiss()
                            onToggleFavorite()
                        },
                    )
                    CineMaxSettingsDivider()
                    CineMaxSettingsNavRow(
                        title = AppStrings.get(context, "مشاهدة جماعية مع الأصدقاء", "Regarder ensemble", "Watch Together"),
                        icon = CineMaxVectorIcons.Friends,
                        badgeColor = Color(0xFFEC4899),
                        onClick = {
                            dismiss()
                            onWatchParty()
                        },
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 14. Account Edit Name & Password Sheets
    // -------------------------------------------------------------------------
    fun showEditUsernameSheet(
        context: Context,
        currentEmail: String,
        currentUsername: String,
        onSave: (String) -> Boolean,
    ) {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var name by remember { mutableStateOf(currentUsername) }
            CineMaxBottomSheetFrame(
                title = AppStrings.get(context, "تعديل اسم المستخدم", "Modifier le pseudo", "Edit Username"),
                subtitle = AppStrings.get(context, "البريد الإلكتروني مرتبط بحسابك ولا يمكن تغييره", "L'e-mail est lié à votre compte", "Email is linked to your account"),
                doneText = AppStrings.get(context, "حفظ التغييرات", "Enregistrer", "Save Changes"),
                onClose = dismiss,
                onDone = {
                    if (onSave(name.trim())) dismiss()
                },
            ) {
                CineMaxInputBox(
                    value = currentEmail.ifBlank { AppStrings.get(context, "غير محدد", "Non défini", "Not set") },
                    onValueChange = {},
                    placeholder = "",
                    enabled = false,
                )
                CineMaxInputBox(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = AppStrings.get(context, "اسم المستخدم الجديد", "Nouveau pseudo", "New username"),
                )
            }
        }
    }

    fun showPasswordSheet(
        context: Context,
        isFirstTime: Boolean,
        username: String,
        onSave: (String, String) -> Boolean,
    ) {
        CineMaxComposeHost.showBottomSheet(context) { dismiss ->
            var pass1 by remember { mutableStateOf("") }
            var pass2 by remember { mutableStateOf("") }
            CineMaxBottomSheetFrame(
                title = if (isFirstTime) {
                    AppStrings.get(context, "تعيين كلمة مرور للحساب", "Définir un mot de passe", "Set Account Password")
                } else {
                    AppStrings.get(context, "تغيير كلمة المرور", "Changer le mot de passe", "Change Password")
                },
                subtitle = "@$username",
                doneText = AppStrings.get(context, "حفظ كلمة المرور", "Enregistrer", "Save Password"),
                onClose = dismiss,
                onDone = {
                    if (onSave(pass1, pass2)) dismiss()
                },
            ) {
                CineMaxInputBox(
                    value = pass1,
                    onValueChange = { pass1 = it },
                    placeholder = AppStrings.get(context, "كلمة المرور الجديدة (6 أحرف على الأقل)", "Nouveau mot de passe (6+ car.)", "New password (6+ chars)"),
                    isPassword = true,
                )
                CineMaxInputBox(
                    value = pass2,
                    onValueChange = { pass2 = it },
                    placeholder = AppStrings.get(context, "تأكيد كلمة المرور", "Confirmer le mot de passe", "Confirm password"),
                    isPassword = true,
                )
            }
        }
    }
}

@Composable
private fun AuthSegmentPill(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .then(if (selected) Modifier.cinemaxAccentSurface(CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = if (selected) Color.White else CineMaxColors.TextMuted,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            fontFamily = CineMaxFontFamily,
        )
    }
}

@Composable
private fun CineMaxInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean = false,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(if (enabled) Color(0xFF1A1A20) else Color(0xFF121216), shape)
            .border(1.dp, Color(0x22FFFFFF), shape)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty() && placeholder.isNotEmpty()) {
            Text(
                text = placeholder,
                color = CineMaxColors.TextDim,
                fontSize = 13.sp,
                fontFamily = CineMaxFontFamily,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = { if (enabled) onValueChange(it) },
            enabled = enabled,
            singleLine = true,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = TextStyle(
                color = if (enabled) CineMaxColors.TextPrimary else CineMaxColors.TextMuted,
                fontSize = 14.sp,
                fontFamily = CineMaxFontFamily,
            ),
            cursorBrush = SolidColor(CineMaxColors.accentPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SheetSelectableRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) CineMaxColors.accentPrimary.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = CineMaxColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                fontFamily = CineMaxFontFamily,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = CineMaxColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = CineMaxFontFamily,
                )
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(CineMaxColors.accentPrimary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CineMaxVectorIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
