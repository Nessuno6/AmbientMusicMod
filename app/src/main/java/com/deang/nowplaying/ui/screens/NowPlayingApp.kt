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
import com.google.android.gms.oss.licenses.OssLicensesMenuActivity
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.repositories.AccessibilityRepository
import com.kieronquinn.app.ambientmusicmod.repositories.DeviceConfigRepository
import com.kieronquinn.app.ambientmusicmod.repositories.RecognitionRepository
import com.kieronquinn.app.ambientmusicmod.repositories.RecognitionRepository.RecognitionState
import com.kieronquinn.app.ambientmusicmod.repositories.RemoteSettingsRepository
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository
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
                triggerWhenScreenOn = settingsRepository.triggerWhenScreenOn.get(),
                lockscreenEnhanced = settingsRepository.lockscreenOverlayEnhanced.get(),
                lockscreenShadow = settingsRepository.lockscreenOverlayShadowEnabled.get(),
                lockscreenOwnerInfo = settingsRepository.lockscreenOwnerInfo.get(),
                lockscreenYPos = settingsRepository.lockscreenOverlayYPos.get(),
                autoDbUpdates = settingsRepository.automaticMusicDatabaseUpdates.get(),
                requireWifi = deviceConfigRepository.superpacksRequireWiFi.get(),
                requireCharging = deviceConfigRepository.superpacksRequireCharging.get(),
                alternativeEncoding = deviceConfigRepository.alternativeEncoding.get(),
                countryCode = deviceConfigRepository.deviceCountry.get().ifBlank { "Auto" }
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

    // Adaptive shell (Rule 12 & 13): >=600dp uses left navigation rail; <600dp uses floating glass pill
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
                                    recognitionRepository.requestRecognition(false).collect { state ->
                                        recognitionState = state
                                    }
                                }
                            },
                            onRecogniseOnDemand = {
                                scope.launch {
                                    recognitionRepository.requestOnDemandRecognition().collect { state ->
                                        recognitionState = state
                                    }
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
                            onToggleScreenOn = { v ->
                                scope.launch {
                                    settingsRepository.triggerWhenScreenOn.set(v)
                                    settingsSnapshot = settingsSnapshot.copy(triggerWhenScreenOn = v)
                                }
                            },
                            onToggleAlternativeEncoding = { v ->
                                scope.launch {
                                    deviceConfigRepository.alternativeEncoding.set(v)
                                    deviceConfigRepository.sendValues()
                                    settingsSnapshot = settingsSnapshot.copy(alternativeEncoding = v)
                                }
                            },
                            onToggleLockscreenEnhanced = { v ->
                                scope.launch {
                                    settingsRepository.lockscreenOverlayEnhanced.set(v)
                                    settingsSnapshot = settingsSnapshot.copy(lockscreenEnhanced = v)
                                }
                            },
                            onToggleLockscreenShadow = { v ->
                                scope.launch {
                                    settingsRepository.lockscreenOverlayShadowEnabled.set(v)
                                    settingsSnapshot = settingsSnapshot.copy(lockscreenShadow = v)
                                }
                            },
                            onToggleOwnerInfo = { v ->
                                scope.launch {
                                    settingsRepository.lockscreenOwnerInfo.set(v)
                                    settingsSnapshot = settingsSnapshot.copy(lockscreenOwnerInfo = v)
                                }
                            },
                            onChangeYPos = { y ->
                                settingsSnapshot = settingsSnapshot.copy(lockscreenYPos = y)
                                scope.launch {
                                    settingsRepository.lockscreenOverlayYPos.set(y)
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
                            onRestartShizukuRoot = restartShizukuAsRoot,
                            onOpenAccessibility = openAccessibility,
                            onOpenBatterySettings = openBatterySettings,
                            onOpenNotificationSettings = openNotificationSettings,
                            onOpenLicences = openLicences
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
