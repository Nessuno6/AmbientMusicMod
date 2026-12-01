package com.deang.nowplaying.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.kieronquinn.app.ambientmusicmod.BuildConfig
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.repositories.SettingsRepository.RecognitionPeriod
import dev.chrisbanes.haze.HazeState

data class SettingsSnapshot(
    val period: RecognitionPeriod = RecognitionPeriod.MINUTES_1,
    val adaptivePeriod: Boolean = true,
    val triggerWhenScreenOn: Boolean = false,
    val lockscreenEnhanced: Boolean = false,
    val lockscreenShadow: Boolean = true,
    val lockscreenOwnerInfo: Boolean = false,
    val lockscreenYPos: Int = 0,
    val autoDbUpdates: Boolean = true,
    val requireWifi: Boolean = true,
    val requireCharging: Boolean = false,
    val alternativeEncoding: Boolean = false,
    val countryCode: String = "Auto"
)

@Composable
fun SettingsScreen(
    snapshot: SettingsSnapshot,
    rootStatus: RootStatus,
    accessibilityEnabled: Boolean,
    hazeState: HazeState,
    bottomBar: (@Composable (Modifier) -> Unit)?,
    onCyclePeriod: () -> Unit,
    onToggleAdaptive: (Boolean) -> Unit,
    onToggleScreenOn: (Boolean) -> Unit,
    onToggleAlternativeEncoding: (Boolean) -> Unit,
    onToggleLockscreenEnhanced: (Boolean) -> Unit,
    onToggleLockscreenShadow: (Boolean) -> Unit,
    onToggleOwnerInfo: (Boolean) -> Unit,
    onChangeYPos: (Int) -> Unit,
    onToggleAutoDb: (Boolean) -> Unit,
    onToggleRequireWifi: (Boolean) -> Unit,
    onToggleRequireCharging: (Boolean) -> Unit,
    onRestartShizukuRoot: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenLicences: () -> Unit
) {
    val c = OneUi.colors

    OneUiHeroScaffold(
        title = "Settings",
        subtitle = "com.deang.Nowplaying",
        actions = emptyList(),
        upIcon = painterResource(R.drawable.oui_fallback_expand_less),
        hazeState = hazeState,
        bottomBar = bottomBar
    ) {
        // Recognition settings
        item(key = "settings-recognition") {
            OneUiSectionLabel("Recognition")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Recognition interval",
                    value = stringResource(snapshot.period.title),
                    summary = "Tap to cycle listening interval",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_audio_alarm_mtrl),
                    leadingCircleColor = c.accent,
                    onClick = onCyclePeriod
                )
                OneUiListRow(
                    title = "Adaptive interval",
                    summary = "Slow down polling when no music is playing",
                    leadingIcon = painterResource(R.drawable.oui_ic_category_sound),
                    leadingCircleColor = Color(0xFF7B61FF),
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.adaptivePeriod,
                            onCheckedChange = onToggleAdaptive
                        )
                    },
                    onClick = { onToggleAdaptive(!snapshot.adaptivePeriod) }
                )
                OneUiListRow(
                    title = "Recognise when screen is on",
                    summary = "Continue background checks while using your phone",
                    leadingIcon = painterResource(R.drawable.oui_ic_notifications_sound),
                    leadingCircleColor = Color(0xFF25B871),
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.triggerWhenScreenOn,
                            onCheckedChange = onToggleScreenOn
                        )
                    },
                    onClick = { onToggleScreenOn(!snapshot.triggerWhenScreenOn) }
                )
                OneUiListRow(
                    title = "Alternative audio encoding",
                    summary = "Compatibility mode for devices with audio capture issues",
                    leadingIcon = painterResource(R.drawable.oui_list_ic_av_music_studio_5),
                    leadingCircleColor = Color(0xFFF59E1B),
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.alternativeEncoding,
                            onCheckedChange = onToggleAlternativeEncoding
                        )
                    },
                    onClick = { onToggleAlternativeEncoding(!snapshot.alternativeEncoding) }
                )
            }
        }

        // Lock screen settings
        item(key = "settings-lockscreen") {
            OneUiSectionLabel("Lock screen")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Lock screen overlay service",
                    value = if (accessibilityEnabled) "Enabled" else "Off",
                    summary = "Opens Android Accessibility settings",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_audio_accessibility_mtrl),
                    leadingCircleColor = Color(0xFF25B871),
                    onClick = onOpenAccessibility
                )
                OneUiListRow(
                    title = "Enhanced lock screen overlay",
                    summary = "Keep recognised song visible on lock screen & AOD",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.lockscreenEnhanced,
                            onCheckedChange = onToggleLockscreenEnhanced
                        )
                    },
                    onClick = { onToggleLockscreenEnhanced(!snapshot.lockscreenEnhanced) }
                )
                OneUiListRow(
                    title = "Overlay text shadow",
                    summary = "Improves readability over bright wallpapers",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.lockscreenShadow,
                            onCheckedChange = onToggleLockscreenShadow
                        )
                    },
                    onClick = { onToggleLockscreenShadow(!snapshot.lockscreenShadow) }
                )
                OneUiListRow(
                    title = "Lock screen owner info (Root)",
                    summary = if (rootStatus.shizukuIsRoot) "Display song via system owner info" else "Requires Shizuku running as Root",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.lockscreenOwnerInfo,
                            enabled = rootStatus.shizukuIsRoot,
                            onCheckedChange = onToggleOwnerInfo
                        )
                    },
                    onClick = if (rootStatus.shizukuIsRoot) {
                        { onToggleOwnerInfo(!snapshot.lockscreenOwnerInfo) }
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
                        onValueChange = { onChangeYPos(it.toInt()) },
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

        // Database settings
        item(key = "settings-database") {
            OneUiSectionLabel("Offline song database")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Database region",
                    value = snapshot.countryCode,
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                    leadingCircleColor = c.accent
                )
                OneUiListRow(
                    title = "Automatic database updates",
                    summary = "Keep the offline song fingerprint catalog up to date",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.autoDbUpdates,
                            onCheckedChange = onToggleAutoDb
                        )
                    },
                    onClick = { onToggleAutoDb(!snapshot.autoDbUpdates) }
                )
                OneUiListRow(
                    title = "Download on Wi-Fi only",
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.requireWifi,
                            onCheckedChange = onToggleRequireWifi
                        )
                    },
                    onClick = { onToggleRequireWifi(!snapshot.requireWifi) }
                )
                OneUiListRow(
                    title = "Download only while charging",
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.requireCharging,
                            onCheckedChange = onToggleRequireCharging
                        )
                    },
                    onClick = { onToggleRequireCharging(!snapshot.requireCharging) }
                )
            }
        }

        // Root & system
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
                    onClick = if (rootStatus.directSuAvailable) onRestartShizukuRoot else null
                )
                OneUiListRow(
                    title = "Battery optimisation",
                    summary = "Set to Unrestricted so One UI keeps listening active",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_ab_power_mtrl),
                    leadingCircleColor = Color(0xFF25B871),
                    onClick = onOpenBatterySettings
                )
                OneUiListRow(
                    title = "Notifications",
                    summary = "Manage Now Playing notification channels",
                    leadingIcon = painterResource(R.drawable.oui_ic_quick_settings),
                    leadingCircleColor = c.accent,
                    showDivider = false,
                    onClick = onOpenNotificationSettings
                )
            }
        }

        // About (clean — no PayPal, no third-party donation/social links)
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
                    onClick = onOpenLicences
                )
            }
        }
    }
}
