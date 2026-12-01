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
 * Native Samsung One UI Lock Screen widgets (1×1, 2×1, 3×1, and 4×1), registered with
 * `samsung.appwidget.monotone.info` so they appear directly in Samsung's native
 * Lock Screen widget picker as well as LockStar.
 *
 * Tap behaviour:
 *  - 1×1: silently triggers background recognition with animated waveform and posts a
 *    notification once a song is identified.
 *  - 2×1 / 3×1 / 4×1: silently triggers recognition with animated waveform when idle;
 *    opens the app only when a song is already recognised.
 */
class LockScreenWidget1x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.update1x1(
            context,
            appWidgetManager,
            appWidgetIds,
            LockScreenWidgetUpdater.isListening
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
        LockScreenWidgetUpdater.updateTextWidget(
            context,
            appWidgetManager,
            appWidgetIds,
            LockScreenWidget2x1::class.java,
            912,
            LockScreenWidgetUpdater.lastDisplayText,
            LockScreenWidgetUpdater.isListening,
            compact = true
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenWidgetUpdater.ACTION_LOCK_WIDGET_TAP) {
            LockScreenWidgetUpdater.handleTap(context, fromSingleIcon = false)
        }
    }
}

class LockScreenWidget3x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.updateTextWidget(
            context,
            appWidgetManager,
            appWidgetIds,
            LockScreenWidget3x1::class.java,
            913,
            LockScreenWidgetUpdater.lastDisplayText,
            LockScreenWidgetUpdater.isListening,
            compact = false
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenWidgetUpdater.ACTION_LOCK_WIDGET_TAP) {
            LockScreenWidgetUpdater.handleTap(context, fromSingleIcon = false)
        }
    }
}

class LockScreenWidget4x1 : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        LockScreenWidgetUpdater.updateTextWidget(
            context,
            appWidgetManager,
            appWidgetIds,
            LockScreenWidget4x1::class.java,
            914,
            LockScreenWidgetUpdater.lastDisplayText,
            LockScreenWidgetUpdater.isListening,
            compact = false
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == LockScreenWidgetUpdater.ACTION_LOCK_WIDGET_TAP) {
            LockScreenWidgetUpdater.handleTap(context, fromSingleIcon = false)
        }
    }
}

object LockScreenWidgetUpdater {

    const val ACTION_LOCK_WIDGET_TAP = "${BuildConfig.APPLICATION_ID}.action.LOCK_WIDGET_TAP"

    @Volatile
    internal var hasRecognisedSong: Boolean = false

    @Volatile
    internal var isListening: Boolean = false

    @Volatile
    internal var notifyOnNextRecognition: Boolean = false

    @Volatile
    internal var lastDisplayText: String? = null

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
        if (!fromSingleIcon && hasRecognisedSong) {
            val openApp = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            try {
                context.startActivity(openApp)
            } catch (_: Throwable) {}
        } else {
            if (fromSingleIcon) {
                notifyOnNextRecognition = true
            }
            updateListening(context)
            AmbientMusicModForegroundService.start(context, restart = false)
            AmbientMusicModForegroundService.sendImmediateTrigger()
        }
    }

    fun consumePendingNotification(): Boolean {
        val pending = notifyOnNextRecognition
        notifyOnNextRecognition = false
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

    fun updateTextWidget(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
        receiverClass: Class<*>,
        requestCode: Int,
        displayText: String?,
        listening: Boolean = false,
        compact: Boolean = false
    ) {
        if (ids.isEmpty()) return
        val rawLabel = displayText?.takeIf { it.isNotBlank() } ?: context.getString(R.string.app_name)
        val label = if (compact && rawLabel.contains(" • ")) {
            rawLabel.substringBefore(" • ")
        } else {
            rawLabel
        }
        val views = RemoteViews(context.packageName, R.layout.widget_lock_2).apply {
            setViewVisibility(R.id.lock_widget_icon, if (listening) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.lock_widget_listening, if (listening) View.VISIBLE else View.GONE)
            setTextViewText(R.id.lock_widget_text, label)
            setOnClickPendingIntent(
                R.id.lock_widget_root,
                tapPendingIntent(context, receiverClass, requestCode)
            )
        }
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun updateListening(context: Context) {
        hasRecognisedSong = false
        isListening = true
        lastDisplayText = "Listening…"
        refreshAll(context, "Listening…", listening = true)
    }

    fun updateAll(context: Context, trackText: String?) {
        hasRecognisedSong = !trackText.isNullOrBlank()
        isListening = false
        lastDisplayText = trackText
        refreshAll(context, trackText, listening = false)
    }

    private fun refreshAll(context: Context, displayText: String?, listening: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        update1x1(
            context,
            manager,
            manager.getAppWidgetIds(ComponentName(context, LockScreenWidget1x1::class.java)),
            listening
        )
        updateTextWidget(
            context,
            manager,
            manager.getAppWidgetIds(ComponentName(context, LockScreenWidget2x1::class.java)),
            LockScreenWidget2x1::class.java,
            912,
            displayText,
            listening,
            compact = true
        )
        updateTextWidget(
            context,
            manager,
            manager.getAppWidgetIds(ComponentName(context, LockScreenWidget3x1::class.java)),
            LockScreenWidget3x1::class.java,
            913,
            displayText,
            listening,
            compact = false
        )
        updateTextWidget(
            context,
            manager,
            manager.getAppWidgetIds(ComponentName(context, LockScreenWidget4x1::class.java)),
            LockScreenWidget4x1::class.java,
            914,
            displayText,
            listening,
            compact = false
        )
    }
}
