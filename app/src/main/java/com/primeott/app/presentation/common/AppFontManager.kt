package com.primeott.app.presentation.common

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.FontRes
import androidx.core.content.res.ResourcesCompat
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import java.util.concurrent.ConcurrentHashMap

/**
 * مدير خطوط REYZO TV — يوفر 5 خطوط مختارة بعناية (عربي + لاتيني) قابلة للتبديل الفوري
 * من الإعدادات وتُطبّق تلقائياً على جميع الشاشات والواجهات بدون التأثير على أرقام Top 10 الخاصة.
 */
object AppFontManager {

    private const val PREFS_NAME = "reyzo_font_prefs"
    private const val KEY_FONT_ID = "selected_app_font_id"
    const val TAG_KEEP_CUSTOM_FONT = "reyzo_keep_custom_font"

    const val FONT_EL_MESSIRI = "el_messiri"
    const val FONT_ALEXANDRIA = "alexandria"
    const val FONT_IBM_PLEX = "ibm_plex"
    const val FONT_TAJAWAL = "tajawal"
    const val FONT_CLASSIC = "classic"

    data class FontOption(
        val id: String,
        val displayName: String,
        val subtitleAr: String,
        val subtitleFr: String,
        val subtitleEn: String,
        @FontRes val regularRes: Int,
        @FontRes val boldRes: Int
    ) {
        fun subtitleFor(lang: String): String = when (lang) {
            "ar" -> subtitleAr
            "fr" -> subtitleFr
            else -> subtitleEn
        }
    }

    val allFonts: List<FontOption> = listOf(
        FontOption(
            id = FONT_EL_MESSIRI,
            displayName = "El Messiri",
            subtitleAr = "فني فاخر وراقي (الافتراضي الحالي)",
            subtitleFr = "Artistique & raffiné (Par défaut)",
            subtitleEn = "Artistic & refined (Current Default)",
            regularRes = R.font.product_sans_egular,
            boldRes = R.font.product_sans_bold
        ),
        FontOption(
            id = FONT_ALEXANDRIA,
            displayName = "Alexandria",
            subtitleAr = "هندسي عصري ونظيف جداً",
            subtitleFr = "Géométrique moderne et net",
            subtitleEn = "Modern geometric & ultra-clean",
            regularRes = R.font.font_alexandria_regular,
            boldRes = R.font.font_alexandria_bold
        ),
        FontOption(
            id = FONT_IBM_PLEX,
            displayName = "IBM Plex Arabic",
            subtitleAr = "احترافي فائق الوضوح بأسلوب Netflix",
            subtitleFr = "Pro ultra-lisible style cinéma",
            subtitleEn = "Crisp flagship cinema legibility",
            regularRes = R.font.font_ibm_regular,
            boldRes = R.font.font_ibm_bold
        ),
        FontOption(
            id = FONT_TAJAWAL,
            displayName = "Tajawal",
            subtitleAr = "ناعم وأنيق بأسلوب Apple TV",
            subtitleFr = "Doux et élégant style Apple TV",
            subtitleEn = "Smooth & elegant Apple TV feel",
            regularRes = R.font.font_tajawal_regular,
            boldRes = R.font.font_tajawal_bold
        ),
        FontOption(
            id = FONT_CLASSIC,
            displayName = "Product Sans",
            subtitleAr = "كلاسيكي خفيف وبسيط",
            subtitleFr = "Classique léger et minimaliste",
            subtitleEn = "Classic light & minimalist",
            regularRes = R.font.font_classic_regular,
            boldRes = R.font.font_classic_bold
        )
    )

    private val typefaceCache = ConcurrentHashMap<Int, Typeface>()
    private val attachedDecorViews = java.util.WeakHashMap<View, Boolean>()

    fun getSelectedFontId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_FONT_ID, FONT_EL_MESSIRI).orEmpty()
        return if (allFonts.any { it.id == saved }) saved else FONT_EL_MESSIRI
    }

    fun getSelectedOption(context: Context): FontOption {
        val id = getSelectedFontId(context)
        return allFonts.firstOrNull { it.id == id } ?: allFonts.first()
    }

    fun setSelectedFontId(context: Context, fontId: String) {
        val valid = allFonts.firstOrNull { it.id == fontId }?.id ?: FONT_EL_MESSIRI
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FONT_ID, valid)
            .apply()
    }

    fun getTypefaceByRes(context: Context, @FontRes resId: Int): Typeface {
        typefaceCache[resId]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context.applicationContext, resId) }.getOrNull()
            ?: Typeface.DEFAULT
        typefaceCache[resId] = loaded
        return loaded
    }

    fun getRegular(context: Context): Typeface =
        getTypefaceByRes(context, getSelectedOption(context).regularRes)

    fun getBold(context: Context): Typeface =
        getTypefaceByRes(context, getSelectedOption(context).boldRes)

    fun getDisplayName(context: Context): String = getSelectedOption(context).displayName

    fun isDefaultFontActive(context: Context): Boolean = getSelectedFontId(context) == FONT_EL_MESSIRI

    fun applyToViewTree(root: View?, context: Context) {
        if (root == null) return
        val reg = getRegular(context)
        val bold = getBold(context)
        val displayNumeral = runCatching {
            getTypefaceByRes(context, R.font.reyzo_display_numeral)
        }.getOrNull()
        applyRecursive(root, reg, bold, displayNumeral)
    }

    private fun applyRecursive(
        view: View,
        reg: Typeface,
        bold: Typeface,
        displayNumeral: Typeface?
    ) {
        if (view.tag == TAG_KEEP_CUSTOM_FONT) return
        if (view is TextView) {
            val currentTf = view.typeface
            if (displayNumeral == null || currentTf !== displayNumeral) {
                val isBold = currentTf?.isBold == true ||
                    (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P &&
                        (currentTf?.weight ?: 400) >= 600)
                val target = if (isBold) bold else reg
                if (view.typeface !== target) {
                    view.typeface = target
                }
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applyRecursive(view.getChildAt(i), reg, bold, displayNumeral)
            }
        }
    }

    fun installOnApplication(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                val decor = activity.window?.decorView ?: return
                decor.post {
                    if (!isDefaultFontActive(activity)) {
                        applyToViewTree(decor, activity)
                    }
                }
            }

            override fun onActivityStarted(activity: Activity) {
                val decor = activity.window?.decorView ?: return
                if (!isDefaultFontActive(activity)) {
                    applyToViewTree(decor, activity)
                }
            }

            override fun onActivityResumed(activity: Activity) {
                val decor = activity.window?.decorView ?: return
                if (!isDefaultFontActive(activity)) {
                    applyToViewTree(decor, activity)
                }
                if (!attachedDecorViews.containsKey(decor)) {
                    attachedDecorViews[decor] = true
                    decor.viewTreeObserver.addOnGlobalLayoutListener {
                        if (!activity.isDestroyed && !activity.isFinishing && !isDefaultFontActive(activity)) {
                            applyToViewTree(decor, activity)
                        }
                    }
                }
            }

            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {
                activity.window?.decorView?.let { attachedDecorViews.remove(it) }
            }
        })
    }

    fun previewSentence(context: Context): String = when (SessionManager.getLanguage(context)) {
        "ar" -> "REYZO TV • تجربة سينمائية فاخرة"
        "fr" -> "REYZO TV • Cinéma sans limites"
        else -> "REYZO TV • Luxury Cinema Experience"
    }
}
