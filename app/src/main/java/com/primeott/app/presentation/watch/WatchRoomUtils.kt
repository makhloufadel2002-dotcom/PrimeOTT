package com.primeott.app.presentation.watch

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import android.widget.ImageView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.max

object WatchRoomUtils {
    val posterBitmapCache = object : LruCache<String, android.graphics.Bitmap>(60) {}

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun dpF(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density

    fun makeRoundedBg(
        context: Context,
        fillColor: Int,
        radiusDp: Float,
        strokeColor: Int? = null,
        strokeWidthDp: Float = 1f
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(context, radiusDp)
            setColor(fillColor)
            if (strokeColor != null) {
                setStroke(max(1, dpF(context, strokeWidthDp).toInt()), strokeColor)
            }
        }
    }

    fun formatTimeMs(ms: Long): String {
        val totalSecs = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSecs / 3600
        val mins = (totalSecs % 3600) / 60
        val secs = totalSecs % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun loadPosterIntoImageView(context: Context, httpClient: OkHttpClient, scope: CoroutineScope, url: String, imageView: ImageView) {
        imageView.tag = url
        if (url.isBlank()) {
            imageView.setImageDrawable(null)
            imageView.setBackgroundColor(Color.parseColor("#1D2230"))
            return
        }
        val cached = posterBitmapCache.get(url)
        if (cached != null) {
            imageView.setImageBitmap(cached)
            return
        }
        imageView.setImageDrawable(null)
        imageView.setBackgroundColor(Color.parseColor("#1D2230"))
        scope.launch(Dispatchers.IO) {
            try {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes()
                        if (bytes != null) {
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) {
                                posterBitmapCache.put(url, bmp)
                                withContext(Dispatchers.Main) {
                                    if (imageView.tag == url) {
                                        imageView.setImageBitmap(bmp)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }

    fun sha256(input: String): String =
        MessageDigest.getInstance("SHA-256").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }

    fun isGuestUser(context: Context): Boolean {
        val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        val isGuestFlag = prefs.getBoolean("is_guest", false)
        val email = prefs.getString("current_account_email", "") ?: ""
        return isGuestFlag || email.equals("guest@royaltv.local", ignoreCase = true)
    }

    fun openLoginFromGuestGate(context: Context) {
        val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("session_active", false)
            .putBoolean("is_guest", false)
            .apply()
        val intent = android.content.Intent(context, com.primeott.app.presentation.auth.LoginActivity::class.java).apply {
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        context.startActivity(intent)
    }

    fun cleanAssAndHtmlTags(raw: String): String {
        return raw
            .replace(Regex("""\{[^}]*\}"""), "")
            .replace(Regex("""[0-9a-zA-Z]*&H[0-9A-Fa-f]+&\\?[a-zA-Z0-9\\&]*\}?"""), "")
            .replace(Regex("""<[^>]*>"""), "")
            .replace("\\N", "\n")
            .replace("\\n", "\n")
            .trim()
    }

    /**
     * Translates auto-generated default Watch Together room names (e.g. "غرفة عادل", "Salon de Adel", "Adel's Room")
     * into the current viewer's selected app language (AR / FR / EN) so Arabic host rooms never appear in Arabic
     * to French/English users (and vice-versa).
     */
    fun localizeRoomName(context: Context, rawName: String?, fallbackHostName: String = ""): String {
        val clean = rawName?.trim().orEmpty()
        val host = fallbackHostName.trim()
        if (clean.isBlank()) {
            return if (host.isNotBlank()) {
                context.getString(com.primeott.app.R.string.wt_default_room_name, host)
            } else {
                ""
            }
        }
        val patterns = listOf(
            Regex("""^غرفة\s+مشاهدة\s+(.+)$"""),
            Regex("""^غرفة\s+(.+)$"""),
            Regex("""^Salon\s+de\s+(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^Salle\s+de\s+(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(.+?)'s\s+Room$""", RegexOption.IGNORE_CASE),
            Regex("""^(.+?)’s\s+Room$""", RegexOption.IGNORE_CASE),
            Regex("""^Watch\s+Room\s*[-–:]\s*(.+)$""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val m = regex.matchEntire(clean)
            if (m != null) {
                val owner = m.groupValues[1].trim().ifBlank { host }
                if (owner.isNotBlank()) {
                    return context.getString(com.primeott.app.R.string.wt_default_room_name, owner)
                }
            }
        }
        // If room name is still pure Arabic generic text and viewer is non-Arabic, gracefully localize using host name
        val appLang = com.primeott.app.data.remote.SessionManager.getLanguage(context)
        if (appLang != "ar" && clean.any { it in '\u0600'..'\u06FF' } && host.isNotBlank() && !host.any { it in '\u0600'..'\u06FF' }) {
            if (clean.contains("غرفة") || clean.contains("مشاهدة") || clean.contains("سهرة")) {
                return context.getString(com.primeott.app.R.string.wt_default_room_name, host)
            }
        }
        return clean
    }

    /**
     * Translates default placeholder media titles (e.g. "اختر فيلماً أو قناة...", "Choisissez un film...",
     * "Choose a movie or channel...") into the viewer's current app language.
     */
    fun localizeContentTitle(context: Context, rawTitle: String?): String {
        val clean = rawTitle?.trim().orEmpty()
        if (clean.isBlank()) {
            return context.getString(com.primeott.app.R.string.wt_choose_media_prompt)
        }
        val lower = clean.lowercase(Locale.US)
        val isPlaceholder =
            clean.startsWith("اختر فيلم") ||
                clean.startsWith("اختر قناة") ||
                clean.startsWith("في انتظار اختيار") ||
                clean.startsWith("لا يوجد محتوى") ||
                lower.startsWith("choisissez un film") ||
                lower.startsWith("en attente de") ||
                lower.startsWith("aucun contenu") ||
                lower.startsWith("choose a movie") ||
                lower.startsWith("waiting for") ||
                lower.startsWith("select a movie") ||
                lower == "watch room" ||
                lower == "live"
        return if (isPlaceholder) {
            context.getString(com.primeott.app.R.string.wt_choose_media_prompt)
        } else {
            clean
        }
    }
}