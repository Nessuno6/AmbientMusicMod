package com.deang.nowplaying.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deang.nowplaying.ui.oneui.OneUi
import com.deang.nowplaying.ui.oneui.OneUiCardGroup
import com.deang.nowplaying.ui.oneui.OneUiHeroScaffold
import com.deang.nowplaying.ui.oneui.OneUiListRow
import com.deang.nowplaying.ui.oneui.OneUiSectionLabel
import com.deang.nowplaying.ui.oneui.OneUiShapes
import com.kieronquinn.app.ambientmusicmod.BuildConfig
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.model.lockscreenoverlay.LockscreenOverlayStyle
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.LockscreenOnTrackClicked
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.OverlayTextColour
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.PeriodicBackupInterval
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.RecognitionBuffer
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.RecognitionPeriod
import com.kieronquinn.app.ambientmusicmod.repositories.ShardsRepository.ShardCountry
import dev.chrisbanes.haze.HazeState
import java.util.Locale

data class SettingsSnapshot(
    // Recognition
    val period: RecognitionPeriod = RecognitionPeriod.MINUTES_1,
    val adaptivePeriod: Boolean = true,
    val buffer: RecognitionBuffer = RecognitionBuffer.SECONDS_10,
    val triggerWhenScreenOn: Boolean = false,
    val autoOpenSpotify: Boolean = false,
    val onDemandVibrate: Boolean = true,
    val onDemandLockscreen: Boolean = false,
    val bedtimeEnabled: Boolean = false,
    val bedtimeStartMinutes: Long = 23 * 60L,
    val bedtimeEndMinutes: Long = 7 * 60L,
    // Audio & Advanced
    val recordingGain: Float = 1f,
    val runOnSmallCores: Boolean = false,
    val cacheShards: Boolean = true,
    val alternativeEncoding: Boolean = false,
    val showAlbumArt: Boolean = true,
    val enableLogging: Boolean = false,
    // Lock Screen
    val lockscreenStyle: LockscreenOverlayStyle = LockscreenOverlayStyle.NEW,
    val lockscreenEnhanced: Boolean = false,
    val lockscreenTextColour: OverlayTextColour = OverlayTextColour.AUTOMATIC,
    val lockscreenShadow: Boolean = true,
    val lockscreenClicked: LockscreenOnTrackClicked = LockscreenOnTrackClicked.ASSISTANT,
    val lockscreenOwnerInfo: Boolean = false,
    val lockscreenOwnerInfoNote: Boolean = true,
    val lockscreenYPos: Int = 0,
    // Database & Country
    val countryCode: String = "",
    val extraLanguageLimit: Int = 2,
    val autoDbUpdates: Boolean = true,
    val requireWifi: Boolean = true,
    val requireCharging: Boolean = false,
    // Backup & History
    val periodicBackupEnabled: Boolean = false,
    val periodicBackupInterval: PeriodicBackupInterval = PeriodicBackupInterval.WEEKLY,
    val historySummaryDays: Int = 30
)

data class SettingsCallbacks(
    val onCyclePeriod: () -> Unit,
    val onToggleAdaptive: (Boolean) -> Unit,
    val onCycleBuffer: () -> Unit,
    val onToggleScreenOn: (Boolean) -> Unit,
    val onToggleAutoOpenSpotify: (Boolean) -> Unit,
    val onToggleOnDemandVibrate: (Boolean) -> Unit,
    val onToggleOnDemandLockscreen: (Boolean) -> Unit,
    val onToggleBedtime: (Boolean) -> Unit,
    val onChangeGain: (Float) -> Unit,
    val onToggleSmallCores: (Boolean) -> Unit,
    val onToggleCacheShards: (Boolean) -> Unit,
    val onToggleAlternativeEncoding: (Boolean) -> Unit,
    val onToggleShowAlbumArt: (Boolean) -> Unit,
    val onToggleLogging: (Boolean) -> Unit,
    val onCycleLockscreenStyle: () -> Unit,
    val onToggleLockscreenEnhanced: (Boolean) -> Unit,
    val onCycleLockscreenTextColour: () -> Unit,
    val onToggleLockscreenShadow: (Boolean) -> Unit,
    val onCycleLockscreenClicked: () -> Unit,
    val onToggleOwnerInfo: (Boolean) -> Unit,
    val onToggleOwnerInfoNote: (Boolean) -> Unit,
    val onChangeYPos: (Int) -> Unit,
    val onSelectCountry: (String) -> Unit,
    val onCycleExtraLanguageLimit: () -> Unit,
    val onToggleAutoDb: (Boolean) -> Unit,
    val onToggleRequireWifi: (Boolean) -> Unit,
    val onToggleRequireCharging: (Boolean) -> Unit,
    val onTogglePeriodicBackup: (Boolean) -> Unit,
    val onCycleBackupInterval: () -> Unit,
    val onCycleHistorySummaryDays: () -> Unit,
    val onRestartShizukuRoot: () -> Unit,
    val onOpenAccessibility: () -> Unit,
    val onOpenBatterySettings: () -> Unit,
    val onOpenNotificationSettings: () -> Unit,
    val onOpenLicences: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    snapshot: SettingsSnapshot,
    rootStatus: RootStatus,
    accessibilityEnabled: Boolean,
    hazeState: HazeState,
    bottomBar: (@Composable (Modifier) -> Unit)?,
    callbacks: SettingsCallbacks
) {
    val c = OneUi.colors
    var showCountryPicker by remember { mutableStateOf(false) }

    val countryLabel = remember(snapshot.countryCode) {
        ShardCountry.values().firstOrNull { it.code.equals(snapshot.countryCode, ignoreCase = true) }
            ?.let { "${it.name.lowercase(Locale.ROOT).replaceFirstChar { ch -> ch.uppercase() }} (${it.code})" }
            ?: if (snapshot.countryCode.isBlank()) "Automatic" else snapshot.countryCode
    }

    OneUiHeroScaffold(
        title = "Settings",
        subtitle = "com.deang.Nowplaying",
        actions = emptyList(),
        upIcon = painterResource(R.drawable.oui_fallback_expand_less),
        hazeState = hazeState,
        bottomBar = bottomBar
    ) {
        // 1. Recognition & Playback
        item(key = "settings-recognition") {
            OneUiSectionLabel("Recognition")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Auto-open in Spotify",
                    summary = "Automatically launch Spotify when a song is recognised",
                    leadingIcon = painterResource(R.drawable.oui_list_ic_av_music_studio_5),
                    leadingCircleColor = Color(0xFF1DB954),
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.autoOpenSpotify,
                            onCheckedChange = callbacks.onToggleAutoOpenSpotify
                        )
                    },
                    onClick = { callbacks.onToggleAutoOpenSpotify(!snapshot.autoOpenSpotify) }
                )
                OneUiListRow(
                    title = "Recognition interval",
                    value = stringResource(snapshot.period.title),
                    summary = "Tap to cycle automatic listening interval",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_audio_alarm_mtrl),
                    leadingCircleColor = c.accent,
                    onClick = callbacks.onCyclePeriod
                )
                OneUiListRow(
                    title = "Adaptive interval",
                    summary = "Slow down polling when no music is playing",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.adaptivePeriod,
                            onCheckedChange = callbacks.onToggleAdaptive
                        )
                    },
                    onClick = { callbacks.onToggleAdaptive(!snapshot.adaptivePeriod) }
                )
                OneUiListRow(
                    title = "Recognition buffer",
                    value = stringResource(snapshot.buffer.title),
                    summary = "Extra wait time after a track ends before listening again",
                    onClick = callbacks.onCycleBuffer
                )
                OneUiListRow(
                    title = "Recognise when screen is on",
                    summary = "Continue background checks while using your phone",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.triggerWhenScreenOn,
                            onCheckedChange = callbacks.onToggleScreenOn
                        )
                    },
                    onClick = { callbacks.onToggleScreenOn(!snapshot.triggerWhenScreenOn) }
                )
                OneUiListRow(
                    title = "On Demand on lock screen",
                    summary = "Show tap-to-search icon on lock screen",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.onDemandLockscreen,
                            onCheckedChange = callbacks.onToggleOnDemandLockscreen
                        )
                    },
                    onClick = { callbacks.onToggleOnDemandLockscreen(!snapshot.onDemandLockscreen) }
                )
                OneUiListRow(
                    title = "Vibrate on On Demand result",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.onDemandVibrate,
                            onCheckedChange = callbacks.onToggleOnDemandVibrate
                        )
                    },
                    onClick = { callbacks.onToggleOnDemandVibrate(!snapshot.onDemandVibrate) }
                )
                OneUiListRow(
                    title = "Bedtime mode",
                    summary = if (snapshot.bedtimeEnabled) {
                        "Paused ${formatMinutes(snapshot.bedtimeStartMinutes)} – ${formatMinutes(snapshot.bedtimeEndMinutes)}"
                    } else {
                        "Pause automatic recognition overnight"
                    },
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.bedtimeEnabled,
                            onCheckedChange = callbacks.onToggleBedtime
                        )
                    },
                    onClick = { callbacks.onToggleBedtime(!snapshot.bedtimeEnabled) }
                )
            }
        }

        // 2. Lock Screen
        item(key = "settings-lockscreen") {
            OneUiSectionLabel("Lock screen")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Lock screen overlay service",
                    value = if (accessibilityEnabled) "Enabled" else "Off",
                    summary = "Opens Android Accessibility settings",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_audio_accessibility_mtrl),
                    leadingCircleColor = Color(0xFF25B871),
                    onClick = callbacks.onOpenAccessibility
                )
                OneUiListRow(
                    title = "Overlay style",
                    value = snapshot.lockscreenStyle.name.lowercase(Locale.ROOT)
                        .replaceFirstChar { it.uppercase() },
                    summary = "Tap to switch overlay style",
                    onClick = callbacks.onCycleLockscreenStyle
                )
                OneUiListRow(
                    title = "Enhanced lock screen overlay",
                    summary = "Keep recognised song visible on lock screen & AOD",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.lockscreenEnhanced,
                            onCheckedChange = callbacks.onToggleLockscreenEnhanced
                        )
                    },
                    onClick = { callbacks.onToggleLockscreenEnhanced(!snapshot.lockscreenEnhanced) }
                )
                OneUiListRow(
                    title = "Overlay text colour",
                    value = stringResource(snapshot.lockscreenTextColour.title),
                    summary = "Tap to cycle Automatic / Black / White",
                    onClick = callbacks.onCycleLockscreenTextColour
                )
                OneUiListRow(
                    title = "Overlay text shadow",
                    summary = "Improves readability over bright wallpapers",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.lockscreenShadow,
                            onCheckedChange = callbacks.onToggleLockscreenShadow
                        )
                    },
                    onClick = { callbacks.onToggleLockscreenShadow(!snapshot.lockscreenShadow) }
                )
                OneUiListRow(
                    title = "When overlay track is tapped",
                    value = stringResource(snapshot.lockscreenClicked.title),
                    summary = "Tap to cycle Assistant / History / Nothing",
                    onClick = callbacks.onCycleLockscreenClicked
                )
                OneUiListRow(
                    title = "Lock screen owner info (Root)",
                    summary = if (rootStatus.shizukuIsRoot) "Display song via system owner info" else "Requires Shizuku running as Root",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.lockscreenOwnerInfo,
                            enabled = rootStatus.shizukuIsRoot,
                            onCheckedChange = callbacks.onToggleOwnerInfo
                        )
                    },
                    onClick = if (rootStatus.shizukuIsRoot) {
                        { callbacks.onToggleOwnerInfo(!snapshot.lockscreenOwnerInfo) }
                    } else null
                )
                OneUiListRow(
                    title = "Owner info music note icon",
                    summary = "Prefix lock screen owner info with a music note",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.lockscreenOwnerInfoNote,
                            enabled = rootStatus.shizukuIsRoot && snapshot.lockscreenOwnerInfo,
                            onCheckedChange = callbacks.onToggleOwnerInfoNote
                        )
                    },
                    onClick = if (rootStatus.shizukuIsRoot && snapshot.lockscreenOwnerInfo) {
                        { callbacks.onToggleOwnerInfoNote(!snapshot.lockscreenOwnerInfoNote) }
                    } else null
                )
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        "Overlay vertical offset: ${snapshot.lockscreenYPos}px",
                        style = OneUi.type.listSecondary,
                        color = c.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Slider(
                        value = snapshot.lockscreenYPos.toFloat().coerceIn(-300f, 300f),
                        onValueChange = { callbacks.onChangeYPos(it.toInt()) },
                        valueRange = -300f..300f,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.surfaceContainerHigh
                        )
                    )
                }
            }
        }

        // 3. Offline Song Database & Country
        item(key = "settings-database") {
            OneUiSectionLabel("Offline song database")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Database country",
                    value = countryLabel,
                    summary = "Tap to choose regional song catalog",
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                    leadingCircleColor = c.accent,
                    onClick = { showCountryPicker = true }
                )
                OneUiListRow(
                    title = "Extra country catalogs limit",
                    value = "${snapshot.extraLanguageLimit}",
                    summary = "Tap to cycle 0–5 extra regional databases",
                    onClick = callbacks.onCycleExtraLanguageLimit
                )
                OneUiListRow(
                    title = "Automatic database updates",
                    summary = "Keep the offline song fingerprint catalog up to date",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.autoDbUpdates,
                            onCheckedChange = callbacks.onToggleAutoDb
                        )
                    },
                    onClick = { callbacks.onToggleAutoDb(!snapshot.autoDbUpdates) }
                )
                OneUiListRow(
                    title = "Download on Wi-Fi only",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.requireWifi,
                            onCheckedChange = callbacks.onToggleRequireWifi
                        )
                    },
                    onClick = { callbacks.onToggleRequireWifi(!snapshot.requireWifi) }
                )
                OneUiListRow(
                    title = "Download only while charging",
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.requireCharging,
                            onCheckedChange = callbacks.onToggleRequireCharging
                        )
                    },
                    onClick = { callbacks.onToggleRequireCharging(!snapshot.requireCharging) }
                )
            }
        }

        // 4. Audio & Advanced
        item(key = "settings-advanced") {
            OneUiSectionLabel("Audio & Advanced")
            OneUiCardGroup {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        "Microphone recording gain: ${String.format(Locale.US, "%.1fx", snapshot.recordingGain)}",
                        style = OneUi.type.listPrimary,
                        color = c.onSurface
                    )
                    Text(
                        "Boost quiet audio if recognition misses songs",
                        style = OneUi.type.listSecondary,
                        color = c.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Slider(
                        value = snapshot.recordingGain.coerceIn(0.5f, 5.0f),
                        onValueChange = { callbacks.onChangeGain(it) },
                        valueRange = 0.5f..5.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.surfaceContainerHigh
                        )
                    )
                }
                OneUiListRow(
                    title = "Run on small CPU cores",
                    summary = "Reduce power consumption during offline matching",
                    leadingIcon = painterResource(R.drawable.oui_ic_category_sound),
                    leadingCircleColor = Color(0xFF7B61FF),
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.runOnSmallCores,
                            onCheckedChange = callbacks.onToggleSmallCores
                        )
                    },
                    onClick = { callbacks.onToggleSmallCores(!snapshot.runOnSmallCores) }
                )
                OneUiListRow(
                    title = "Cache song database shards",
                    summary = "Faster recognition using extra RAM",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.cacheShards,
                            onCheckedChange = callbacks.onToggleCacheShards
                        )
                    },
                    onClick = { callbacks.onToggleCacheShards(!snapshot.cacheShards) }
                )
                OneUiListRow(
                    title = "Alternative audio encoding",
                    summary = "Compatibility mode for audio capture issues",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.alternativeEncoding,
                            onCheckedChange = callbacks.onToggleAlternativeEncoding
                        )
                    },
                    onClick = { callbacks.onToggleAlternativeEncoding(!snapshot.alternativeEncoding) }
                )
                OneUiListRow(
                    title = "Show album art",
                    summary = "Fetch cover artwork for recognised songs",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.showAlbumArt,
                            onCheckedChange = callbacks.onToggleShowAlbumArt
                        )
                    },
                    onClick = { callbacks.onToggleShowAlbumArt(!snapshot.showAlbumArt) }
                )
                OneUiListRow(
                    title = "Enable engine logging",
                    summary = "Write detailed recognition logs to logcat",
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.enableLogging,
                            onCheckedChange = callbacks.onToggleLogging
                        )
                    },
                    onClick = { callbacks.onToggleLogging(!snapshot.enableLogging) }
                )
            }
        }

        // 5. Backup & History
        item(key = "settings-backup") {
            OneUiSectionLabel("Backup & History")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Periodic history backup",
                    summary = "Automatically back up recognised song history",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.periodicBackupEnabled,
                            onCheckedChange = callbacks.onTogglePeriodicBackup
                        )
                    },
                    onClick = { callbacks.onTogglePeriodicBackup(!snapshot.periodicBackupEnabled) }
                )
                OneUiListRow(
                    title = "Backup frequency",
                    value = stringResource(snapshot.periodicBackupInterval.title),
                    summary = "Tap to cycle Daily / Weekly / Monthly",
                    onClick = callbacks.onCycleBackupInterval
                )
                OneUiListRow(
                    title = "History summary window",
                    value = "${snapshot.historySummaryDays} days",
                    summary = "Tap to cycle 7 / 14 / 30 / 60 / 90 days",
                    showDivider = false,
                    onClick = callbacks.onCycleHistorySummaryDays
                )
            }
        }

        // 6. Root & System
        item(key = "settings-system") {
            OneUiSectionLabel("Root & System")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Shizuku privilege level",
                    value = when {
                        rootStatus.shizukuIsRoot -> "Root (uid 0)"
                        rootStatus.shizukuConnected -> "Shell (uid 2000)"
                        else -> "Disconnected"
                    },
                    summary = if (rootStatus.directSuAvailable && !rootStatus.shizukuIsRoot) {
                        "Tap to restart Shizuku with root access"
                    } else {
                        "KernelSU / Magisk / Shizuku bridge"
                    },
                    leadingIcon = painterResource(R.drawable.oui_ic_category_security_privacy),
                    leadingCircleColor = if (rootStatus.shizukuIsRoot) c.positive else c.warning,
                    onClick = if (rootStatus.directSuAvailable) callbacks.onRestartShizukuRoot else null
                )
                OneUiListRow(
                    title = "Battery optimisation",
                    summary = "Set to Unrestricted so One UI keeps listening active",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_ab_power_mtrl),
                    leadingCircleColor = Color(0xFF25B871),
                    onClick = callbacks.onOpenBatterySettings
                )
                OneUiListRow(
                    title = "Notifications",
                    summary = "Manage Now Playing notification channels",
                    leadingIcon = painterResource(R.drawable.oui_ic_quick_settings),
                    leadingCircleColor = c.accent,
                    showDivider = false,
                    onClick = callbacks.onOpenNotificationSettings
                )
            }
        }

        // 7. About (clean — no PayPal, no Kieron Quinn credits)
        item(key = "settings-about") {
            OneUiSectionLabel("About")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Now Playing",
                    value = "com.deang.Nowplaying",
                    summary = "Version ${BuildConfig.VERSION_NAME} • Android 17 (API 37) • One UI 9",
                    leadingIcon = painterResource(R.drawable.oui_ic_info),
                    leadingCircleColor = c.accent
                )
                OneUiListRow(
                    title = "Open source licences",
                    summary = "GPL-3.0 & third-party library licences",
                    showDivider = false,
                    onClick = callbacks.onOpenLicences
                )
            }
        }
    }

    if (showCountryPicker) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showCountryPicker = false },
            sheetState = sheetState,
            shape = OneUiShapes.Panel,
            containerColor = c.surface,
            tonalElevation = 0.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Database country", style = OneUi.type.sectionHeader, color = c.onSurface)
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(360.dp)
                ) {
                    item {
                        OneUiCardGroup {
                            val countries = ShardCountry.values()
                            countries.forEachIndexed { idx, country ->
                                OneUiListRow(
                                    title = stringResource(country.countryName),
                                    value = if (country.code.equals(snapshot.countryCode, ignoreCase = true)) "Selected" else null,
                                    showDivider = idx < countries.lastIndex,
                                    onClick = {
                                        callbacks.onSelectCountry(country.code)
                                        showCountryPicker = false
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun formatMinutes(totalMinutes: Long): String {
    val h = (totalMinutes / 60) % 24
    val m = totalMinutes % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}
