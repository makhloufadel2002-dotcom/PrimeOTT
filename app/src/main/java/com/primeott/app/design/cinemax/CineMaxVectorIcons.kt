package com.primeott.app.design.cinemax

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Pure 24x24 SVG ImageVector icons for the entire Reyzo CineMax Compose UI.
 * ZERO emojis used anywhere.
 */
object CineMaxIconPaths {
    // 5 Main Bottom Navigation Tabs (Home, Library, Live, Watch, Account)
    const val HOME = "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"
    const val LIBRARY = "M4 5.5A1.5 1.5 0 0 1 5.5 4h13A1.5 1.5 0 0 1 20 5.5v13a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18.5zM8 4v16M16 4v16M4 9h4M16 9h4M4 15h4M16 15h4"
    const val LIVE = "M4 6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM8 21h8M12 17v4"
    const val WATCH_PARTY = "M16 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8 12a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM2 20c.8-3.2 3.3-5 6-5s5.2 1.8 6 5M15 15c2.5 0 5 1.4 6 4.5"
    const val ACCOUNT = "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21c1-4 4.5-6 8-6s7 2 8 6"

    // Bookmark / Lists / History / Downloads
    const val BOOKMARK = "M5 4.5h14v16l-7-4.5-7 4.5z"
    const val DOWNLOAD = "M12 4v11M7 10l5 5 5-5M5 20h14"
    const val HISTORY = "M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5M12 7v5l3 2"
    const val SEARCH = "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM20 20l-3.5-3.5"
    const val MIC = "M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM19 11a7 7 0 0 1-14 0M12 18v3M8 21h8"
    const val FILTER = "M4 6h16M7 12h10M10 18h4"

    // Account & Settings Badges
    const val STATS = "M18 20V10M12 20V4M6 20v-6"
    const val PLAY = "M6 4l14 8-14 8z"
    const val SUBTITLES = "M3 6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM7 13h4M13 13h4M7 16h6"
    const val BELL = "M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9M13.73 21a2 2 0 0 1-3.46 0"
    const val PALETTE = "M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c1.4 0 2.5-1.1 2.5-2.5 0-.6-.2-1.2-.6-1.6-.4-.4-.6-1-.6-1.6 0-1.4 1.1-2.5 2.5-2.5H18c2.2 0 4-1.8 4-4 0-4.4-4.5-7.8-10-7.8z"
    const val LOCK = "M5 11h14v10H5zM8 11V7a4 4 0 0 1 8 0v4"
    const val GLOBE = "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zM2 12h20M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"
    const val SERVER = "M4 5h16v5H4zM4 14h16v5H4zM8 7.5h.01M8 16.5h.01"
    const val STORAGE = "M4 6c0-1.7 3.6-3 8-3s8 1.3 8 3v12c0 1.7-3.6 3-8 3s-8-1.3-8-3zM4 12c0 1.7 3.6 3 8 3s8-1.3 8-3"
    const val INFO = "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zM12 16v-4M12 8h.01"
    const val SPARKLE = "M12 3l2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2z"
    const val SETTINGS_GEAR = "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"
    const val NAV_BAR = "M4 15h16a2 2 0 0 1 2 2v1a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-1a2 2 0 0 1 2-2zM7 17.5h.01M12 17.5h.01M17 17.5h.01"
    const val WIFI = "M5 12.55a11 11 0 0 1 14.08 0M1.42 9a16 16 0 0 1 21.16 0M8.53 16.11a6 6 0 0 1 6.95 0M12 20h.01"
    const val TRASH = "M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14M10 11v6M14 11v6"
    const val CHECK = "M5 12.5l4.5 4.5L19 7.5"
    const val CLOSE = "M18 6L6 18M6 6l12 12"
    const val CHEVRON_LEFT = "M15 18l-6-6 6-6"
    const val CHEVRON_RIGHT = "M9 18l6-6-6-6"
    const val STAR = "M12 2l3.1 6.3 7 1-5 4.9 1.2 6.9L12 17.8l-6.3 3.3 1.2-6.9-5-4.9 7-1z"
    const val EYE = "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z"
    const val LOGOUT = "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9"
    const val SPEED = "M12 21a9 9 0 1 1 9-9M12 12l4-4M12 12h.01"
    const val AUDIO = "M11 5L6 9H2v6h4l5 4V5zM15.54 8.46a5 5 0 0 1 0 7.07M19.07 4.93a10 10 0 0 1 0 14.14"
    const val PAUSE = "M6 4h4v16H6zM14 4h4v16h-4z"
    const val FILM = "M3 5h18v14H3zM7 5v14M17 5v14M3 9h4M17 9h4M3 15h4M17 15h4"
    const val GOOGLE_G = "M21.35 11.1H12v2.8h5.35c-.45 2.4-2.55 4.1-5.35 4.1a6 6 0 1 1 0-12c1.55 0 2.95.6 4.02 1.56l2.06-2.06A8.96 8.96 0 0 0 12 3a9 9 0 1 0 0 18c5.2 0 8.65-3.65 8.65-8.8 0-.4-.04-.75-.1-1.1z"
    const val TELEGRAM = "M21 4L2 11.5l6.5 2.5L18 7l-7.5 8.5V20l3.5-3 4.5 2z"
    const val AI_BRAIN = "M12 3l2 4.5L18.5 9 14 11l-2 4.5L10 11 5.5 9 10 7.5zM19 15l1 2.2 2.2 1-2.2 1L19 21.5l-1-2.3-2.2-1 2.2-1z"
    const val FRIENDS = "M16 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8 12a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM2 20c.8-3.2 3.3-5 6-5s5.2 1.8 6 5"
}

fun buildSvgVector(
    pathData: String,
    filled: Boolean = false,
    strokeWidth: Float = if (filled) 1.9f else 2.1f,
): ImageVector {
    val nodes = PathParser().parsePathString(pathData).toNodes()
    return ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = nodes,
        fill = if (filled) SolidColor(Color.White) else null,
        stroke = SolidColor(Color.White),
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}

@Composable
fun rememberSvgIcon(
    pathData: String,
    filled: Boolean = false,
    strokeWidth: Float = if (filled) 1.9f else 2.1f,
): ImageVector = remember(pathData, filled, strokeWidth) {
    buildSvgVector(pathData, filled, strokeWidth)
}
