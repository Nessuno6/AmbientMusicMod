package com.deang.nowplaying.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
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
 *  - When NO song is currently recognised: shows live animated audio waveform + "Listening…"
 *    and silently triggers background recognition (no app opens).
 *  - When a song IS already recognised: opens the app.
 */
class LockScreenWidget1x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.update1x1(
            context,
            appWidgetManager,
            appWidgetIds,
            LockScreenWidget2x1.isListening
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenWidgetUpdater.ACTION_LOCK_WIDGET_TAP) {
            LockScreenWidgetUpdater.handleTap(context, fromSingleIcon = true)
        }
    }
}

class LockScreenWidget2x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.update2x1(
            context,
            appWidgetManager,
            appWidgetIds,
            lastDisplayText,
            isListening
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenWidgetUpdater.ACTION_LOCK_WIDGET_TAP) {
            LockScreenWidgetUpdater.handleTap(context, fromSingleIcon = false)
        }
    }

    companion object {
        @Volatile
        internal var hasRecognisedSong: Boolean = false

        @Volatile
        internal var isListening: Boolean = false

        @Volatile
        internal var notifyOnNextRecognition: Boolean = false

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

    fun handleTap(context: Context, fromSingleIcon: Boolean = false) {
        if (!fromSingleIcon && LockScreenWidget2x1.hasRecognisedSong) {
            val openApp = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            try {
                context.startActivity(openApp)
            } catch (_: Throwable) {}
        } else {
            if (fromSingleIcon) {
                LockScreenWidget2x1.notifyOnNextRecognition = true
            }
            updateListening(context)
            AmbientMusicModForegroundService.start(context, restart = false)
            AmbientMusicModForegroundService.sendImmediateTrigger()
        }
    }

    fun consumePendingNotification(): Boolean {
        val pending = LockScreenWidget2x1.notifyOnNextRecognition
        LockScreenWidget2x1.notifyOnNextRecognition = false
        return pending
    }

    fun update1x1(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        listening: Boolean = false
    ) {
        if (ids.isEmpty()) return
        val views = RemoteViews(context.packageName, R.layout.widget_lock_1).apply {
            setViewVisibility(R.id.lock_widget_icon, if (listening) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.lock_widget_listening, if (listening) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(
                R.id.lock_widget_root,
                tapPendingIntent(context, LockScreenWidget1x1::class.java, 911)
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun update2x1(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        displayText: String?,
        listening: Boolean = false
    ) {
        if (ids.isEmpty()) return
        val label = displayText?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name)
        val views = RemoteViews(context.packageName, R.layout.widget_lock_2).apply {
            setViewVisibility(R.id.lock_widget_icon, if (listening) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.lock_widget_listening, if (listening) View.VISIBLE else View.GONE)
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
        LockScreenWidget2x1.isListening = true
        LockScreenWidget2x1.lastDisplayText = "Listening…"
        refreshAll(context, "Listening…", listening = true)
    }

    fun updateAll(context: Context, trackText: String?) {
        LockScreenWidget2x1.hasRecognisedSong = !trackText.isNullOrBlank()
        LockScreenWidget2x1.isListening = false
        LockScreenWidget2x1.lastDisplayText = trackText
        refreshAll(context, trackText, listening = false)
    }

    private fun refreshAll(context: Context, displayText: String?, listening: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        val ids1 = manager.getAppWidgetIds(ComponentName(context, LockScreenWidget1x1::class.java))
        val ids2 = manager.getAppWidgetIds(ComponentName(context, LockScreenWidget2x1::class.java))
        update1x1(context, manager, ids1, listening)
        update2x1(context, manager, ids2, displayText, listening)
    }
}
