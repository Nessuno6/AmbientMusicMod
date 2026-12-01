package com.deang.nowplaying.actions

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.service.quicksettings.TileService
import android.widget.Toast
import com.deang.nowplaying.utils.NowBarManager
import com.kieronquinn.app.ambientmusicmod.BuildConfig
import com.kieronquinn.app.ambientmusicmod.repositories.RemoteSettingsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.RemoteSettingsRepository.SettingsState
import com.kieronquinn.app.ambientmusicmod.service.AmbientMusicModForegroundService
import com.kieronquinn.app.ambientmusicmod.service.QuickSettingTileService
import com.kieronquinn.app.pixelambientmusic.model.SettingsStateChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.android.ext.android.inject

/**
 * Headless, zero-UI Activity exported as static App Shortcuts (`shortcuts.xml`) so
 * Samsung Modes & Routines ("Apps → Open an app or do an app action → Now Playing")
 * can natively Turn On, Turn Off, or Toggle Now Playing without opening the app UI.
 */
class RoutineActionActivity : Activity() {

    companion object {
        const val ACTION_TURN_ON = "${BuildConfig.APPLICATION_ID}.action.ROUTINE_TURN_ON"
        const val ACTION_TURN_OFF = "${BuildConfig.APPLICATION_ID}.action.ROUTINE_TURN_OFF"
        const val ACTION_TOGGLE = "${BuildConfig.APPLICATION_ID}.action.ROUTINE_TOGGLE"
    }

    private val remoteSettings by inject<RemoteSettingsRepository>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContext = applicationContext
        val action = intent?.action

        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            val targetEnabled: Boolean? = when (action) {
                ACTION_TURN_ON -> true
                ACTION_TURN_OFF -> false
                ACTION_TOGGLE -> {
                    val current = withTimeoutOrNull(3000L) {
                        remoteSettings.getRemoteSettings().firstOrNull { it is SettingsState.Available }
                    } as? SettingsState.Available
                    current?.mainEnabled != true
                }
                else -> null
            }

            if (targetEnabled != null) {
                remoteSettings.commitChanges(SettingsStateChange(mainEnabled = targetEnabled))
                if (targetEnabled) {
                    AmbientMusicModForegroundService.start(appContext, restart = false)
                } else {
                    NowBarManager.clear(appContext)
                }
                try {
                    TileService.requestListeningState(
                        appContext,
                        ComponentName(appContext, QuickSettingTileService::class.java)
                    )
                } catch (_: Throwable) {}
                Toast.makeText(
                    appContext,
                    if (targetEnabled) "Now Playing turned on" else "Now Playing turned off",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        finish()
    }
}
