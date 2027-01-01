package com.primeott.app.design.cinemax

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeott.app.data.remote.DownloadedVodRecord
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.player.ActiveDownloadState
import com.primeott.app.presentation.player.DownloadStatus
import com.primeott.app.presentation.player.MovieDownloadManager
import java.util.Locale

private fun trDl(lang: String, ar: String, fr: String, en: String): String = when (lang) {
    "fr" -> fr
    "en" -> en
    else -> ar
}

private fun formatGb(bytes: Long, lang: String): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    val unit = trDl(lang, "غيغا", "Go", "GB")
    return if (gb >= 1.0) String.format(Locale.US, "%.1f %s", gb, unit)
    else {
        val mb = bytes / (1024.0 * 1024.0)
        val mbUnit = trDl(lang, "ميغا", "Mo", "MB")
        if (bytes <= 0L) "0" else String.format(Locale.US, "%.0f %s", mb, mbUnit)
    }
}

/**
 * Full-Screen Downloads Page matching Screenshot_20270101_192658_CineMax.jpg 1:1
 * + Downloads Settings Bottom Sheet matching Screenshot_20270101_192711_CineMax.jpg 1:1.
 */
@Composable
fun DownloadsComposeScreen(
    onBackClick: () -> Unit,
    onPlayOffline: (DownloadedVodRecord) -> Unit,
    refreshTick: Int = 0,
) {
    val context = LocalContext.current
    var localTick by remember { mutableIntStateOf(0) }
    val tick = refreshTick + localTick
    val lang = remember(tick) { SessionManager.getLanguage(context) }
    val dlPrefs = remember { context.getSharedPreferences("cmx_dl", Context.MODE_PRIVATE) }

    val activeMap by MovieDownloadManager.activeDownloads.collectAsState()
    val activeList = remember(activeMap) {
        activeMap.values.filter {
            it.status == DownloadStatus.PREPARING ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.PAUSED ||
                it.status == DownloadStatus.MERGING ||
                it.status == DownloadStatus.FAILED
        }
    }
    val completedRecords = remember(tick, activeMap) {
        SessionManager.getDownloadedMovies(context).sortedByDescending { it.downloadedAt }
    }
    val storageStats = remember(tick, activeMap) {
        MovieDownloadManager.getStorageStats(context)
    }

    var filterTab by remember { mutableIntStateOf(0) } // 0=All, 1=Movies, 2=Series
    val wifiOnly = remember(tick) { dlPrefs.getBoolean("wifi_only", true) }
    val autoNext = remember(tick) { dlPrefs.getBoolean("next", true) }
    val deleteWatched = remember(tick) { dlPrefs.getBoolean("delw", false) }
    val nightOnly = remember(tick) { dlPrefs.getBoolean("night", false) }

    val smartSummary = remember(autoNext, deleteWatched, nightOnly, lang) {
        val active = buildList {
            if (autoNext) add(trDl(lang, "الحلقة التالية", "Épisode suivant", "Next Episode"))
            if (deleteWatched) add(trDl(lang, "حذف ما شاهدته", "Supprimer vus", "Delete Watched"))
            if (nightOnly) add(trDl(lang, "التحميل ليلاً", "La nuit", "Night Only"))
        }
        if (active.isEmpty()) trDl(lang, "متوقف", "Désactivé", "Off")
        else "${trDl(lang, "مفعّل:", "Actif :", "Active:")} ${active.joinToString(" · ")}"
    }

    val openSettingsSheet = {
        showDownloadsSettingsComposeSheet(
            context = context,
            lang = lang,
            completedCount = completedRecords.size,
            onClearAll = {
                completedRecords.forEach { MovieDownloadManager.deleteDownloadedRecord(context, it) }
                localTick++
            },
            onChanged = { localTick++ },
        )
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val backIcon = rememberSvgIcon(if (isRtl) CineMaxIconPaths.CHEVRON_RIGHT else CineMaxIconPaths.CHEVRON_LEFT, false, 2.2f)
    val gearIcon = rememberSvgIcon(CineMaxIconPaths.SETTINGS_GEAR, false, 1.9f)
    val wifiIcon = rememberSvgIcon(CineMaxIconPaths.WIFI, false, 2.0f)
    val sparkleIcon = rememberSvgIcon(CineMaxIconPaths.SPARKLE, false, 2.0f)
    val chevronIcon = rememberSvgIcon(if (isRtl) CineMaxIconPaths.CHEVRON_LEFT else CineMaxIconPaths.CHEVRON_RIGHT, false, 2.0f)
    val dlEmptyIcon = rememberSvgIcon(CineMaxIconPaths.DOWNLOAD, false, 1.9f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding(),
    ) {
        // 1. Top Header Row (Back + "التحميلات" + Wi-Fi Pill + Circular Gear) — exact 192658 match
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .cinemaxHaloChip(CircleShape)
                        .clickable(onClick = onBackClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(backIcon, contentDescription = null, tint = CineMaxComposeColors.TextPrimary, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = trDl(lang, "التحميلات", "Téléchargements", "Downloads"),
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Wi-Fi Status Pill
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF18181D), CircleShape)
                        .border(1.dp, Color(0x1EFFFFFF), CircleShape)
                        .clickable { openSettingsSheet() }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = wifiIcon,
                        contentDescription = null,
                        tint = if (wifiOnly) CineMaxComposeColors.SuccessGreen else CineMaxComposeColors.TextMuted,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (wifiOnly) "Wi-Fi" else trDl(lang, "الكل", "Tout", "All"),
                        color = if (wifiOnly) CineMaxComposeColors.SuccessGreen else CineMaxComposeColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }

                // Settings Gear Circle
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .cinemaxHaloChip(CircleShape)
                        .clickable { openSettingsSheet() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(gearIcon, contentDescription = null, tint = CineMaxComposeColors.TextPrimary, modifier = Modifier.size(19.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 2. Phone Storage Card ("مساحة الهاتف") — exact 192658 match
            val cardShape = RoundedCornerShape(20.dp)
            val totalBytes = storageStats.totalBytes.coerceAtLeast(1L)
            val freeBytes = storageStats.freeBytes.coerceAtLeast(0L)
            val reyzoBytes = storageStats.reyzoDownloadsBytes.coerceAtLeast(0L)
            val otherBytes = (totalBytes - freeBytes - reyzoBytes).coerceAtLeast(0L)
            val reyzoFrac = (reyzoBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            val otherFrac = (otherBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f - reyzoFrac)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(CineMaxComposeColors.surface, cardShape)
                    .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape)
                    .clickable { openSettingsSheet() }
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = trDl(lang, "مساحة الهاتف", "Stockage du téléphone", "Phone Storage"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Text(
                        text = trDl(
                            lang,
                            "متاحة ${formatGb(freeBytes, lang)} من ${formatGb(totalBytes, lang)}",
                            "${formatGb(freeBytes, lang)} libres sur ${formatGb(totalBytes, lang)}",
                            "${formatGb(freeBytes, lang)} free of ${formatGb(totalBytes, lang)}",
                        ),
                        color = CineMaxComposeColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                // Dual-segment storage bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(Color(0x1EFFFFFF)),
                ) {
                    if (reyzoFrac > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(reyzoFrac.coerceAtLeast(0.02f))
                                .height(7.dp)
                                .background(CineMaxComposeColors.accentPrimary),
                        )
                    }
                    if (otherFrac > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(otherFrac)
                                .height(7.dp)
                                .background(Color(0xFF71717A)),
                        )
                    }
                    val freeFrac = (1f - reyzoFrac - otherFrac).coerceAtLeast(0.01f)
                    Spacer(modifier = Modifier.weight(freeFrac))
                }
                Spacer(modifier = Modifier.height(10.dp))
                // Legend Dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StorageLegendItem(
                        color = CineMaxComposeColors.accentPrimary,
                        label = "Reyzo ${formatGb(reyzoBytes, lang)}",
                    )
                    StorageLegendItem(
                        color = Color(0xFF71717A),
                        label = "${trDl(lang, "بقية الهاتف", "Autres", "Other")} ${formatGb(otherBytes, lang)}",
                    )
                    StorageLegendItem(
                        color = Color(0xFF3F3F46),
                        label = trDl(lang, "متاحة", "Libre", "Free"),
                    )
                }
            }

            // 3. Smart Downloads Card ("التحميل الذكي") — exact 192658 match
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(CineMaxComposeColors.surface, cardShape)
                    .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape)
                    .clickable { openSettingsSheet() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF232334), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0x28A07BFF), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(sparkleIcon, contentDescription = null, tint = Color(0xFFC4ADFF), modifier = Modifier.size(19.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trDl(lang, "التحميل الذكي", "Téléchargement intelligent", "Smart Downloads"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = smartSummary,
                        color = CineMaxComposeColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = ReyzoCineMaxFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(chevronIcon, contentDescription = null, tint = CineMaxComposeColors.TextDim, modifier = Modifier.size(16.dp))
            }

            // 4. Active Downloads Section (if any)
            if (activeList.isNotEmpty()) {
                SectionBarTitle(trDl(lang, "التحميلات الجارية", "En cours", "Active Downloads"))
                activeList.forEach { dl ->
                    ActiveDownloadComposeCard(
                        dl = dl,
                        lang = lang,
                        onTogglePause = {
                            if (dl.status == DownloadStatus.PAUSED || dl.status == DownloadStatus.FAILED) {
                                MovieDownloadManager.resumeDownload(context, dl.key)
                            } else {
                                MovieDownloadManager.pauseDownload(context, dl.key)
                            }
                        },
                        onCancel = {
                            MovieDownloadManager.cancelDownload(context, dl.key)
                            localTick++
                        },
                    )
                }
            }

            // 5. Completed Downloads Header ("| المكتملة")
            SectionBarTitle(trDl(lang, "المكتملة", "Terminés", "Completed"))

            if (completedRecords.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        0 to trDl(lang, "الكل", "Tout", "All"),
                        1 to trDl(lang, "أفلام", "Films", "Movies"),
                        2 to trDl(lang, "مسلسلات", "Séries", "Series"),
                    ).forEach { (idx, label) ->
                        ReyzoPillChip(
                            label = label,
                            selected = filterTab == idx,
                            onClick = { filterTab = idx },
                        )
                    }
                }
            }

            val filtered = remember(completedRecords, filterTab) {
                when (filterTab) {
                    1 -> completedRecords.filter { !it.isSeries }
                    2 -> completedRecords.filter { it.isSeries }
                    else -> completedRecords
                }
            }

            if (filtered.isEmpty()) {
                // Clean Empty State matching Screenshot 192658
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .background(Color(0xFF1A1A20), CircleShape)
                            .border(1.dp, Color(0x18FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(dlEmptyIcon, contentDescription = null, tint = CineMaxComposeColors.TextMuted, modifier = Modifier.size(28.dp))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = trDl(lang, "لا توجد تحميلات مكتملة", "Aucun téléchargement terminé", "No completed downloads"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = trDl(
                            lang,
                            "اضغط زر التحميل في صفحة أي فيلم أو مسلسل لتشاهده لاحقاً بلا إنترنت",
                            "Appuyez sur Télécharger sur n'importe quel titre pour regarder hors ligne",
                            "Tap Download on any movie or series to watch offline anytime",
                        ),
                        color = CineMaxComposeColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                        fontFamily = ReyzoCineMaxFontFamily,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            } else {
                filtered.forEach { rec ->
                    CompletedDownloadComposeCard(
                        rec = rec,
                        lang = lang,
                        onPlay = { onPlayOffline(rec) },
                        onDelete = {
                            showCineMaxConfirmComposeDialog(
                                context = context,
                                title = trDl(lang, "حذف التحميل؟", "Supprimer ?", "Delete Download?"),
                                message = trDl(
                                    lang,
                                    "سيتم حذف «${rec.title}» وتحرير ${MovieDownloadManager.formatBytes(rec.fileSizeBytes)}.",
                                    "« ${rec.title} » sera supprimé (${MovieDownloadManager.formatBytes(rec.fileSizeBytes)}).",
                                    "\"${rec.title}\" will be deleted, freeing ${MovieDownloadManager.formatBytes(rec.fileSizeBytes)}.",
                                ),
                                confirmText = trDl(lang, "حذف", "Supprimer", "Delete"),
                                cancelText = trDl(lang, "إلغاء", "Annuler", "Cancel"),
                                isDestructive = true,
                                onConfirm = {
                                    MovieDownloadManager.deleteDownloadedRecord(context, rec)
                                    localTick++
                                },
                            )
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionBarTitle(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(18.dp)
                .background(CineMaxComposeColors.accentPrimary, CircleShape),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            color = CineMaxComposeColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ReyzoCineMaxFontFamily,
        )
    }
}

@Composable
private fun StorageLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = CineMaxComposeColors.TextMuted,
            fontSize = 11.5.sp,
            fontFamily = ReyzoCineMaxFontFamily,
        )
    }
}

@Composable
private fun ActiveDownloadComposeCard(
    dl: ActiveDownloadState,
    lang: String,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
) {
    val cardShape = RoundedCornerShape(18.dp)
    val isPaused = dl.status == DownloadStatus.PAUSED || dl.status == DownloadStatus.FAILED
    val actionIcon = rememberSvgIcon(if (isPaused) CineMaxIconPaths.PLAY else CineMaxIconPaths.PAUSE, filled = true, strokeWidth = 1.4f)
    val closeIcon = rememberSvgIcon(CineMaxIconPaths.CLOSE, filled = false, strokeWidth = 2.1f)
    val statusText = when (dl.status) {
        DownloadStatus.PREPARING -> trDl(lang, "جارٍ الاتصال بالسيرفر…", "Connexion…", "Connecting…")
        DownloadStatus.MERGING -> trDl(lang, "جارٍ تجهيز الملف…", "Finalisation…", "Finalizing…")
        DownloadStatus.PAUSED -> trDl(lang, "متوقف مؤقتاً · ${dl.progressPercent}%", "En pause · ${dl.progressPercent}%", "Paused · ${dl.progressPercent}%")
        DownloadStatus.FAILED -> dl.errorMessage.ifBlank { trDl(lang, "توقف بسبب خطأ — اضغط للاستئناف", "Erreur — appuyez pour reprendre", "Failed — tap to retry") }
        else -> "${trDl(lang, "جارٍ التحميل", "Téléchargement", "Downloading")} ${dl.progressPercent}% · ${MovieDownloadManager.formatSpeed(dl.speedBytesPerSec)}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(CineMaxComposeColors.surface, cardShape)
            .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dl.title,
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$statusText · ${dl.qualityLabel}",
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .cinemaxHaloChip(CircleShape)
                    .clickable(onClick = onTogglePause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(actionIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0x18FFFFFF), CircleShape)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(closeIcon, contentDescription = null, tint = CineMaxComposeColors.TextSecondary, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { (dl.progressPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = CineMaxComposeColors.accentPrimary,
            trackColor = Color(0x24FFFFFF),
        )
    }
}

@Composable
private fun CompletedDownloadComposeCard(
    rec: DownloadedVodRecord,
    lang: String,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    val cardShape = RoundedCornerShape(18.dp)
    val playIcon = rememberSvgIcon(CineMaxIconPaths.PLAY, filled = true, strokeWidth = 1.4f)
    val trashIcon = rememberSvgIcon(CineMaxIconPaths.TRASH, filled = false, strokeWidth = 1.9f)
    val epLabel = if (rec.isSeries) "S${rec.season} E${rec.episode} · " else ""
    val meta = "$epLabel${rec.qualityLabel} · ${MovieDownloadManager.formatBytes(rec.fileSizeBytes)}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(CineMaxComposeColors.surface, cardShape)
            .border(1.dp, CineMaxComposeColors.HairlineBorder, cardShape)
            .clickable(onClick = onPlay)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .cinemaxAccentSurface(RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(playIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rec.title,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ReyzoCineMaxFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = meta,
                color = CineMaxComposeColors.TextMuted,
                fontSize = 12.sp,
                fontFamily = ReyzoCineMaxFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color(0x16FFFFFF), CircleShape)
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(trashIcon, contentDescription = null, tint = Color(0xFFFF6B70), modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Downloads Settings Bottom Sheet — Exact match to Screenshot_20270101_192711_CineMax.jpg
 * - Solid dark surface (#141418)
 * - Large iOS green switches (#22C55E)
 * - Sticky White Glossy "تم / Done" Button ALWAYS pinned at bottom (OUTSIDE scroll)
 */
fun showDownloadsSettingsComposeSheet(
    context: Context,
    lang: String,
    completedCount: Int,
    onClearAll: () -> Unit,
    onChanged: () -> Unit,
): com.google.android.material.bottomsheet.BottomSheetDialog {
    val prefs = context.getSharedPreferences("cmx_dl", Context.MODE_PRIVATE)
    return showCineMaxComposeBottomSheet(context) { dismiss ->
        var wifiOnly by remember { mutableStateOf(prefs.getBoolean("wifi_only", true)) }
        var parallel by remember { mutableIntStateOf(prefs.getInt("par", 2)) }
        var defaultQuality by remember { mutableStateOf(prefs.getString("dq", "تلقائي") ?: "تلقائي") }
        var autoNext by remember { mutableStateOf(prefs.getBoolean("next", true)) }
        var deleteWatched by remember { mutableStateOf(prefs.getBoolean("delw", false)) }
        var nightOnly by remember { mutableStateOf(prefs.getBoolean("night", false)) }
        var streamWhileDl by remember { mutableStateOf(prefs.getBoolean("stream", true)) }
        var notifyComplete by remember { mutableStateOf(prefs.getBoolean("notify", true)) }

        fun saveAll() {
            prefs.edit()
                .putBoolean("wifi_only", wifiOnly)
                .putInt("par", parallel)
                .putString("dq", defaultQuality)
                .putBoolean("next", autoNext)
                .putBoolean("delw", deleteWatched)
                .putBoolean("night", nightOnly)
                .putBoolean("stream", streamWhileDl)
                .putBoolean("notify", notifyComplete)
                .apply()
            onChanged()
        }

        CineMaxBottomSheetFrame(
            title = trDl(lang, "إعدادات التحميلات", "Paramètres de téléchargement", "Download Settings"),
            doneText = trDl(lang, "تم", "Terminé", "Done"),
            onDone = {
                saveAll()
                dismiss()
            },
            footerHint = trDl(lang, "التحميل الذكي يظهر أيضاً في الإعدادات العامة للتطبيق", "Aussi accessible depuis les paramètres généraux", "Smart Downloads also syncs with App Settings"),
        ) {
            CineMaxSettingsGroupCard(title = trDl(lang, "الشبكة والجودة", "Réseau et qualité", "Network & Quality")) {
                CineMaxSettingsToggleRow(
                    title = trDl(lang, "التحميل عبر Wi-Fi فقط", "Wi-Fi uniquement", "Wi-Fi Only"),
                    checked = wifiOnly,
                    onCheckedChange = { wifiOnly = it; saveAll() },
                )
                CineMaxSettingsDivider()
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = trDl(lang, "عدد التحميلات في نفس الوقت", "Téléchargements simultanés", "Simultaneous Downloads"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { cnt ->
                            ReyzoPillChip(
                                label = "$cnt",
                                selected = parallel == cnt,
                                onClick = { parallel = cnt; saveAll() },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = trDl(lang, "الجودة الافتراضية", "Qualité par défaut", "Default Quality"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("تلقائي", "1080p", "720p", "480p").forEach { q ->
                            ReyzoPillChip(
                                label = q,
                                selected = defaultQuality == q,
                                onClick = { defaultQuality = q; saveAll() },
                            )
                        }
                    }
                }
            }

            CineMaxSettingsGroupCard(title = trDl(lang, "التحميل الذكي", "Téléchargement intelligent", "Smart Downloads")) {
                CineMaxSettingsToggleRow(
                    title = trDl(lang, "تحميل الحلقة التالية", "Télécharger l'épisode suivant", "Download Next Episode"),
                    subtitle = trDl(lang, "حين تنهي حلقة محمّلة تبدأ التالية تلقائياً", "Télécharge automatiquement l'épisode suivant", "Automatically downloads the next episode"),
                    checked = autoNext,
                    onCheckedChange = { autoNext = it; saveAll() },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trDl(lang, "حذف ما شاهدته", "Supprimer les épisodes vus", "Delete Watched"),
                    subtitle = trDl(lang, "تُحذف الحلقة بعد مشاهدتها لتوفير المساحة", "Libère de l'espace après visionnage", "Deletes episodes after watching to free space"),
                    checked = deleteWatched,
                    onCheckedChange = { deleteWatched = it; saveAll() },
                )
                CineMaxSettingsDivider()
                CineMaxSettingsToggleRow(
                    title = trDl(lang, "التحميل ليلاً", "Télécharger la nuit", "Download at Night"),
                    subtitle = trDl(lang, "تنتظر التحميلات حتى الليل (1–7 صباحاً) أو على الشاحن", "Attend la nuit (1h–7h) ou la charge", "Waits until night (1–7 AM) or charging"),
                    checked = nightOnly,
                    onCheckedChange = { nightOnly = it; saveAll() },
                )
            }

            CineMaxSettingsGroupCard(title = trDl(lang, "المشاهدة أثناء التحميل", "Lecture pendant téléchargement", "Stream While Downloading")) {
                CineMaxSettingsToggleRow(
                    title = trDl(lang, "البث من الإنترنت عند الحاجة", "Diffuser en ligne si besoin", "Stream Online When Needed"),
                    subtitle = trDl(lang, "إن سبقت الجزء المحمّل نبثّ من الإنترنت ويستمر التحميل", "Diffuse en ligne si vous dépassez le tampon", "Streams online if you catch up to download"),
                    checked = streamWhileDl,
                    onCheckedChange = { streamWhileDl = it; saveAll() },
                )
            }

            CineMaxSettingsGroupCard(title = trDl(lang, "الإشعارات", "Notifications", "Notifications")) {
                CineMaxSettingsToggleRow(
                    title = trDl(lang, "إشعار عند اكتمال التحميل", "Notifier à la fin", "Notify When Complete"),
                    checked = notifyComplete,
                    onCheckedChange = { notifyComplete = it; saveAll() },
                )
            }

            // Delete All Downloads Card (matches bottom of Screenshot 192715)
            val delShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(delShape)
                    .background(Color(0xFF1A1A20), delShape)
                    .border(1.dp, Color(0x18FFFFFF), delShape)
                    .clickable(enabled = completedCount > 0) {
                        dismiss()
                        showCineMaxConfirmComposeDialog(
                            context = context,
                            title = trDl(lang, "حذف كل التحميلات؟", "Tout supprimer ?", "Delete All Downloads?"),
                            message = trDl(lang, "سيتم حذف جميع الملفات المحمّلة ($completedCount) من الجهاز.", "Tous les fichiers ($completedCount) seront supprimés.", "All $completedCount downloaded files will be deleted."),
                            confirmText = trDl(lang, "حذف الكل", "Tout supprimer", "Delete All"),
                            cancelText = trDl(lang, "إلغاء", "Annuler", "Cancel"),
                            isDestructive = true,
                            onConfirm = {
                                onClearAll()
                                Toast.makeText(context, trDl(lang, "تم حذف كل التحميلات", "Tous les téléchargements supprimés", "All downloads deleted"), Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                    .padding(16.dp),
            ) {
                Text(
                    text = trDl(lang, "حذف كل التحميلات", "Supprimer tous les téléchargements", "Delete All Downloads"),
                    color = Color(0xFFFCA5A5),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (completedCount > 0) {
                        trDl(lang, "$completedCount ملفات مكتملة", "$completedCount fichiers terminés", "$completedCount completed files")
                    } else {
                        trDl(lang, "لا توجد تحميلات مكتملة", "Aucun téléchargement terminé", "No completed downloads")
                    },
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }
        }
    }
}
