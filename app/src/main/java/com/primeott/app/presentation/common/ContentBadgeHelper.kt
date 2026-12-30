package com.primeott.app.presentation.common

import android.content.Context
import com.primeott.app.core.AppConfig
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.MovieFullDetails
import com.primeott.app.domain.model.VodItem
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Deterministic TMDB-driven New Content Badges & Watch Progress formatting (v4.0.5 — Items 6, 11, 12, 32).
 * Never displays badges randomly — only when real TMDB release/air dates qualify.
 */
object ContentBadgeHelper {

    data class NewBadgeInfo(
        val label: String,
        val isAccentRed: Boolean = false
    )

    private fun daysSinceIso(isoDate: String): Long? {
        val clean = isoDate.trim()
        if (clean.length < 10) return null
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = fmt.parse(clean.take(10)) ?: return null
            val today = fmt.parse(AppConfig.todayIso()) ?: return null
            TimeUnit.MILLISECONDS.toDays(today.time - parsed.time)
        }.getOrNull()
    }

    /**
     * Resolves New Movie / New Series / New Season Available / New Episode strictly from TMDB dates.
     */
    fun resolveDetailNewBadge(context: Context, vod: VodItem, details: MovieFullDetails?): NewBadgeInfo? {
        val lang = SessionManager.getLanguage(context)
        val releaseIso = details?.releaseDateIso?.ifBlank { vod.releaseDateIso } ?: vod.releaseDateIso
        val daysRelease = daysSinceIso(releaseIso)

        if (vod.isSeries) {
            if (daysRelease != null && daysRelease in 0..60) {
                val label = when (lang) {
                    "ar" -> "مسلسل جديد"
                    "fr" -> "Nouvelle série"
                    else -> "New Series"
                }
                return NewBadgeInfo(label, isAccentRed = false)
            }
            val latestSeasonDays = daysSinceIso(details?.latestSeasonAirDateIso.orEmpty())
            if ((details?.numberOfSeasons ?: 1) >= 2 && latestSeasonDays != null && latestSeasonDays in 0..45) {
                val label = when (lang) {
                    "ar" -> "موسم جديد متاح"
                    "fr" -> "Nouvelle saison"
                    else -> "New Season Available"
                }
                return NewBadgeInfo(label, isAccentRed = false)
            }
            val lastAirDays = daysSinceIso(details?.lastAirDateIso.orEmpty())
            if (lastAirDays != null && lastAirDays in 0..21) {
                val label = when (lang) {
                    "ar" -> "حلقة جديدة"
                    "fr" -> "Nouvel épisode"
                    else -> "New Episode"
                }
                return NewBadgeInfo(label, isAccentRed = true)
            }
        } else {
            if (daysRelease != null && daysRelease in 0..45) {
                val label = when (lang) {
                    "ar" -> "فيلم جديد"
                    "fr" -> "Nouveau film"
                    else -> "New Movie"
                }
                return NewBadgeInfo(label, isAccentRed = false)
            }
        }
        return null
    }

    /**
     * Compact New Movie / New Series badge for Home cards strictly from VodItem.releaseDateIso.
     */
    fun resolveCardNewBadge(context: Context, vod: VodItem): String? {
        val days = daysSinceIso(vod.releaseDateIso) ?: return null
        val lang = SessionManager.getLanguage(context)
        return if (vod.isSeries) {
            if (days in 0..60) {
                when (lang) {
                    "ar" -> "مسلسل جديد"
                    "fr" -> "Nouvelle série"
                    else -> "New Series"
                }
            } else null
        } else {
            if (days in 0..45) {
                when (lang) {
                    "ar" -> "فيلم جديد"
                    "fr" -> "Nouveau film"
                    else -> "New Movie"
                }
            } else null
        }
    }

    /**
     * Formats remaining watch time cleanly (e.g. "43m remaining" / "1h 12m left" / "متبقي 43 د").
     */
    fun formatRemainingTime(context: Context, positionMs: Long, durationMs: Long): String {
        if (durationMs <= 0L || positionMs <= 0L) return ""
        val remMs = (durationMs - positionMs).coerceAtLeast(0L)
        val totalMins = (remMs / 60_000L).toInt().coerceAtLeast(1)
        val hours = totalMins / 60
        val mins = totalMins % 60
        val lang = SessionManager.getLanguage(context)
        return when (lang) {
            "ar" -> if (hours > 0) "متبقي ${hours} س ${mins} د" else "متبقي ${mins} د"
            "fr" -> if (hours > 0) "${hours}h ${mins}m restantes" else "${mins}m restantes"
            else -> if (hours > 0) "${hours}h ${mins}m remaining" else "${mins}m remaining"
        }
    }

    fun formatAirDateReadable(isoDate: String): String {
        val clean = isoDate.trim()
        if (clean.length < 10) return ""
        return runCatching {
            val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
            val d = inFmt.parse(clean.take(10)) ?: return clean
            outFmt.format(d)
        }.getOrDefault(clean)
    }
}
