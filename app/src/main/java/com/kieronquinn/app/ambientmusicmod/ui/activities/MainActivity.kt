package com.kieronquinn.app.ambientmusicmod.ui.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.kieronquinn.app.ambientmusicmod.work.PeriodicBackupWorker
import com.kieronquinn.app.ambientmusicmod.work.UpdateWorker
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_SKIP_SPLASH = "SKIP_SPLASH"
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

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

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
                    shardsRepository = shardsRepository
                )
            }
        }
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
