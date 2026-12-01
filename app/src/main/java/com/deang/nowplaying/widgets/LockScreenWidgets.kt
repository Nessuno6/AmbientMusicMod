package com.deang.nowplaying.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.kieronquinn.app.ambientmusicmod.BuildConfig
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.service.AmbientMusicModForegroundService
import com.kieronquinn.app.ambientmusicmod.ui.activities.MainActivity

/**
 * Native Samsung One UI Lock Screen widgets (1x1 and 2x1), registered with
 * `samsung.appwidget.monotone.info` so they appear directly in Samsung's native
 * Lock Screen widget picker (not just LockStar).
 *
 * Tap behaviour:
 *  - When NO song is currently recognised: silently triggers background recognition (no app opens).
 *  - When a song IS already recognised: opens the app.
 */
class LockScreenWidget1x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.update1x1(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenWidgetUpdater.ACTION_LOCK_WIDGET_TAP) {
            LockScreenWidgetUpdater.handleTap(context)
        }
    }
}

class LockScreenWidget2x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.update2x1(context, appWidgetManager, appWidgetIds, lastDisplayText)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenWidgetUpdater.ACTION_LOCK_WIDGET_TAP) {
            LockScreenWidgetUpdater.handleTap(context)
        }
    }

    companion object {
        @Volatile
        internal var hasRecognisedSong: Boolean = false

        @Volatile
        internal var lastDisplayText: String? = null
    }
}

object LockScreenWidgetUpdater {

    const val ACTION_LOCK_WIDGET_TAP = "${BuildConfig.APPLICATION_ID}.action.LOCK_WIDGET_TAP"

    private fun tapPendingIntent(context: Context, receiverClass: Class<*>, requestCode: Int): PendingIntent {
        val intent = Intent(context, receiverClass).apply {
            action = ACTION_LOCK_WIDGET_TAP
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun handleTap(context: Context) {
        if (LockScreenWidget2x1.hasRecognisedSong) {
            val openApp = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            try {
                context.startActivity(openApp)
            } catch (_: Throwable) {}
        } else {
            updateListening(context)
            AmbientMusicModForegroundService.start(context, restart = false)
            AmbientMusicModForegroundService.sendImmediateTrigger()
        }
    }

    fun update1x1(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val views = RemoteViews(context.packageName, R.layout.widget_lock_1).apply {
            setOnClickPendingIntent(
                R.id.lock_widget_root,
                tapPendingIntent(context, LockScreenWidget1x1::class.java, 911)
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun update2x1(context: Context, manager: AppWidgetManager, ids: IntArray, displayText: String?) {
        if (ids.isEmpty()) return
        val label = displayText?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name)
        val views = RemoteViews(context.packageName, R.layout.widget_lock_2).apply {
            setTextViewText(R.id.lock_widget_text, label)
            setOnClickPendingIntent(
                R.id.lock_widget_root,
                tapPendingIntent(context, LockScreenWidget2x1::class.java, 912)
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun updateListening(context: Context) {
        LockScreenWidget2x1.hasRecognisedSong = false
        LockScreenWidget2x1.lastDisplayText = "Listening…"
        refreshAll(context, "Listening…")
    }

    fun updateAll(context: Context, trackText: String?) {
        LockScreenWidget2x1.hasRecognisedSong = !trackText.isNullOrBlank()
        LockScreenWidget2x1.lastDisplayText = trackText
        refreshAll(context, trackText)
    }

    private fun refreshAll(context: Context, displayText: String?) {
        val manager = AppWidgetManager.getInstance(context)
        val ids1 = manager.getAppWidgetIds(ComponentName(context, LockScreenWidget1x1::class.java))
        val ids2 = manager.getAppWidgetIds(ComponentName(context, LockScreenWidget2x1::class.java))
        update1x1(context, manager, ids1)
        update2x1(context, manager, ids2, displayText)
    }
}
