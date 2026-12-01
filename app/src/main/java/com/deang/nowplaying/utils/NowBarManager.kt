package com.deang.nowplaying.utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import com.kieronquinn.app.ambientmusicmod.BuildConfig
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.ui.activities.MainActivity

/**
 * Posts the single recognised-song notification for the app, wired directly to Song History.
 * When [promoteToNowBar] is enabled in Settings, the same notification is promoted as a
 * Live Update so it also appears in Samsung One UI 9's Now Bar (Lock Screen / AOD pill).
 */
object NowBarManager {

    const val CHANNEL_ID = "now_playing_now_bar"
    const val NOTIFICATION_ID = 909
    const val ACTION_DISMISS = "${BuildConfig.APPLICATION_ID}.action.NOW_BAR_DISMISS"
    const val ACTION_OPEN_SPOTIFY = "${BuildConfig.APPLICATION_ID}.action.NOW_BAR_SPOTIFY"
    private const val EXTRA_TRACK = "track"
    private const val EXTRA_ARTIST = "artist"
    private const val EXTRA_PLAYERS = "players"

    private const val DEFAULT_TIMEOUT_MS = 3 * 60 * 1000L

    private fun ensureChannel(nm: NotificationManager) {
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Recognised songs",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Shows identified songs and opens Song History on tap (optionally promoted to Samsung Now Bar)"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    fun showTrack(
        context: Context,
        trackName: String,
        artist: String,
        playerUrls: Array<String>? = null,
        promoteToNowBar: Boolean = false,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannel(nm)

        val openHistoryIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_HISTORY)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val spotifyIntent = PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID + 2,
            Intent(context, NowBarActionReceiver::class.java).apply {
                action = ACTION_OPEN_SPOTIFY
                putExtra(EXTRA_TRACK, trackName)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_PLAYERS, playerUrls ?: emptyArray())
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.oui_ic_audio_media_note_solid)
            .setContentTitle(trackName)
            .setContentText(artist)
            .setOngoing(promoteToNowBar)
            .setAutoCancel(!promoteToNowBar)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openHistoryIntent)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.oui_ic_audio_media_note_solid),
                    "Spotify",
                    spotifyIntent
                ).build()
            )

        if (promoteToNowBar) {
            builder
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setTimeoutAfter(timeoutMs.coerceAtLeast(30_000L))
            val dismissIntent = PendingIntent.getBroadcast(
                context,
                NOTIFICATION_ID + 1,
                Intent(context, NowBarActionReceiver::class.java).apply {
                    action = ACTION_DISMISS
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                Notification.Action.Builder(
                    null as Icon?,
                    "Dismiss",
                    dismissIntent
                ).build()
            )
            if (Build.VERSION.SDK_INT >= 36) {
                try {
                    Notification.Builder::class.java
                        .getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                        .invoke(builder, true)
                } catch (_: Throwable) {}
                try {
                    val shortChip = if (trackName.length > 18) trackName.take(17) + "…" else trackName
                    Notification.Builder::class.java
                        .getMethod("setShortCriticalText", CharSequence::class.java)
                        .invoke(builder, shortChip)
                } catch (_: Throwable) {}
            }
        }

        nm.notify(NOTIFICATION_ID, builder.build())
    }

    fun clear(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIFICATION_ID)
    }

    class NowBarActionReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_DISMISS -> clear(context)
                ACTION_OPEN_SPOTIFY -> {
                    val track = intent.getStringExtra(EXTRA_TRACK) ?: return
                    val artist = intent.getStringExtra(EXTRA_ARTIST) ?: ""
                    val players = intent.getStringArrayExtra(EXTRA_PLAYERS)
                    SpotifyHelper.openTrack(context, track, artist, players)
                }
            }
        }
    }
}
