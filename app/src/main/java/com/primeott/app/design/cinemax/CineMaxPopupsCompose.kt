package com.primeott.app.design.cinemax

import android.app.Dialog
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.sections.StreamingProFilters

private fun trPop(lang: String, ar: String, fr: String, en: String): String = when (lang) {
    "fr" -> fr
    "en" -> en
    else -> ar
}

// =========================================================================
// 1. LIBRARY ANIMATED SLIDING-FOCUS SEGMENTED TAB BAR (Movies / Series)
// =========================================================================

@Composable
fun CineMaxSegmentedTabBarCompose(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return
    val clampedIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val outerShape = CircleShape

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(outerShape)
            .background(Color(0x14FFFFFF), outerShape)
            .border(1.dp, Color(0x1FFFFFFF), outerShape)
            .padding(4.dp),
    ) {
        val segmentWidth = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * clampedIndex,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "library_tab_slide",
        )

        // Sliding glowing capsule pill behind active tab (auto-mirrors in RTL via Modifier.offset(x = ...))
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .cinemaxAccentSurface(CircleShape),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            tabs.forEachIndexed { idx, label ->
                val isSelected = idx == clampedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else CineMaxComposeColors.TextMuted,
                    animationSpec = tween(220),
                    label = "library_tab_text_$idx",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// =========================================================================
// 2. SHARED RADIO CHECK INDICATOR & OPTION ROW (PURE SVG VECTOR, ZERO EMOJI)
// =========================================================================

@Composable
private fun CineMaxRadioBadge(selected: Boolean) {
    val checkIcon = rememberSvgIcon(CineMaxIconPaths.CHECK, filled = false, strokeWidth = 2.6f)
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) CineMaxComposeColors.accentPrimary else Color.Transparent, CircleShape)
            .border(
                width = if (selected) 0.dp else 1.5.dp,
                color = if (selected) Color.Transparent else Color(0xFF52525B),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = checkIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun CineMaxSelectableCardRow(
    title: String,
    subtitle: String? = null,
    badges: List<Pair<String, Color>> = emptyList(),
    leadingIconPath: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val fill = if (selected) CineMaxComposeColors.accentPrimary.copy(alpha = 0.16f) else Color(0x10FFFFFF)
    val border = if (selected) CineMaxComposeColors.accentPrimary else Color(0x1AFFFFFF)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill, shape)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingIconPath != null) {
            val icon = rememberSvgIcon(leadingIconPath, filled = false, strokeWidth = 2.0f)
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) CineMaxComposeColors.accentPrimary.copy(alpha = 0.24f) else Color(0x14FFFFFF),
                        RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else CineMaxComposeColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                badges.forEach { (bText, bColor) ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bColor.copy(alpha = 0.18f), CircleShape)
                            .border(0.8.dp, bColor.copy(alpha = 0.42f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = bText,
                            color = bColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = ReyzoCineMaxFontFamily,
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = CineMaxComposeColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = ReyzoCineMaxFontFamily,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        CineMaxRadioBadge(selected = selected)
    }
}

// =========================================================================
// 3. GENERIC OPTION PICKER BOTTOM SHEET (Sticky White Done Footer)
// =========================================================================

fun showCineMaxOptionPickerComposeSheet(
    context: Context,
    title: String,
    subtitle: String? = null,
    options: List<Pair<String, String>>,
    selectedCode: String,
    onSelected: (String) -> Unit,
): BottomSheetDialog {
    val lang = SessionManager.getLanguage(context)
    return showCineMaxComposeBottomSheet(context) { dismiss ->
        var current by remember { mutableStateOf(selectedCode) }
        CineMaxBottomSheetFrame(
            title = title,
            subtitle = subtitle,
            onClose = dismiss,
            doneText = trPop(lang, "تم", "Terminé", "Done"),
            onDone = {
                dismiss()
                if (current != selectedCode) onSelected(current)
            },
        ) {
            options.forEach { (code, label) ->
                CineMaxSelectableCardRow(
                    title = label,
                    selected = code == current,
                    onClick = {
                        current = code
                        dismiss()
                        onSelected(code)
                    },
                )
            }
        }
    }
}

// =========================================================================
// 4. LIBRARY UNIFIED SORT & FILTER BOTTOM SHEET (Sticky White Done Footer)
// =========================================================================

fun showCineMaxUnifiedFiltersComposeSheet(
    context: Context,
    isSeries: Boolean,
    currentState: StreamingProFilters.FilterState,
    extraSortOptions: List<Pair<String, String>>? = null,
    onApply: (StreamingProFilters.FilterState) -> Unit,
): BottomSheetDialog {
    val lang = SessionManager.getLanguage(context)
    val sortOptions = extraSortOptions ?: StreamingProFilters.getSortOptions(context)
    val genreOptions = StreamingProFilters.getGenreOptions(context, isSeries)
    val yearOptions = StreamingProFilters.getYearOptions(context)
    val languageOptions = StreamingProFilters.getLanguageOptions(context)

    return showCineMaxComposeBottomSheet(context) { dismiss ->
        var draft by remember { mutableStateOf(currentState) }

        CineMaxBottomSheetFrame(
            title = trPop(lang, "ترتيب وتصفية", "Trier et filtrer", "Sort & Filter"),
            subtitle = trPop(lang, "خصّص عرض المكتبة حسب ذوقك", "Personnalisez la bibliothèque", "Refine your library view"),
            headerActionText = trPop(lang, "إعادة الضبط", "Réinitialiser", "Reset"),
            onHeaderAction = { draft = StreamingProFilters.FilterState() },
            doneText = trPop(lang, "تم · تطبيق الفلاتر", "Appliquer", "Apply Filters"),
            onDone = {
                dismiss()
                onApply(draft)
            },
        ) {
            FilterPillGroupSection(
                label = trPop(lang, "الترتيب حسب", "Trier par", "Sort By"),
                options = sortOptions,
                selectedCode = draft.sortMode,
                onSelect = { draft = draft.copy(sortMode = it) },
            )
            FilterPillGroupSection(
                label = trPop(lang, "التصنيف", "Genre", "Genre"),
                options = genreOptions,
                selectedCode = draft.genreId,
                onSelect = { draft = draft.copy(genreId = it) },
            )
            FilterPillGroupSection(
                label = trPop(lang, "سنة الإصدار", "Année de sortie", "Release Year"),
                options = yearOptions,
                selectedCode = draft.yearCode,
                onSelect = { draft = draft.copy(yearCode = it) },
            )
            FilterPillGroupSection(
                label = trPop(lang, "اللغة الأصلية", "Langue originale", "Original Language"),
                options = languageOptions,
                selectedCode = draft.languageCode,
                onSelect = { draft = draft.copy(languageCode = it) },
            )
        }
    }
}

@Composable
private fun FilterPillGroupSection(
    label: String,
    options: List<Pair<String, String>>,
    selectedCode: String,
    onSelect: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = CineMaxComposeColors.TextMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ReyzoCineMaxFontFamily,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (code, text) ->
                ReyzoPillChip(
                    label = text,
                    selected = code == selectedCode,
                    onClick = { onSelect(code) },
                )
            }
        }
    }
}

// =========================================================================
// 5. PLAYER SHEETS: SERVER PICKER, QUALITY PICKER, AUDIO TRACKS, SPEED
// =========================================================================

data class ComposeServerOption(
    val index: Int,
    val label: String,
    val subtitle: String? = null,
    val isPrimary: Boolean = false,
    val isDirectFast: Boolean = false,
)

fun showCineMaxServerPickerComposeSheet(
    context: Context,
    title: String,
    subtitle: String,
    servers: List<ComposeServerOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
): BottomSheetDialog {
    val lang = SessionManager.getLanguage(context)
    return showCineMaxComposeBottomSheet(context) { dismiss ->
        var current by remember { mutableIntStateOf(selectedIndex) }
        CineMaxBottomSheetFrame(
            title = title,
            subtitle = subtitle,
            onClose = dismiss,
            doneText = trPop(lang, "تم", "Terminé", "Done"),
            onDone = dismiss,
        ) {
            servers.forEach { srv ->
                val badges = buildList {
                    if (srv.isPrimary) {
                        add(trPop(lang, "أساسي", "Principal", "Primary") to CineMaxComposeColors.accentPrimary)
                    }
                    if (srv.isDirectFast) {
                        add(trPop(lang, "جاهز", "Prêt", "Fast") to CineMaxComposeColors.SuccessGreen)
                    }
                }
                CineMaxSelectableCardRow(
                    title = srv.label,
                    subtitle = srv.subtitle,
                    badges = badges,
                    leadingIconPath = CineMaxIconPaths.SERVER,
                    selected = srv.index == current,
                    onClick = {
                        current = srv.index
                        dismiss()
                        onSelect(srv.index)
                    },
                )
            }
        }
    }
}

data class ComposeQualityOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String = "",
    val isSelected: Boolean = false,
)

fun showCineMaxQualityPickerComposeSheet(
    context: Context,
    title: String,
    subtitle: String,
    options: List<ComposeQualityOption>,
    onSelect: (ComposeQualityOption) -> Unit,
): BottomSheetDialog {
    val lang = SessionManager.getLanguage(context)
    return showCineMaxComposeBottomSheet(context) { dismiss ->
        CineMaxBottomSheetFrame(
            title = title,
            subtitle = subtitle,
            onClose = dismiss,
            doneText = trPop(lang, "تم", "Terminé", "Done"),
            onDone = dismiss,
        ) {
            options.forEach { opt ->
                val badges = if (opt.badge.isNotBlank()) {
                    listOf(opt.badge to CineMaxComposeColors.accentBright)
                } else {
                    emptyList()
                }
                CineMaxSelectableCardRow(
                    title = opt.title,
                    subtitle = opt.subtitle.ifBlank { null },
                    badges = badges,
                    leadingIconPath = CineMaxIconPaths.FILM,
                    selected = opt.isSelected,
                    onClick = {
                        dismiss()
                        onSelect(opt)
                    },
                )
            }
        }
    }
}

data class ComposeAudioOption(
    val id: String,
    val label: String,
    val subtitle: String? = null,
    val isSelected: Boolean = false,
)

fun showCineMaxAudioTrackComposeSheet(
    context: Context,
    title: String,
    tracks: List<ComposeAudioOption>,
    onSelect: (ComposeAudioOption) -> Unit,
): BottomSheetDialog {
    val lang = SessionManager.getLanguage(context)
    return showCineMaxComposeBottomSheet(context) { dismiss ->
        CineMaxBottomSheetFrame(
            title = title,
            subtitle = trPop(lang, "اختر المسار الصوتي المتوفر", "Choisissez la piste audio", "Choose available audio track"),
            onClose = dismiss,
            doneText = trPop(lang, "تم", "Terminé", "Done"),
            onDone = dismiss,
        ) {
            tracks.forEach { track ->
                CineMaxSelectableCardRow(
                    title = track.label,
                    subtitle = track.subtitle,
                    leadingIconPath = CineMaxIconPaths.AUDIO,
                    selected = track.isSelected,
                    onClick = {
                        dismiss()
                        onSelect(track)
                    },
                )
            }
        }
    }
}

fun showCineMaxPlaybackSpeedComposeSheet(
    context: Context,
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onOpenSubtitlesClick: (() -> Unit)? = null,
): BottomSheetDialog {
    val lang = SessionManager.getLanguage(context)
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    return showCineMaxComposeBottomSheet(context) { dismiss ->
        var picked by remember { mutableFloatStateOf(currentSpeed) }

        CineMaxBottomSheetFrame(
            title = trPop(lang, "سرعة التشغيل", "Vitesse de lecture", "Playback Speed"),
            subtitle = trPop(lang, "اختر سرعة العرض المناسبة لك", "Ajustez la vitesse de lecture", "Choose your preferred speed"),
            onClose = dismiss,
            doneText = trPop(lang, "تم", "Terminé", "Done"),
            onDone = dismiss,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                speeds.forEach { sp ->
                    val label = if (sp == 1.0f) trPop(lang, "1x (عادي)", "1x (Normal)", "1x (Normal)") else "${sp}x"
                    ReyzoPillChip(
                        label = label,
                        selected = sp == picked,
                        onClick = {
                            picked = sp
                            onSelectSpeed(sp)
                            dismiss()
                        },
                    )
                }
            }

            if (onOpenSubtitlesClick != null) {
                val subIcon = rememberSvgIcon(CineMaxIconPaths.SUBTITLES, filled = false, strokeWidth = 2.0f)
                val chevIcon = rememberSvgIcon(CineMaxIconPaths.CHEVRON_LEFT, filled = false, strokeWidth = 2.2f)
                val rowShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .cinemaxGlassLight(rowShape)
                        .clickable {
                            dismiss()
                            onOpenSubtitlesClick()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = subIcon,
                            contentDescription = null,
                            tint = CineMaxComposeColors.accentBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = trPop(lang, "ترجمة من الإنترنت", "Sous-titres en ligne", "Online Subtitles"),
                            color = CineMaxComposeColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = ReyzoCineMaxFontFamily,
                        )
                    }
                    Icon(
                        imageVector = chevIcon,
                        contentDescription = null,
                        tint = CineMaxComposeColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// =========================================================================
// 6. MOVIE / SERIES QUICK ACTIONS BOTTOM SHEET (Pure Vector Icons)
// =========================================================================

fun showCineMaxMovieQuickActionsComposeSheet(
    context: Context,
    title: String,
    subtitle: String,
    isFavorite: Boolean,
    isWatched: Boolean,
    onWatchNow: () -> Unit,
    onDownload: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onViewDetails: () -> Unit,
): BottomSheetDialog {
    val lang = SessionManager.getLanguage(context)
    return showCineMaxComposeBottomSheet(context) { dismiss ->
        CineMaxBottomSheetFrame(
            title = title,
            subtitle = subtitle,
            onClose = dismiss,
            doneText = trPop(lang, "إغلاق", "Fermer", "Close"),
            onDone = dismiss,
        ) {
            val playIcon = rememberSvgIcon(CineMaxIconPaths.PLAY, filled = true)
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(playIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trPop(lang, "شاهد الآن", "Regarder", "Watch Now"),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }

            val rows = listOf(
                Triple(CineMaxIconPaths.DOWNLOAD, trPop(lang, "تحميل للمشاهدة بدون إنترنت", "Télécharger hors ligne", "Download Offline"), onDownload),
                Triple(
                    CineMaxIconPaths.BOOKMARK,
                    if (isFavorite) trPop(lang, "في قائمتي", "Dans ma liste", "In My List")
                    else trPop(lang, "أضف إلى قائمتي", "Ajouter à ma liste", "Add to My List"),
                    onToggleFavorite,
                ),
                Triple(
                    CineMaxIconPaths.EYE,
                    if (isWatched) trPop(lang, "تمت مشاهدته", "Déjà vu", "Marked as Watched")
                    else trPop(lang, "تحديد كمشاهد", "Marquer comme vu", "Mark as Watched"),
                    onToggleWatched,
                ),
                Triple(CineMaxIconPaths.INFO, trPop(lang, "عرض التفاصيل", "Voir les détails", "View Details"), onViewDetails),
            )
            rows.forEach { (iconPath, label, action) ->
                val icon = rememberSvgIcon(iconPath, filled = false, strokeWidth = 2.0f)
                val rowShape = RoundedCornerShape(16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(Color(0x12FFFFFF), rowShape)
                        .border(1.dp, Color(0x1EFFFFFF), rowShape)
                        .clickable {
                            dismiss()
                            action()
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = CineMaxComposeColors.TextPrimary, modifier = Modifier.size(19.dp))
                    Text(
                        text = label,
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }
        }
    }
}

// =========================================================================
// 7. PERMISSION DIALOG & NOTICE / UPDATE / ANNOUNCEMENT DIALOG (Pure Compose)
// =========================================================================

fun showCineMaxPermissionComposeDialog(
    context: Context,
    title: String,
    subtitle: String,
    bullets: List<String>,
    iconPath: String = CineMaxIconPaths.BELL,
    accentColor: Color = CineMaxComposeColors.accentPrimary,
    primaryButtonText: String,
    secondaryButtonText: String,
    footerHint: String,
    onAllow: () -> Unit,
    onDismiss: () -> Unit = {},
): Dialog {
    return showCineMaxComposeDialog(context = context, cancelable = true) { dismiss ->
        val cardShape = RoundedCornerShape(28.dp)
        val listShape = RoundedCornerShape(18.dp)
        val mainIcon = rememberSvgIcon(iconPath, filled = false, strokeWidth = 2.0f)
        val checkIcon = rememberSvgIcon(CineMaxIconPaths.CHECK, filled = false, strokeWidth = 2.6f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Color(0xFF141416), cardShape)
                .border(1.dp, Color(0x1FFFFFFF), cardShape)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .background(accentColor.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, accentColor.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .background(accentColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(mainIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                fontFamily = ReyzoCineMaxFontFamily,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                color = CineMaxComposeColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                fontFamily = ReyzoCineMaxFontFamily,
            )

            if (bullets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1C1C1F), listShape)
                        .border(1.dp, Color(0x12FFFFFF), listShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    bullets.forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(accentColor.copy(alpha = 0.20f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(checkIcon, contentDescription = null, tint = accentColor, modifier = Modifier.size(12.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = line,
                                color = CineMaxComposeColors.TextPrimary,
                                fontSize = 13.5.sp,
                                fontFamily = ReyzoCineMaxFontFamily,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            ReyzoGlossyWhiteButton(
                text = primaryButtonText,
                onClick = {
                    dismiss()
                    onAllow()
                },
                height = 52.dp,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = secondaryButtonText,
                color = CineMaxComposeColors.TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = ReyzoCineMaxFontFamily,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        dismiss()
                        onDismiss()
                    }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )

            if (footerHint.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = footerHint,
                    color = CineMaxComposeColors.TextDim,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }
        }
    }
}

fun showCineMaxNoticeComposeDialog(
    context: Context,
    badgeLabel: String,
    accentColor: Color,
    title: String,
    body: String,
    changelogText: String = "",
    iconPath: String? = null,
    isForceUpdate: Boolean = false,
    primaryActionText: String,
    secondaryActionText: String? = null,
    showImmediately: Boolean = true,
    onPrimaryAction: (Dialog) -> Unit,
    onSecondaryAction: ((Dialog) -> Unit)? = null,
): Dialog {
    val lang = SessionManager.getLanguage(context)
    var dialogRef: Dialog? = null
    val dialog = showCineMaxComposeDialog(
        context = context,
        cancelable = !isForceUpdate,
        showImmediately = showImmediately,
    ) { dismiss ->
        val cardShape = RoundedCornerShape(28.dp)
        val boxShape = RoundedCornerShape(18.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Color(0xFF141416), cardShape)
                .border(1.dp, accentColor.copy(alpha = 0.35f), cardShape)
                .padding(22.dp),
            horizontalAlignment = if (iconPath != null) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            if (iconPath != null) {
                val vec = rememberSvgIcon(iconPath, filled = false, strokeWidth = 2.0f)
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .background(accentColor.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, accentColor.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(accentColor.copy(alpha = 0.24f), CircleShape)
                            .border(1.dp, accentColor.copy(alpha = 0.48f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(vec, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (badgeLabel.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .background(accentColor.copy(alpha = 0.18f), CircleShape)
                        .border(1.dp, accentColor.copy(alpha = 0.36f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badgeLabel,
                        color = accentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Text(
                text = title,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = if (iconPath != null) TextAlign.Center else TextAlign.Start,
                fontFamily = ReyzoCineMaxFontFamily,
                modifier = Modifier.fillMaxWidth(),
            )
            if (body.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = body,
                    color = CineMaxComposeColors.TextSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 21.sp,
                    textAlign = if (iconPath != null) TextAlign.Center else TextAlign.Start,
                    fontFamily = ReyzoCineMaxFontFamily,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (changelogText.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                        .clip(boxShape)
                        .background(Color(0xFF1C1C1F), boxShape)
                        .border(1.dp, Color(0x14FFFFFF), boxShape)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 15.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = trPop(lang, "الجديد في هذا الإصدار", "Nouveautés de cette version", "What's New"),
                        color = CineMaxComposeColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = changelogText,
                        color = CineMaxComposeColors.TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            ReyzoGlossyWhiteButton(
                text = primaryActionText,
                onClick = {
                    val d = dialogRef
                    if (d != null) onPrimaryAction(d) else dismiss()
                },
                height = 50.dp,
            )

            if (!isForceUpdate && !secondaryActionText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(14.dp))
                        .clickable {
                            val d = dialogRef
                            if (d != null && onSecondaryAction != null) {
                                onSecondaryAction(d)
                            } else {
                                dismiss()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = secondaryActionText,
                        color = CineMaxComposeColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            } else if (isForceUpdate && !secondaryActionText.isNullOrBlank() && onSecondaryAction != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(14.dp))
                        .clickable {
                            val d = dialogRef
                            if (d != null) onSecondaryAction(d) else dismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = secondaryActionText,
                        color = CineMaxComposeColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }
        }
    }
    dialogRef = dialog
    return dialog
}
