package com.kieronquinn.app.ambientmusicmod.ui.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkManager
import com.deang.nowplaying.ui.oneui.OneUiTheme
import com.deang.nowplaying.ui.screens.NowPlayingApp
import com.kieronquinn.app.ambientmusicmod.repositories.AccessibilityRepository
import com.kieronquinn.app.ambientmusicmod.repositories.AmbientServiceRepository
import com.kieronquinn.app.ambientmusicmod.repositories.BedtimeRepository
import com.kieronquinn.app.ambientmusicmod.repositories.DeviceConfigRepository
import com.kieronquinn.app.ambientmusicmod.repositories.JobsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.RecognitionRepository
import com.kieronquinn.app.ambientmusicmod.repositories.RemoteSettingsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.ShardsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.ShizukuServiceRepository
import com.kieronquinn.app.ambientmusicmod.service.AmbientMusicModForegroundService
import com.kieronquinn.app.ambientmusicmod.work.PeriodicBackupWorker
import com.kieronquinn.app.ambientmusicmod.work.UpdateWorker
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SKIP_SPLASH = "SKIP_SPLASH"
        const val EXTRA_OPEN_TAB = "OPEN_TAB"
        const val TAB_HISTORY = "history"
    }

    private val jobsRepository by inject<JobsRepository>()
    private val settingsRepository by inject<SettingsRepository>()
    private val remoteSettingsRepository by inject<RemoteSettingsRepository>()
    private val deviceConfigRepository by inject<DeviceConfigRepository>()
    private val shizukuRepository by inject<ShizukuServiceRepository>()
    private val recognitionRepository by inject<RecognitionRepository>()
    private val accessibilityRepository by inject<AccessibilityRepository>()
    private val bedtimeRepository by inject<BedtimeRepository>()
    private val ambientServiceRepository by inject<AmbientServiceRepository>()
    private val shardsRepository by inject<ShardsRepository>()

    private var requestedTab by mutableStateOf<Int?>(null)

    private fun resolveTab(intent: Intent?): Int? {
        return when (intent?.getStringExtra(EXTRA_OPEN_TAB)) {
            TAB_HISTORY -> 1
            else -> null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        requestedTab = resolveTab(intent)

        // Ensure the background automatic recognition service is always running
        AmbientMusicModForegroundService.start(this, restart = false)

        lifecycleScope.launch {
            settingsRepository.hasSeenSetup.set(true)
            UpdateWorker.queueWorker(this@MainActivity)
            PeriodicBackupWorker.enqueueOrCancelWorker(
                WorkManager.getInstance(this@MainActivity),
                settingsRepository.periodicBackupEnabled.get(),
                settingsRepository.periodicBackupInterval.get()
            )
        }

        setContent {
            OneUiTheme {
                NowPlayingApp(
                    remoteSettingsRepository = remoteSettingsRepository,
                    settingsRepository = settingsRepository,
                    deviceConfigRepository = deviceConfigRepository,
                    shizukuRepository = shizukuRepository,
                    recognitionRepository = recognitionRepository,
                    accessibilityRepository = accessibilityRepository,
                    bedtimeRepository = bedtimeRepository,
                    jobsRepository = jobsRepository,
                    ambientServiceRepository = ambientServiceRepository,
                    shardsRepository = shardsRepository,
                    requestedTab = requestedTab,
                    onConsumeRequestedTab = { requestedTab = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        resolveTab(intent)?.let { requestedTab = it }
    }

    override fun onResume() {
        super.onResume()
        jobsRepository.setShouldExpediteJobs(true)
    }

    override fun onPause() {
        jobsRepository.setShouldExpediteJobs(false)
        super.onPause()
    }
}
