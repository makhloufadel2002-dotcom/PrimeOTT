package com.primeott.app.design.cinemax

import android.content.Context
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.core.view.WindowCompat
import com.primeott.app.presentation.common.AppStrings
import com.primeott.app.presentation.common.LocaleHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class DownloadsSettingsState(
    val wifiOnly: Boolean = true,
    val warnMobileData: Boolean = true,
    val parallelCount: Int = 1,
    val defaultQuality: String = "اسأل كل مرة",
    val downloadArabicSubs: Boolean = true,
    val downloadEnglishSubs: Boolean = false,
    val saveToGallery: Boolean = false,
    val autoNextEpisode: Boolean = true,
    val deleteWatched: Boolean = false,
    val nightOnly: Boolean = false,
    val watchWhileDownloading: Boolean = true,
) {
    val smartEnabledCount: Int
        get() = listOf(autoNextEpisode, deleteWatched, nightOnly).count { it }
}

data class DownloadRecord(
    val id: String,
    val title: String,
    val quality: String,
    val sizeLabel: String,
    val progress: Float,
    val status: String,
)

object DownloadsPrefsManager {
    private const val PREF_NAME = "cmx_dl"

    fun loadSettings(context: Context): DownloadsSettingsState {
        val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return DownloadsSettingsState(
            wifiOnly = p.getBoolean("wifi_only", true),
            warnMobileData = p.getBoolean("warn_mobile", true),
            parallelCount = p.getInt("par", 1).coerceIn(1, 3),
            defaultQuality = p.getString("dq", "اسأل كل مرة") ?: "اسأل كل مرة",
            downloadArabicSubs = p.getBoolean("subs_ar", true),
            downloadEnglishSubs = p.getBoolean("subs_en", false),
            saveToGallery = p.getBoolean("dest_gallery", false),
            autoNextEpisode = p.getBoolean("next", true),
            deleteWatched = p.getBoolean("delw", false),
            nightOnly = p.getBoolean("night", false),
            watchWhileDownloading = p.getBoolean("stream", true),
        )
    }

    fun saveSettings(context: Context, state: DownloadsSettingsState) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("wifi_only", state.wifiOnly)
            .putBoolean("warn_mobile", state.warnMobileData)
            .putInt("par", state.parallelCount)
            .putString("dq", state.defaultQuality)
            .putBoolean("subs_ar", state.downloadArabicSubs)
            .putBoolean("subs_en", state.downloadEnglishSubs)
            .putBoolean("dest_gallery", state.saveToGallery)
            .putBoolean("next", state.autoNextEpisode)
            .putBoolean("delw", state.deleteWatched)
            .putBoolean("night", state.nightOnly)
            .putBoolean("stream", state.watchWhileDownloading)
            .apply()
    }

    fun loadDownloads(context: Context): List<DownloadRecord> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString("items_json", "[]") ?: "[]"
        val out = mutableListOf<DownloadRecord>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    DownloadRecord(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        quality = o.optString("quality", "1080p"),
                        sizeLabel = o.optString("sizeLabel", "—"),
                        progress = o.optDouble("progress", 1.0).toFloat(),
                        status = o.optString("status", "مكتمل"),
                    ),
                )
            }
        }
        return out
    }

    fun addOrUpdateDownload(context: Context, record: DownloadRecord) {
        val list = loadDownloads(context).filterNot { it.id == record.id }.toMutableList()
        list.add(0, record)
        saveDownloads(context, list)
    }

    fun removeDownload(context: Context, id: String) {
        val list = loadDownloads(context).filterNot { it.id == id }
        saveDownloads(context, list)
    }

    fun clearAllDownloads(context: Context) {
        saveDownloads(context, emptyList())
    }

    private fun saveDownloads(context: Context, items: List<DownloadRecord>) {
        val arr = JSONArray()
        items.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("title", d.title)
                    put("quality", d.quality)
                    put("sizeLabel", d.sizeLabel)
                    put("progress", d.progress.toDouble())
                    put("status", d.status)
                },
            )
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("items_json", arr.toString())
            .apply()
    }

    fun computeStorageStats(context: Context): Triple<Long, Long, Long> {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.blockCountLong * stat.blockSizeLong
            val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
            val appDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "downloads")
            val appBytes = dirSizeBytes(appDir)
            Triple(appBytes, (totalBytes - freeBytes).coerceAtLeast(0L), totalBytes.coerceAtLeast(1L))
        }.getOrElse {
            Triple(0L, 0L, 1L)
        }
    }

    private fun dirSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun formatGb(bytes: Long, isArabic: Boolean): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb < 0.05) {
            if (isArabic) "0 غيغا" else "0 GB"
        } else {
            val formatted = String.format(Locale.US, "%.1f", gb)
            if (isArabic) "$formatted غيغا" else "$formatted GB"
        }
    }
}

/**
 * Full-Screen Downloads Activity ("التحميلات") — strictly Full Screen, never a Popup.
 * Includes PhoneStorageCard, SmartDownloadsCard, downloads list/empty state,
 * and opens the DownloadsSettingsBottomSheet (sticky white "تم" footer + iOS green switches).
 */
class CineMaxDownloadsActivity : AppCompatActivity() {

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
                DownloadsFullScreen(
                    onBack = { finish() },
                    onOpenSettingsSheet = { state, onUpdated ->
                        showDownloadsSettingsSheet(this, state, onUpdated)
                    },
                )
            }
        }
    }
}

fun showDownloadsSettingsSheet(
    context: Context,
    initialState: DownloadsSettingsState,
    onSaved: (DownloadsSettingsState) -> Unit,
) {
    CineMaxComposeHost.showBottomSheet(context) { dismiss ->
        var state by remember { mutableStateOf(initialState) }
        DownloadsSettingsSheetContent(
            state = state,
            onStateChange = { next ->
                state = next
                DownloadsPrefsManager.saveSettings(context, next)
                onSaved(next)
            },
            onDone = {
                DownloadsPrefsManager.saveSettings(context, state)
                onSaved(state)
                dismiss()
            },
        )
    }
}

@Composable
private fun DownloadsFullScreen(
    onBack: () -> Unit,
    onOpenSettingsSheet: (DownloadsSettingsState, (DownloadsSettingsState) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val isArabic = LocaleHelper.isRtl(context)
    var dlSettings by remember { mutableStateOf(DownloadsPrefsManager.loadSettings(context)) }
    var downloads by remember { mutableStateOf(DownloadsPrefsManager.loadDownloads(context)) }
    val (appBytes, usedBytes, totalBytes) = remember(downloads.size) {
        DownloadsPrefsManager.computeStorageStats(context)
    }
    val freeBytes = (totalBytes - usedBytes).coerceAtLeast(0L)
    val usedFraction = (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    val appFraction = (appBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    val smartSummary = buildList {
        if (dlSettings.autoNextEpisode) add(AppStrings.get(context, "الحلقة التالية", "Épisode suivant", "Next episode"))
        if (dlSettings.deleteWatched) add(AppStrings.get(context, "حذف ما شاهدته", "Supprimer vus", "Delete watched"))
        if (dlSettings.nightOnly) add(AppStrings.get(context, "التحميل ليلاً", "La nuit", "Night only"))
    }.joinToString(" · ").ifEmpty {
        AppStrings.get(context, "اضغط لتفعيل التحميل التلقائي", "Activer le téléchargement intelligent", "Tap to configure smart downloads")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header Row (Back + Title + Wi-Fi Badge + Settings Button)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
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
                    text = AppStrings.get(context, "التحميلات", "Téléchargements", "Downloads"),
                    color = CineMaxColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CineMaxFontFamily,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x16FFFFFF), CircleShape)
                        .border(1.dp, Color(0x1FFFFFFF), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.Wifi,
                        contentDescription = null,
                        tint = if (dlSettings.wifiOnly) CineMaxColors.SuccessGreen else CineMaxColors.TextMuted,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (dlSettings.wifiOnly) "Wi-Fi" else "4G/5G",
                        color = if (dlSettings.wifiOnly) CineMaxColors.SuccessGreen else CineMaxColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CineMaxFontFamily,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .cinemaxHaloChip(CircleShape)
                        .clickable { onOpenSettingsSheet(dlSettings) { dlSettings = it } },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.Settings,
                        contentDescription = null,
                        tint = CineMaxColors.TextPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Phone Storage Card ("مساحة الهاتف")
            val cardShape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(CineMaxColors.surface, cardShape)
                    .border(1.dp, CineMaxColors.HairlineBorder, cardShape)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = AppStrings.get(context, "مساحة الهاتف", "Stockage du téléphone", "Phone Storage"),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                    Text(
                        text = if (isArabic) {
                            "متاحة ${DownloadsPrefsManager.formatGb(freeBytes, true)} من ${DownloadsPrefsManager.formatGb(totalBytes, true)}"
                        } else {
                            "${DownloadsPrefsManager.formatGb(freeBytes, false)} free of ${DownloadsPrefsManager.formatGb(totalBytes, false)}"
                        },
                        color = CineMaxColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = CineMaxFontFamily,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                // Segmented storage progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Color(0x1EFFFFFF)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(usedFraction)
                            .height(8.dp)
                            .background(Color(0x55FFFFFF), CircleShape),
                    )
                    if (appFraction > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(appFraction.coerceAtLeast(0.03f))
                                .height(8.dp)
                                .background(CineMaxColors.accentPrimary, CircleShape),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StorageLegendDot(
                        color = CineMaxColors.accentPrimary,
                        label = "REYZO ${DownloadsPrefsManager.formatGb(appBytes, isArabic)}",
                    )
                    StorageLegendDot(
                        color = Color(0x66FFFFFF),
                        label = AppStrings.get(
                            context,
                            "بقية الهاتف ${DownloadsPrefsManager.formatGb((usedBytes - appBytes).coerceAtLeast(0L), true)}",
                            "Autre ${DownloadsPrefsManager.formatGb((usedBytes - appBytes).coerceAtLeast(0L), false)}",
                            "Other ${DownloadsPrefsManager.formatGb((usedBytes - appBytes).coerceAtLeast(0L), false)}",
                        ),
                    )
                }
            }

            // 2. Smart Downloads Card ("التحميل الذكي")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(CineMaxColors.surface, cardShape)
                    .border(1.dp, CineMaxColors.HairlineBorder, cardShape)
                    .clickable { onOpenSettingsSheet(dlSettings) { dlSettings = it } }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .cinemaxHaloChip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.Sparkles,
                        contentDescription = null,
                        tint = CineMaxColors.accentLight,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = AppStrings.get(context, "التحميل الذكي", "Téléchargement intelligent", "Smart Downloads"),
                            color = CineMaxColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CineMaxFontFamily,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(
                                    if (dlSettings.smartEnabledCount > 0) CineMaxColors.SuccessGreen.copy(alpha = 0.16f) else Color(0x14FFFFFF),
                                    CircleShape,
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = if (dlSettings.smartEnabledCount > 0) {
                                    AppStrings.get(context, "مفعّل (${dlSettings.smartEnabledCount})", "Actif (${dlSettings.smartEnabledCount})", "On (${dlSettings.smartEnabledCount})")
                                } else {
                                    AppStrings.get(context, "متوقف", "Désactivé", "Off")
                                },
                                color = if (dlSettings.smartEnabledCount > 0) CineMaxColors.SuccessGreen else CineMaxColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CineMaxFontFamily,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = smartSummary,
                        color = CineMaxColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = CineMaxFontFamily,
                    )
                }
                Icon(
                    imageVector = CineMaxVectorIcons.Back,
                    contentDescription = null,
                    tint = CineMaxColors.TextDim,
                    modifier = Modifier.size(16.dp),
                )
            }

            // 3. Downloads List or Empty State
            if (downloads.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 56.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(Color(0x14FFFFFF), CircleShape)
                            .border(1.dp, Color(0x1FFFFFFF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CineMaxVectorIcons.Download,
                            contentDescription = null,
                            tint = CineMaxColors.TextMuted,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = AppStrings.get(context, "لا توجد تحميلات مكتملة", "Aucun téléchargement", "No downloads yet"),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = AppStrings.get(
                            context,
                            "اضغط زر التحميل في صفحة أي فيلم أو مسلسل لتشاهده لاحقاً بلا إنترنت",
                            "Appuyez sur Télécharger sur n'importe quel film ou série pour le regarder hors ligne",
                            "Tap Download on any movie or series to watch it offline later",
                        ),
                        color = CineMaxColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        fontFamily = CineMaxFontFamily,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = AppStrings.get(context, "التحميلات المحفوظة (${downloads.size})", "Téléchargements (${downloads.size})", "Saved Downloads (${downloads.size})"),
                        color = CineMaxColors.TextDim,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CineMaxFontFamily,
                    )
                    Text(
                        text = AppStrings.get(context, "حذف الكل", "Tout supprimer", "Clear all"),
                        color = CineMaxColors.DangerText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CineMaxFontFamily,
                        modifier = Modifier.clickable {
                            CineMaxPopups.showConfirmDialog(
                                context = context,
                                title = AppStrings.get(context, "حذف كل التحميلات؟", "Supprimer tout ?", "Delete all downloads?"),
                                message = AppStrings.get(context, "سيتم حذف جميع العناصر من قائمة التحميلات.", "Tous les téléchargements seront supprimés.", "All items will be removed from downloads."),
                                confirmText = AppStrings.get(context, "حذف الكل", "Supprimer", "Delete all"),
                                isDestructive = true,
                                onConfirm = {
                                    DownloadsPrefsManager.clearAllDownloads(context)
                                    downloads = emptyList()
                                },
                            )
                        },
                    )
                }

                downloads.forEach { item ->
                    val itemShape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(CineMaxColors.surface, itemShape)
                            .border(1.dp, CineMaxColors.HairlineBorder, itemShape)
                            .padding(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                    imageVector = CineMaxVectorIcons.Download,
                                    contentDescription = null,
                                    tint = CineMaxColors.accentLight,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = CineMaxColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CineMaxFontFamily,
                                )
                                Text(
                                    text = "${item.status} · ${item.quality} · ${item.sizeLabel}",
                                    color = CineMaxColors.TextMuted,
                                    fontSize = 12.sp,
                                    fontFamily = CineMaxFontFamily,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x14FFFFFF), CircleShape)
                                    .clickable {
                                        DownloadsPrefsManager.removeDownload(context, item.id)
                                        downloads = DownloadsPrefsManager.loadDownloads(context)
                                        Toast.makeText(
                                            context,
                                            AppStrings.get(context, "تم الحذف من التحميلات", "Supprimé", "Removed from downloads"),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CineMaxVectorIcons.Trash,
                                    contentDescription = null,
                                    tint = CineMaxColors.DangerText,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (item.progress in 0f..0.99f) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { item.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape),
                                color = CineMaxColors.accentPrimary,
                                trackColor = Color(0x24FFFFFF),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StorageLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = CineMaxColors.TextMuted,
            fontSize = 11.sp,
            fontFamily = CineMaxFontFamily,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadsSettingsSheetContent(
    state: DownloadsSettingsState,
    onStateChange: (DownloadsSettingsState) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val parallelLabels = listOf(
        1 to AppStrings.get(context, "واحد", "Un", "One"),
        2 to AppStrings.get(context, "اثنان", "Deux", "Two"),
        3 to AppStrings.get(context, "ثلاثة", "Trois", "Three"),
    )
    val qualityOptions = listOf(
        AppStrings.get(context, "اسأل كل مرة", "Demander", "Ask every time"),
        "4K",
        "1080p",
        "720p",
        "480p",
    )

    CineMaxBottomSheetFrame(
        title = AppStrings.get(context, "إعدادات التحميلات", "Paramètres de téléchargement", "Downloads Settings"),
        doneText = AppStrings.get(context, "تم", "Terminé", "Done"),
        onDone = onDone,
    ) {
        // Section 1: الشبكة
        CineMaxSettingsGroupCard(title = AppStrings.get(context, "الشبكة", "Réseau", "Network")) {
            CineMaxToggleRow(
                title = AppStrings.get(context, "التحميل عبر Wi-Fi فقط", "Wi-Fi uniquement", "Wi-Fi Only Downloads"),
                subtitle = AppStrings.get(context, "لتوفير باقة الإنترنت على الهاتف", "Économise vos données mobiles", "Saves your mobile data plan"),
                checked = state.wifiOnly,
                onCheckedChange = { onStateChange(state.copy(wifiOnly = it)) },
            )
            CineMaxSettingsDivider()
            CineMaxToggleRow(
                title = AppStrings.get(context, "تنبيه قبل استخدام بيانات الجوال", "Avertir avant données mobiles", "Warn before mobile data"),
                subtitle = AppStrings.get(context, "حين يكون «Wi-Fi فقط» متوقفاً", "Quand Wi-Fi uniquement est désactivé", "When Wi-Fi only is disabled"),
                checked = state.warnMobileData,
                onCheckedChange = { onStateChange(state.copy(warnMobileData = it)) },
            )
            CineMaxSettingsDivider()
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = AppStrings.get(context, "عدد التحميلات في نفس الوقت", "Téléchargements simultanés", "Simultaneous Downloads"),
                    color = CineMaxColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    parallelLabels.forEach { (count, label) ->
                        CineMaxPillChip(
                            label = label,
                            selected = state.parallelCount == count,
                            onClick = { onStateChange(state.copy(parallelCount = count)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Section 2: الجودة والترجمة
        CineMaxSettingsGroupCard(title = AppStrings.get(context, "الجودة والترجمة", "Qualité et sous-titres", "Quality & Subtitles")) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = AppStrings.get(context, "جودة التحميل", "Qualité de téléchargement", "Download Quality"),
                    color = CineMaxColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CineMaxFontFamily,
                )
                Text(
                    text = AppStrings.get(context, "الجودة الأعلى تأخذ مساحة أكبر", "Une qualité supérieure utilise plus d'espace", "Higher quality uses more storage"),
                    color = CineMaxColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = CineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    qualityOptions.forEach { q ->
                        CineMaxPillChip(
                            label = q,
                            selected = state.defaultQuality == q,
                            onClick = { onStateChange(state.copy(defaultQuality = q)) },
                        )
                    }
                }
            }
            CineMaxSettingsDivider()
            CineMaxToggleRow(
                title = AppStrings.get(context, "تحميل الترجمة العربية", "Télécharger les sous-titres AR", "Download Arabic Subtitles"),
                checked = state.downloadArabicSubs,
                onCheckedChange = { onStateChange(state.copy(downloadArabicSubs = it)) },
            )
            CineMaxSettingsDivider()
            CineMaxToggleRow(
                title = AppStrings.get(context, "تحميل الترجمة الإنجليزية", "Télécharger les sous-titres EN", "Download English Subtitles"),
                checked = state.downloadEnglishSubs,
                onCheckedChange = { onStateChange(state.copy(downloadEnglishSubs = it)) },
            )
        }

        // Section 3: التخزين والتحميل الذكي
        CineMaxSettingsGroupCard(title = AppStrings.get(context, "التحميل الذكي والتخزين", "Téléchargement intelligent", "Smart Downloads & Storage")) {
            CineMaxToggleRow(
                title = AppStrings.get(context, "تحميل الحلقة التالية", "Télécharger l'épisode suivant", "Auto-download next episode"),
                subtitle = AppStrings.get(context, "حين تنهي حلقة محمّلة تبدأ التالية بالتحميل تلقائياً", "Télécharge automatiquement l'épisode suivant", "Automatically downloads the next episode when finished"),
                checked = state.autoNextEpisode,
                onCheckedChange = { onStateChange(state.copy(autoNextEpisode = it)) },
            )
            CineMaxSettingsDivider()
            CineMaxToggleRow(
                title = AppStrings.get(context, "حذف ما شاهدته", "Supprimer les épisodes vus", "Delete watched episodes"),
                subtitle = AppStrings.get(context, "تُحذف الحلقة المحمّلة بعد أن تنهيها لتوفير المساحة", "Libère de l'espace après visionnage", "Deletes finished downloads to free space"),
                checked = state.deleteWatched,
                onCheckedChange = { onStateChange(state.copy(deleteWatched = it)) },
            )
            CineMaxSettingsDivider()
            CineMaxToggleRow(
                title = AppStrings.get(context, "التحميل ليلاً فقط", "Télécharger la nuit", "Night-only downloads"),
                checked = state.nightOnly,
                onCheckedChange = { onStateChange(state.copy(nightOnly = it)) },
            )
            CineMaxSettingsDivider()
            CineMaxToggleRow(
                title = AppStrings.get(context, "المشاهدة أثناء التحميل", "Regarder pendant le téléchargement", "Watch while downloading"),
                checked = state.watchWhileDownloading,
                onCheckedChange = { onStateChange(state.copy(watchWhileDownloading = it)) },
            )
            CineMaxSettingsDivider()
            CineMaxToggleRow(
                title = AppStrings.get(context, "حفظ نسخة في الاستوديو", "Enregistrer dans la galerie", "Save copy to gallery"),
                subtitle = AppStrings.get(context, "تبقى في التطبيق أيضاً", "Reste également dans l'application", "Also stays inside the app"),
                checked = state.saveToGallery,
                onCheckedChange = { onStateChange(state.copy(saveToGallery = it)) },
            )
        }
    }
}
