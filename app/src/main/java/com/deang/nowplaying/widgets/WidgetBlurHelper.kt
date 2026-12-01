package com.deang.nowplaying.widgets

import android.content.Context
import android.util.Log
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.kieronquinn.app.ambientmusicmod.R

/**
 * Applies native Samsung One UI real-time GPU wallpaper blur to Home Screen widgets via
 * `RemoteViews.semSetBlurInfo(viewId, SemBlurInfo)` (available on One UI 6/7/8/9).
 * Falls back gracefully to the translucent frosted glass drawable on non-Samsung launchers.
 */
object WidgetBlurHelper {

    private const val TAG = "WidgetBlurHelper"
    private const val BLUR_MODE_WINDOW = 0
    private const val BLUR_RADIUS = 120

    fun applyHomeWidgetBlur(
        context: Context,
        remoteViews: RemoteViews,
        viewId: Int = android.R.id.background,
        cornerRadiusDp: Float = 26f
    ) {
        try {
            val semBlurInfoClass = Class.forName("android.view.SemBlurInfo")
            val builderClass = Class.forName("android.view.SemBlurInfo\$Builder")
            val builder = builderClass.getConstructor(Int::class.javaPrimitiveType)
                .newInstance(BLUR_MODE_WINDOW)

            val tintColor = ContextCompat.getColor(context, R.color.oneui_widget_blur_bg)
            val cornerPx = cornerRadiusDp * context.resources.displayMetrics.density

            builderClass.getMethod("setRadius", Int::class.javaPrimitiveType)
                .invoke(builder, BLUR_RADIUS)
            builderClass.getMethod("setBackgroundColor", Int::class.javaPrimitiveType)
                .invoke(builder, tintColor)
            builderClass.getMethod("setBackgroundCornerRadius", Float::class.javaPrimitiveType)
                .invoke(builder, cornerPx)

            val blurInfo = builderClass.getMethod("build").invoke(builder) ?: return
            RemoteViews::class.java
                .getMethod("semSetBlurInfo", Int::class.javaPrimitiveType, semBlurInfoClass)
                .invoke(remoteViews, viewId, blurInfo)
        } catch (t: Throwable) {
            Log.d(TAG, "semSetBlurInfo unavailable, using frosted fallback: ${t.message}")
        }
    }
}
