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
 * مدير الخط الموحّد لتطبيق REYZO TV — يعتمد خط Roboto Medium الموحّد (مع أرقام roboto_medium_numbers)
 * ويطبّقه تلقائياً على جميع الشاشات، النوافذ المنبثقة (Popups)، القوائم والإعدادات بتناسق كامل.
 */
object AppFontManager {

    const val TAG_KEEP_CUSTOM_FONT = "reyzo_keep_custom_font"
    const val FONT_ROBOTO_MEDIUM = "roboto_medium"

    private val typefaceCache = ConcurrentHashMap<Int, Typeface>()
    private val attachedDecorViews = java.util.WeakHashMap<View, Boolean>()

    fun getSelectedFontId(context: Context): String = FONT_ROBOTO_MEDIUM

    fun getDisplayName(context: Context): String = "Roboto Medium"

    fun getTypefaceByRes(context: Context, @FontRes resId: Int): Typeface {
        typefaceCache[resId]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context.applicationContext, resId) }.getOrNull()
            ?: Typeface.DEFAULT
        typefaceCache[resId] = loaded
        return loaded
    }

    fun getRegular(context: Context): Typeface =
        getTypefaceByRes(context, R.font.product_sans_egular)

    fun getBold(context: Context): Typeface =
        getTypefaceByRes(context, R.font.product_sans_bold)

    fun getNumbers(context: Context): Typeface =
        getTypefaceByRes(context, R.font.roboto_medium_numbers)

    fun applyToDialog(dialog: Dialog?) {
        val win = dialog?.window ?: return
        val decor = win.decorView ?: return
        applyToViewTree(decor, dialog.context)
    }

    fun applyToViewTree(root: View?, context: Context) {
        if (root == null) return
        val reg = getRegular(context)
        val bold = getBold(context)
        val displayNumeral = runCatching {
            getTypefaceByRes(context, R.font.reyzo_display_numeral)
        }.getOrNull()
        val numbersTf = runCatching {
            getTypefaceByRes(context, R.font.roboto_medium_numbers)
        }.getOrNull()
        applyRecursive(root, reg, bold, displayNumeral, numbersTf)
    }

    private fun applyRecursive(
        view: View,
        reg: Typeface,
        bold: Typeface,
        displayNumeral: Typeface?,
        numbersTf: Typeface?
    ) {
        if (view.tag == TAG_KEEP_CUSTOM_FONT) return
        if (view is TextView) {
            val currentTf = view.typeface
            if (currentTf !== displayNumeral && currentTf !== numbersTf && currentTf !== reg && currentTf !== bold) {
                val isBold = currentTf?.isBold == true ||
                    (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P &&
                        (currentTf?.weight ?: 400) >= 600)
                view.typeface = if (isBold) bold else reg
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applyRecursive(view.getChildAt(i), reg, bold, displayNumeral, numbersTf)
            }
        }
    }

    fun installOnApplication(app: Application) {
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
