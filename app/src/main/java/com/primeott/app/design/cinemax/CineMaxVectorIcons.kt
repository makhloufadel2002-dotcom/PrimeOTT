package com.primeott.app.design.cinemax

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Pure 24x24 SVG Vector Icons for CineMax / Reyzo TV.
 * Zero emojis anywhere — every icon is rendered cleanly as a crisp vector path.
 */
object CineMaxVectorIcons {

    fun fromPath(
        pathData: String,
        filled: Boolean = false,
        strokeWidth: Float = if (filled) 1.85f else 2.15f,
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

    // -------------------------------------------------------------------------
    // Bottom Bar 5 Tabs (Home, Library, Live, Watch, Account)
    // -------------------------------------------------------------------------
    const val PATH_HOME = "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6h-6v6H4a1 1 0 0 1-1-1z"
    const val PATH_LIBRARY = "M5 4.5h14v16l-7-4.5-7 4.5z"
    const val PATH_LIVE = "M4 7.5a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM8 20.5h8M12 17.5v3M9.5 10.5l4.5 2-4.5 2z"
    const val PATH_WATCH = "M16 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8 12a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM2.5 20c.8-3.2 3.2-5 5.5-5s4.7 1.8 5.5 5M14.5 15c2.2 0 4.2 1.4 5 4.2"
    const val PATH_ACCOUNT = "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21c1-4 4.5-6 8-6s7 2 8 6"

    // -------------------------------------------------------------------------
    // Navigation & UI Icons
    // -------------------------------------------------------------------------
    val Back: ImageVector by lazy { fromPath("M15 6l-6 6 6 6", filled = false, strokeWidth = 2.2f) }
    val ChevronEnd: ImageVector by lazy { fromPath("M9 6l6 6-6 6", filled = false, strokeWidth = 2.0f) }
    val Close: ImageVector by lazy { fromPath("M6 6l12 12M18 6L6 18", filled = false, strokeWidth = 2.2f) }
    val Check: ImageVector by lazy { fromPath("M5 12.5l4.5 4.5L19 7.5", filled = false, strokeWidth = 2.5f) }
    val Search: ImageVector by lazy { fromPath("M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM20 20l-3.5-3.5", filled = false, strokeWidth = 2.1f) }
    val Mic: ImageVector by lazy { fromPath("M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5 11a7 7 0 0 0 14 0M12 18v3M9 21h6", filled = false, strokeWidth = 2.0f) }

    // -------------------------------------------------------------------------
    // Account, Settings & Media Icons
    // -------------------------------------------------------------------------
    val User: ImageVector by lazy { fromPath(PATH_ACCOUNT, filled = false, strokeWidth = 2.0f) }
    val Stats: ImageVector by lazy { fromPath("M6 19v-6M12 19V7M18 19v-9", filled = false, strokeWidth = 2.4f) }
    val Play: ImageVector by lazy { fromPath("M7 5.5l11 6.5-11 6.5z", filled = true, strokeWidth = 1.6f) }
    val PlayOutline: ImageVector by lazy { fromPath("M7 5.5l11 6.5-11 6.5z", filled = false, strokeWidth = 2.0f) }
    val Subtitles: ImageVector by lazy { fromPath("M3 6.5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM7 13h4M13 13h4M7 16h7", filled = false, strokeWidth = 2.0f) }
    val Download: ImageVector by lazy { fromPath("M12 4v11M7.5 10.5L12 15l4.5-4.5M5 19.5h14", filled = false, strokeWidth = 2.1f) }
    val History: ImageVector by lazy { fromPath("M3.5 12a8.5 8.5 0 1 0 2.5-6M3.5 5.5v4h4M12 7.5V12l3 2", filled = false, strokeWidth = 2.0f) }
    val Bookmark: ImageVector by lazy { fromPath(PATH_LIBRARY, filled = false, strokeWidth = 2.0f) }
    val BookmarkFilled: ImageVector by lazy { fromPath(PATH_LIBRARY, filled = true, strokeWidth = 1.6f) }
    val Bell: ImageVector by lazy { fromPath("M18 8.5a6 6 0 1 0-12 0c0 6-2.5 7.5-2.5 7.5h17S18 14.5 18 8.5zM10 19.5a2 2 0 0 0 4 0", filled = false, strokeWidth = 2.0f) }
    val Palette: ImageVector by lazy { fromPath("M12 3a9 9 0 0 0 0 18h1.2a2.3 2.3 0 0 0 1.6-3.9 2.2 2.2 0 0 1 1.6-3.7H18a3 3 0 0 0 3-3c0-4.1-4-7.4-9-7.4zM8.5 10a1 1 0 1 0 0 .01M12 8a1 1 0 1 0 0 .01M15.5 10a1 1 0 1 0 0 .01", filled = false, strokeWidth = 2.0f) }
    val Lock: ImageVector by lazy { fromPath("M6 11h12a1.5 1.5 0 0 1 1.5 1.5v7A1.5 1.5 0 0 1 18 21H6a1.5 1.5 0 0 1-1.5-1.5v-7A1.5 1.5 0 0 1 6 11zM8 11V7.5a4 4 0 1 1 8 0V11", filled = false, strokeWidth = 2.0f) }
    val Server: ImageVector by lazy { fromPath("M4 5.5a1.5 1.5 0 0 1 1.5-1.5h13A1.5 1.5 0 0 1 20 5.5v3A1.5 1.5 0 0 1 18.5 10h-13A1.5 1.5 0 0 1 4 8.5zM4 15.5A1.5 1.5 0 0 1 5.5 14h13a1.5 1.5 0 0 1 1.5 1.5v3a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18.5zM7.5 7h.01M7.5 17h.01", filled = false, strokeWidth = 2.0f) }
    val Storage: ImageVector by lazy { fromPath("M4 6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM4 13h16M8 16.5h.01M12 16.5h4", filled = false, strokeWidth = 2.0f) }
    val Globe: ImageVector by lazy { fromPath("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM3.5 12h17M12 3a13.5 13.5 0 0 1 0 18M12 3a13.5 13.5 0 0 0 0 18", filled = false, strokeWidth = 1.9f) }
    val Info: ImageVector by lazy { fromPath("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 11v5M12 8h.01", filled = false, strokeWidth = 2.0f) }
    val Friends: ImageVector by lazy { fromPath(PATH_WATCH, filled = false, strokeWidth = 1.9f) }
    val Sparkles: ImageVector by lazy { fromPath("M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9zM18.5 16l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8z", filled = false, strokeWidth = 1.9f) }
    val Settings: ImageVector by lazy { fromPath("M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.65 1.65 0 0 0 4.6 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.6a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z", filled = false, strokeWidth = 1.7f) }
    val Trash: ImageVector by lazy { fromPath("M4 7h16M9.5 7V4.5h5V7M6.5 7l1 13h9l1-13M10 11v5M14 11v5", filled = false, strokeWidth = 2.0f) }
    val Wifi: ImageVector by lazy { fromPath("M3 9a13 13 0 0 1 18 0M6.5 12.5a8.5 8.5 0 0 1 11 0M10 16a3.5 3.5 0 0 1 4 0M12 19.5h.01", filled = false, strokeWidth = 2.0f) }
    val Copy: ImageVector by lazy { fromPath("M9 9h10v10H9zM5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1", filled = false, strokeWidth = 2.0f) }
    val Edit: ImageVector by lazy { fromPath("M4 20h4l10.5-10.5a2.1 2.1 0 0 0-3-3L5 17v3zM13.5 6.5l4 4", filled = false, strokeWidth = 2.0f) }
    val Camera: ImageVector by lazy { fromPath("M4 8.5A2 2 0 0 1 6 6.5h2l1.5-2h5l1.5 2h2a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM12 16a3.2 3.2 0 1 0 0-6.4 3.2 3.2 0 0 0 0 6.4z", filled = false, strokeWidth = 1.9f) }
    val Key: ImageVector by lazy { fromPath("M14.5 10.5a4.5 4.5 0 1 0-3.1 4.3L14 17.5h2.5V20H19v-2.5l-4.5-4.5zM9.5 8.5h.01", filled = false, strokeWidth = 2.0f) }
    val Logout: ImageVector by lazy { fromPath("M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4M10 17l5-5-5-5M15 12H3", filled = false, strokeWidth = 2.0f) }
    val Speed: ImageVector by lazy { fromPath("M4.5 17a8.5 8.5 0 1 1 15 0M12 13l4-4M12 15a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3z", filled = false, strokeWidth = 2.0f) }
    val Audio: ImageVector by lazy { fromPath("M5 9v6h4l5 4V5L9 9H5zM17.5 8.5a5 5 0 0 1 0 7M19.8 6a8.5 8.5 0 0 1 0 12", filled = false, strokeWidth = 2.0f) }
    val Quality: ImageVector by lazy { fromPath("M3.5 6.5a2 2 0 0 1 2-2h13a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2zM7 9.5v5M10.5 9.5v5M7 12h3.5M14 9.5h1.5a2.5 2.5 0 0 1 0 5H14z", filled = false, strokeWidth = 1.8f) }
    val Star: ImageVector by lazy { fromPath("M12 3.5l2.7 5.5 6.1.9-4.4 4.3 1 6.1L12 17.4 6.6 20.3l1-6.1-4.4-4.3 6.1-.9z", filled = true, strokeWidth = 1.6f) }
    val StarOutline: ImageVector by lazy { fromPath("M12 3.5l2.7 5.5 6.1.9-4.4 4.3 1 6.1L12 17.4 6.6 20.3l1-6.1-4.4-4.3 6.1-.9z", filled = false, strokeWidth = 1.9f) }
    val Film: ImageVector by lazy { fromPath("M4 5h16v14H4zM8 5v14M16 5v14M4 9.5h4M4 14.5h4M16 9.5h4M16 14.5h4", filled = false, strokeWidth = 1.9f) }
    val TvSeries: ImageVector by lazy { fromPath("M4 7h16a1.5 1.5 0 0 1 1.5 1.5v9A1.5 1.5 0 0 1 20 19H4a1.5 1.5 0 0 1-1.5-1.5v-9A1.5 1.5 0 0 1 4 7zM8.5 3.5L12 7l3.5-3.5", filled = false, strokeWidth = 1.9f) }
    val Warning: ImageVector by lazy { fromPath("M12 4L3 20h18L12 4zM12 10v4.5M12 17.5h.01", filled = false, strokeWidth = 2.0f) }
    val Send: ImageVector by lazy { fromPath("M21 4L3 11.5l7 2.5 2.5 7L21 4zM10 14l5-5", filled = false, strokeWidth = 2.0f) }
    val Refresh: ImageVector by lazy { fromPath("M20 12a8 8 0 1 1-2.3-5.7L20 8.5M20 4v4.5h-4.5", filled = false, strokeWidth = 2.0f) }
}
