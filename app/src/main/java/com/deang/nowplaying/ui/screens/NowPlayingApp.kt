package com.deang.nowplaying.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deang.nowplaying.ui.oneui.OneUi
import com.deang.nowplaying.ui.oneui.OneUiDimens
import com.deang.nowplaying.ui.oneui.OneUiDuration
import com.deang.nowplaying.ui.oneui.OneUiEasing
import com.deang.nowplaying.ui.oneui.OneUiFloatingBottomBar
import com.deang.nowplaying.ui.oneui.OneUiNavItem
import com.deang.nowplaying.ui.oneui.RecoilKind
import com.deang.nowplaying.ui.oneui.recoilClickable
import com.deang.nowplaying.utils.RootUtils
import com.deang.nowplaying.utils.SpotifyHelper
import com.google.android.gms.oss.licenses.OssLicensesMenuActivity
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.model.lockscreenoverlay.LockscreenOverlayStyle
import com.kieronquinn.app.ambientmusicmod.repositories.AccessibilityRepository
import com.kieronquinn.app.ambientmusicmod.repositories.DeviceConfigRepository
import com.kieronquinn.app.ambientmusicmod.repositories.RecognitionRepository
import com.kieronquinn.app.ambientmusicmod.repositories.RecognitionRepository.RecognitionState
import com.kieronquinn.app.ambientmusicmod.repositories.RemoteSettingsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.LockscreenOnTrackClicked
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.OverlayTextColour
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.PeriodicBackupInterval
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.RecognitionBuffer
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.RecognitionPeriod
import com.kieronquinn.app.ambientmusicmod.repositories.ShizukuServiceRepository
import com.kieronquinn.app.ambientmusicmod.service.AmbientMusicModForegroundService
import com.kieronquinn.app.pixelambientmusic.model.SettingsStateChange
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NowPlayingApp(
    remoteSettingsRepository: RemoteSettingsRepository,
    settingsRepository: SettingsRepository,
    deviceConfigRepository: DeviceConfigRepository,
    shizukuRepository: ShizukuServiceRepository,
    recognitionRepository: RecognitionRepository,
    accessibilityRepository: AccessibilityRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hazeState = remember { HazeState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val settingsState by remember { remoteSettingsRepository.getRemoteSettings() }.collectAsState(initial = null)
    val accessibilityEnabled by accessibilityRepository.enabled.collectAsState(initial = false)
    val historySongs by remember { HistoryLoader.observeHistory(context) }.collectAsState(initial = emptyList())
    var recognitionState by remember { mutableStateOf<RecognitionState?>(null) }
    var rootStatus by remember { mutableStateOf(RootStatus()) }
    var settingsSnapshot by remember { mutableStateOf(SettingsSnapshot()) }

    fun refreshRootStatus() {
        scope.launch {
            rootStatus = rootStatus.copy(checking = true)
            val ready = shizukuRepository.assertReady()
            val shizukuRoot = if (ready) {
                shizukuRepository.runWithService { it.isRoot }.unwrap() == true
            } else false
            val directSu = RootUtils.hasDirectRoot()
            rootStatus = RootStatus(
                shizukuConnected = ready,
                shizukuIsRoot = shizukuRoot,
                directSuAvailable = directSu,
                checking = false
            )
        }
    }

    fun refreshSettingsSnapshot() {
        scope.launch {
            settingsSnapshot = SettingsSnapshot(
                period = settingsRepository.recognitionPeriod.get(),
                adaptivePeriod = settingsRepository.recognitionPeriodAdaptive.get(),
                buffer = settingsRepository.recognitionBuffer.get(),
                triggerWhenScreenOn = settingsRepository.triggerWhenScreenOn.get(),
                autoOpenSpotify = settingsRepository.autoOpenSpotify.get(),
                onDemandVibrate = deviceConfigRepository.onDemandVibrateEnabled.get(),
                onDemandLockscreen = settingsRepository.onDemandLockscreenEnabled.get(),
                bedtimeEnabled = settingsRepository.bedtimeModeEnabled.get(),
                bedtimeStartMinutes = settingsRepository.bedtimeModeStart.get(),
                bedtimeEndMinutes = settingsRepository.bedtimeModeEnd.get(),
                recordingGain = deviceConfigRepository.recordingGain.get(),
                runOnSmallCores = deviceConfigRepository.runOnSmallCores.get(),
                cacheShards = deviceConfigRepository.cacheShardEnabled.get(),
                alternativeEncoding = deviceConfigRepository.alternativeEncoding.get(),
                showAlbumArt = deviceConfigRepository.showAlbumArt.get(),
                enableLogging = deviceConfigRepository.enableLogging.get(),
                lockscreenStyle = settingsRepository.lockscreenOverlayStyle.get(),
                lockscreenEnhanced = settingsRepository.lockscreenOverlayEnhanced.get(),
                lockscreenTextColour = settingsRepository.lockscreenOverlayColour.get(),
                lockscreenShadow = settingsRepository.lockscreenOverlayShadowEnabled.get(),
                lockscreenClicked = settingsRepository.lockscreenOverlayClicked.get(),
                lockscreenOwnerInfo = settingsRepository.lockscreenOwnerInfo.get(),
                lockscreenOwnerInfoNote = settingsRepository.lockscreenOwnerInfoShowNote.get(),
                lockscreenYPos = settingsRepository.lockscreenOverlayYPos.get(),
                countryCode = deviceConfigRepository.deviceCountry.get(),
                extraLanguageLimit = deviceConfigRepository.extraLanguageLimit.get(),
                autoDbUpdates = settingsRepository.automaticMusicDatabaseUpdates.get(),
                requireWifi = deviceConfigRepository.superpacksRequireWiFi.get(),
                requireCharging = deviceConfigRepository.superpacksRequireCharging.get(),
                periodicBackupEnabled = settingsRepository.periodicBackupEnabled.get(),
                periodicBackupInterval = settingsRepository.periodicBackupInterval.get(),
                historySummaryDays = deviceConfigRepository.historySummaryDays.get()
            )
        }
    }

    LaunchedEffect(Unit) {
        refreshRootStatus()
        refreshSettingsSnapshot()
    }

    val restartShizukuAsRoot: () -> Unit = {
        scope.launch {
            rootStatus = rootStatus.copy(checking = true)
            RootUtils.restartShizukuAsRoot()
            shizukuRepository.disconnect()
            delay(1500L)
            refreshRootStatus()
        }
    }

    val openAccessibility: () -> Unit = {
        try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: Throwable) {}
    }

    val openBatterySettings: () -> Unit = {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Throwable) {}
        }
    }

    val openNotificationSettings: () -> Unit = {
        try {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    val openLicences: () -> Unit = {
        try {
            context.startActivity(Intent(context, OssLicensesMenuActivity::class.java))
        } catch (_: Throwable) {}
    }

    val handleRecognitionResult: (RecognitionState) -> Unit = { state ->
        recognitionState = state
        if (state is RecognitionState.Recognised && settingsSnapshot.autoOpenSpotify) {
            SpotifyHelper.openTrack(
                context = context,
                trackName = state.recognitionResult.trackName,
                artist = state.recognitionResult.artist,
                playerUrls = state.recognitionResult.players
            )
        }
    }

    val settingsCallbacks = SettingsCallbacks(
        onCyclePeriod = {
            scope.launch {
                val all = RecognitionPeriod.values()
                val next = all[(all.indexOf(settingsSnapshot.period) + 1) % all.size]
                settingsRepository.recognitionPeriod.set(next)
                settingsSnapshot = settingsSnapshot.copy(period = next)
            }
        },
        onToggleAdaptive = { v ->
            scope.launch {
                settingsRepository.recognitionPeriodAdaptive.set(v)
                settingsSnapshot = settingsSnapshot.copy(adaptivePeriod = v)
            }
        },
        onCycleBuffer = {
            scope.launch {
                val all = RecognitionBuffer.values()
                val next = all[(all.indexOf(settingsSnapshot.buffer) + 1) % all.size]
                settingsRepository.recognitionBuffer.set(next)
                settingsSnapshot = settingsSnapshot.copy(buffer = next)
            }
        },
        onToggleScreenOn = { v ->
            scope.launch {
                settingsRepository.triggerWhenScreenOn.set(v)
                settingsSnapshot = settingsSnapshot.copy(triggerWhenScreenOn = v)
            }
        },
        onToggleAutoOpenSpotify = { v ->
            scope.launch {
                settingsRepository.autoOpenSpotify.set(v)
                settingsSnapshot = settingsSnapshot.copy(autoOpenSpotify = v)
            }
        },
        onToggleOnDemandVibrate = { v ->
            scope.launch {
                deviceConfigRepository.onDemandVibrateEnabled.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(onDemandVibrate = v)
            }
        },
        onToggleOnDemandLockscreen = { v ->
            scope.launch {
                settingsRepository.onDemandLockscreenEnabled.set(v)
                settingsSnapshot = settingsSnapshot.copy(onDemandLockscreen = v)
            }
        },
        onToggleBedtime = { v ->
            scope.launch {
                settingsRepository.bedtimeModeEnabled.set(v)
                settingsSnapshot = settingsSnapshot.copy(bedtimeEnabled = v)
            }
        },
        onChangeGain = { gain ->
            settingsSnapshot = settingsSnapshot.copy(recordingGain = gain)
            scope.launch {
                deviceConfigRepository.recordingGain.set(gain)
                deviceConfigRepository.sendValues()
            }
        },
        onToggleSmallCores = { v ->
            scope.launch {
                deviceConfigRepository.runOnSmallCores.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(runOnSmallCores = v)
            }
        },
        onToggleCacheShards = { v ->
            scope.launch {
                deviceConfigRepository.cacheShardEnabled.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(cacheShards = v)
            }
        },
        onToggleAlternativeEncoding = { v ->
            scope.launch {
                deviceConfigRepository.alternativeEncoding.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(alternativeEncoding = v)
            }
        },
        onToggleShowAlbumArt = { v ->
            scope.launch {
                deviceConfigRepository.showAlbumArt.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(showAlbumArt = v)
            }
        },
        onToggleLogging = { v ->
            scope.launch {
                deviceConfigRepository.enableLogging.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(enableLogging = v)
            }
        },
        onCycleLockscreenStyle = {
            scope.launch {
                val all = LockscreenOverlayStyle.values()
                val next = all[(all.indexOf(settingsSnapshot.lockscreenStyle) + 1) % all.size]
                settingsRepository.lockscreenOverlayStyle.set(next)
                settingsSnapshot = settingsSnapshot.copy(lockscreenStyle = next)
            }
        },
        onToggleLockscreenEnhanced = { v ->
            scope.launch {
                settingsRepository.lockscreenOverlayEnhanced.set(v)
                settingsSnapshot = settingsSnapshot.copy(lockscreenEnhanced = v)
            }
        },
        onCycleLockscreenTextColour = {
            scope.launch {
                val options = listOf(
                    OverlayTextColour.AUTOMATIC,
                    OverlayTextColour.BLACK,
                    OverlayTextColour.WHITE
                )
                val idx = options.indexOf(settingsSnapshot.lockscreenTextColour).coerceAtLeast(0)
                val next = options[(idx + 1) % options.size]
                settingsRepository.lockscreenOverlayColour.set(next)
                settingsSnapshot = settingsSnapshot.copy(lockscreenTextColour = next)
            }
        },
        onToggleLockscreenShadow = { v ->
            scope.launch {
                settingsRepository.lockscreenOverlayShadowEnabled.set(v)
                settingsSnapshot = settingsSnapshot.copy(lockscreenShadow = v)
            }
        },
        onCycleLockscreenClicked = {
            scope.launch {
                val all = LockscreenOnTrackClicked.values()
                val next = all[(all.indexOf(settingsSnapshot.lockscreenClicked) + 1) % all.size]
                settingsRepository.lockscreenOverlayClicked.set(next)
                settingsSnapshot = settingsSnapshot.copy(lockscreenClicked = next)
            }
        },
        onToggleOwnerInfo = { v ->
            scope.launch {
                settingsRepository.lockscreenOwnerInfo.set(v)
                settingsSnapshot = settingsSnapshot.copy(lockscreenOwnerInfo = v)
            }
        },
        onToggleOwnerInfoNote = { v ->
            scope.launch {
                settingsRepository.lockscreenOwnerInfoShowNote.set(v)
                settingsSnapshot = settingsSnapshot.copy(lockscreenOwnerInfoNote = v)
            }
        },
        onChangeYPos = { y ->
            settingsSnapshot = settingsSnapshot.copy(lockscreenYPos = y)
            scope.launch {
                settingsRepository.lockscreenOverlayYPos.set(y)
            }
        },
        onSelectCountry = { code ->
            scope.launch {
                deviceConfigRepository.deviceCountry.set(code)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(countryCode = code)
            }
        },
        onCycleExtraLanguageLimit = {
            scope.launch {
                val next = (settingsSnapshot.extraLanguageLimit + 1) % 6
                deviceConfigRepository.extraLanguageLimit.set(next)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(extraLanguageLimit = next)
            }
        },
        onToggleAutoDb = { v ->
            scope.launch {
                settingsRepository.automaticMusicDatabaseUpdates.set(v)
                settingsSnapshot = settingsSnapshot.copy(autoDbUpdates = v)
            }
        },
        onToggleRequireWifi = { v ->
            scope.launch {
                deviceConfigRepository.superpacksRequireWiFi.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(requireWifi = v)
            }
        },
        onToggleRequireCharging = { v ->
            scope.launch {
                deviceConfigRepository.superpacksRequireCharging.set(v)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(requireCharging = v)
            }
        },
        onTogglePeriodicBackup = { v ->
            scope.launch {
                settingsRepository.periodicBackupEnabled.set(v)
                settingsSnapshot = settingsSnapshot.copy(periodicBackupEnabled = v)
            }
        },
        onCycleBackupInterval = {
            scope.launch {
                val all = PeriodicBackupInterval.values()
                val next = all[(all.indexOf(settingsSnapshot.periodicBackupInterval) + 1) % all.size]
                settingsRepository.periodicBackupInterval.set(next)
                settingsSnapshot = settingsSnapshot.copy(periodicBackupInterval = next)
            }
        },
        onCycleHistorySummaryDays = {
            scope.launch {
                val options = listOf(7, 14, 30, 60, 90)
                val idx = options.indexOf(settingsSnapshot.historySummaryDays).coerceAtLeast(0)
                val next = options[(idx + 1) % options.size]
                deviceConfigRepository.historySummaryDays.set(next)
                deviceConfigRepository.sendValues()
                settingsSnapshot = settingsSnapshot.copy(historySummaryDays = next)
            }
        },
        onRestartShizukuRoot = restartShizukuAsRoot,
        onOpenAccessibility = openAccessibility,
        onOpenBatterySettings = openBatterySettings,
        onOpenNotificationSettings = openNotificationSettings,
        onOpenLicences = openLicences
    )

    val navItems = listOf(
        OneUiNavItem(
            label = "Now Playing",
            icon = painterResource(R.drawable.oui_ic_audio_media_note_solid)
        ),
        OneUiNavItem(
            label = "History",
            icon = painterResource(R.drawable.oui_tw_ic_audio_alarm_mtrl)
        ),
        OneUiNavItem(
            label = "Settings",
            icon = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl)
        )
    )

    BoxWithConstraints(Modifier.fillMaxSize().background(OneUi.colors.background)) {
        val isWide = maxWidth >= 600.dp
        val floatingBar: (@Composable (Modifier) -> Unit)? = if (isWide) null else { mod ->
            OneUiFloatingBottomBar(
                items = navItems,
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                hazeState = hazeState,
                modifier = mod,
                itemWidth = 90.dp
            )
        }

        Row(Modifier.fillMaxSize()) {
            if (isWide) {
                OneUiSideRail(
                    items = navItems,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(OneUiDuration.Default, easing = OneUiEasing.Default),
                    label = "oneui-tab"
                ) { tab ->
                    when (tab) {
                        0 -> NowPlayingHubScreen(
                            settingsState = settingsState,
                            rootStatus = rootStatus,
                            recognitionState = recognitionState,
                            accessibilityEnabled = accessibilityEnabled,
                            historyCount = historySongs.size,
                            hazeState = hazeState,
                            bottomBar = floatingBar,
                            onToggleMain = { enabled ->
                                scope.launch {
                                    remoteSettingsRepository.commitChanges(
                                        SettingsStateChange(mainEnabled = enabled)
                                    )
                                    if (enabled) {
                                        AmbientMusicModForegroundService.start(context, restart = false)
                                    }
                                }
                            },
                            onToggleOnDemand = { enabled ->
                                scope.launch {
                                    remoteSettingsRepository.commitChanges(
                                        SettingsStateChange(onDemandEnabled = enabled)
                                    )
                                }
                            },
                            onRecogniseOffline = {
                                scope.launch {
                                    recognitionRepository.requestRecognition(false).collect(handleRecognitionResult)
                                }
                            },
                            onRecogniseOnDemand = {
                                scope.launch {
                                    recognitionRepository.requestOnDemandRecognition().collect(handleRecognitionResult)
                                }
                            },
                            onRestartShizukuRoot = restartShizukuAsRoot,
                            onOpenHistory = { selectedTab = 1 },
                            onOpenSettings = { selectedTab = 2 },
                            onOpenAccessibility = openAccessibility
                        )

                        1 -> HistoryScreen(
                            songs = historySongs,
                            hazeState = hazeState,
                            bottomBar = floatingBar,
                            onOpenSettings = { selectedTab = 2 }
                        )

                        else -> SettingsScreen(
                            snapshot = settingsSnapshot,
                            rootStatus = rootStatus,
                            accessibilityEnabled = accessibilityEnabled,
                            hazeState = hazeState,
                            bottomBar = floatingBar,
                            callbacks = settingsCallbacks
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OneUiSideRail(
    items: List<OneUiNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val c = OneUi.colors
    Column(
        Modifier
            .width(88.dp)
            .fillMaxHeight()
            .background(c.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { idx, item ->
            val selected = idx == selectedIndex
            Column(
                Modifier
                    .width(72.dp)
                    .background(if (selected) c.selectedCapsule else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
                    .recoilClickable(RecoilKind.Button, CircleShape) { onSelect(idx) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    item.icon,
                    contentDescription = item.label,
                    tint = c.onSurface,
                    modifier = Modifier.size(OneUiDimens.IconSize)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    item.label,
                    style = OneUi.type.navLabel.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                    color = c.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}
