package com.deang.nowplaying.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.ui.activities.RecognitionModalActivity

/**
 * Native Samsung One UI Lock Screen widgets (1x1 and 2x1), registered with
 * `samsung.appwidget.monotone.info` so they appear directly in Samsung's native
 * Lock Screen widget picker (not just LockStar).
 */
class LockScreenWidget1x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.update1x1(context, appWidgetManager, appWidgetIds)
    }
}

class LockScreenWidget2x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.update2x1(context, appWidgetManager, appWidgetIds, lastTrackText)
    }

    companion object {
        @Volatile
        internal var lastTrackText: String? = null
    }
}

object LockScreenWidgetUpdater {

    private fun recognitionPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, RecognitionModalActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            901,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun update1x1(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val views = RemoteViews(context.packageName, R.layout.widget_lock_1).apply {
            setOnClickPendingIntent(R.id.lock_widget_root, recognitionPendingIntent(context))
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun update2x1(context: Context, manager: AppWidgetManager, ids: IntArray, trackText: String?) {
        if (ids.isEmpty()) return
        val label = trackText?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name)
        val views = RemoteViews(context.packageName, R.layout.widget_lock_2).apply {
            setTextViewText(R.id.lock_widget_text, label)
            setOnClickPendingIntent(R.id.lock_widget_root, recognitionPendingIntent(context))
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun updateAll(context: Context, trackText: String?) {
        LockScreenWidget2x1.lastTrackText = trackText
        val manager = AppWidgetManager.getInstance(context)
        val ids1 = manager.getAppWidgetIds(ComponentName(context, LockScreenWidget1x1::class.java))
        val ids2 = manager.getAppWidgetIds(ComponentName(context, LockScreenWidget2x1::class.java))
        update1x1(context, manager, ids1)
        update2x1(context, manager, ids2, trackText)
    }
}
