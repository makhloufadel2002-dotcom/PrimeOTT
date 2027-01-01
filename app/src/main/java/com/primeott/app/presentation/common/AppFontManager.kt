package com.primeott.app.presentation.common

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.FontRes
import androidx.core.content.res.ResourcesCompat
import com.primeott.app.R
import java.util.concurrent.ConcurrentHashMap

/**
 * Unified Typography Engine (Roboto Medium / Bold) applied uniformly across every Activity,
 * Fragment, Dialog, Popup, BottomSheet, Menu, and Settings view in the app.
 */
object AppFontManager {

    const val TAG_KEEP_CUSTOM_FONT = "reyzo_keep_custom_font"

    private val typefaceCache = ConcurrentHashMap<Int, Typeface>()
    private val attachedDecorViews = java.util.WeakHashMap<View, Boolean>()

    fun getTypefaceByRes(context: Context, @FontRes resId: Int): Typeface {
        typefaceCache[resId]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context.applicationContext, resId) }.getOrNull()
            ?: Typeface.DEFAULT
        typefaceCache[resId] = loaded
        return loaded
    }

    fun getRegular(context: Context): Typeface =
        getTypefaceByRes(context, R.font.ibm_plex_arabic_regular)

    fun getBold(context: Context): Typeface =
        getTypefaceByRes(context, R.font.ibm_plex_arabic_bold)

    fun getBoldItalic(context: Context): Typeface =
        getTypefaceByRes(context, R.font.ibm_plex_arabic_bold)

    fun getNumbers(context: Context): Typeface =
        getTypefaceByRes(context, R.font.roboto_medium_numbers)

    fun getDisplayName(context: Context): String = "IBM Plex Arabic"

    fun applyToDialog(dialog: Dialog?, context: Context) {
        val decor = dialog?.window?.decorView ?: return
        applyToViewTree(decor, context)
    }

    fun applyToViewTree(root: View?, context: Context) {
        if (root == null) return
        val reg = getRegular(context)
        val bold = getBold(context)
        val boldItalic = getBoldItalic(context)
        val brandDisplay = runCatching {
            getTypefaceByRes(context, R.font.reyzo_brand_display)
        }.getOrNull()
        val displayNumeral = runCatching {
            getTypefaceByRes(context, R.font.reyzo_display_numeral)
        }.getOrNull()
        val numbersTf = runCatching {
            getTypefaceByRes(context, R.font.roboto_medium_numbers)
        }.getOrNull()
        applyRecursive(root, reg, bold, boldItalic, brandDisplay, displayNumeral, numbersTf)
    }

    private fun applyRecursive(
        view: View,
        reg: Typeface,
        bold: Typeface,
        boldItalic: Typeface,
        brandDisplay: Typeface?,
        displayNumeral: Typeface?,
        numbersTf: Typeface?
    ) {
        if (view.tag == TAG_KEEP_CUSTOM_FONT) return
        if (view is TextView) {
            val currentTf = view.typeface
            val isPreserved = currentTf === bold ||
                currentTf === boldItalic ||
                (brandDisplay != null && currentTf === brandDisplay) ||
                (displayNumeral != null && currentTf === displayNumeral) ||
                (numbersTf != null && currentTf === numbersTf)
            if (!isPreserved) {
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
                applyRecursive(view.getChildAt(i), reg, bold, boldItalic, brandDisplay, displayNumeral, numbersTf)
            }
        }
    }

    fun installOnApplication(app: Application) {
        CineMaxColors.loadFromPrefs(app)
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                val decor = activity.window?.decorView ?: return
                decor.post { applyToViewTree(decor, activity) }
            }

            override fun onActivityStarted(activity: Activity) {
                val decor = activity.window?.decorView ?: return
                applyToViewTree(decor, activity)
            }

            override fun onActivityResumed(activity: Activity) {
                val decor = activity.window?.decorView ?: return
                applyToViewTree(decor, activity)
                if (!attachedDecorViews.containsKey(decor)) {
                    attachedDecorViews[decor] = true
                    decor.viewTreeObserver.addOnGlobalLayoutListener {
                        if (!activity.isDestroyed && !activity.isFinishing) {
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
}
