package com.deang.nowplaying.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.deang.nowplaying.utils.GitHubUpdater
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deang.nowplaying.ui.oneui.OneUi
import com.deang.nowplaying.ui.oneui.OneUiCapsuleButton
import com.deang.nowplaying.ui.oneui.OneUiCardGroup
import com.deang.nowplaying.ui.oneui.OneUiHeroScaffold
import com.deang.nowplaying.ui.oneui.OneUiListRow
import com.deang.nowplaying.ui.oneui.OneUiSectionLabel
import com.deang.nowplaying.ui.oneui.OneUiShapes
import com.deang.nowplaying.ui.oneui.oneUiGlass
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
    // Lock Screen & Widgets
    val showInNowBar: Boolean = false,
    val widgetShowAlbumArt: Boolean = true,
    val widgetNoBackground: Boolean = false,
    val lockscreenStyle: LockscreenOverlayStyle = LockscreenOverlayStyle.NEW,
    val lockscreenEnhanced: Boolean = false,
    val lockscreenTextColour: OverlayTextColour = OverlayTextColour.AUTOMATIC,
    val lockscreenShadow: Boolean = true,
    val lockscreenClicked: LockscreenOnTrackClicked = LockscreenOnTrackClicked.ASSISTANT,
    val lockscreenOwnerInfo: Boolean = false,
    val lockscreenOwnerInfoNote: Boolean = true,
    val lockscreenOwnerInfoFallback: String = "",
    val lockscreenYPos: Int = 0,
    // Database & Country
    val primaryCountryCode: String = "",
    val resolvedPrimaryCountry: ShardCountry = ShardCountry.US,
    val extraCountries: List<ShardCountry> = emptyList(),
    val shardTrackCount: Int = 0,
    val autoDbUpdates: Boolean = true,
    val requireWifi: Boolean = true,
    val requireCharging: Boolean = false,
    // Backup & History
    val periodicBackupEnabled: Boolean = false,
    val periodicBackupInterval: PeriodicBackupInterval = PeriodicBackupInterval.WEEKLY,
    val historySummaryDays: Int = 30
)

data class SettingsCallbacks(
    val onSelectPeriod: (RecognitionPeriod) -> Unit,
    val onToggleAdaptive: (Boolean) -> Unit,
    val onSelectBuffer: (RecognitionBuffer) -> Unit,
    val onToggleScreenOn: (Boolean) -> Unit,
    val onToggleAutoOpenSpotify: (Boolean) -> Unit,
    val onToggleOnDemandVibrate: (Boolean) -> Unit,
    val onToggleOnDemandLockscreen: (Boolean) -> Unit,
    val onToggleBedtime: (Boolean) -> Unit,
    val onChangeBedtimeStart: (Long) -> Unit,
    val onChangeBedtimeEnd: (Long) -> Unit,
    val onChangeGain: (Float) -> Unit,
    val onToggleSmallCores: (Boolean) -> Unit,
    val onToggleCacheShards: (Boolean) -> Unit,
    val onToggleAlternativeEncoding: (Boolean) -> Unit,
    val onToggleShowAlbumArt: (Boolean) -> Unit,
    val onToggleLogging: (Boolean) -> Unit,
    val onClearAlbumArtCache: () -> Unit,
    val onForceSyncDatabase: () -> Unit,
    val onToggleShowInNowBar: (Boolean) -> Unit,
    val onToggleWidgetShowAlbumArt: (Boolean) -> Unit,
    val onToggleWidgetNoBackground: (Boolean) -> Unit,
    val onSelectLockscreenStyle: (LockscreenOverlayStyle) -> Unit,
    val onToggleLockscreenEnhanced: (Boolean) -> Unit,
    val onSelectLockscreenTextColour: (OverlayTextColour) -> Unit,
    val onToggleLockscreenShadow: (Boolean) -> Unit,
    val onSelectLockscreenClicked: (LockscreenOnTrackClicked) -> Unit,
    val onToggleOwnerInfo: (Boolean) -> Unit,
    val onToggleOwnerInfoNote: (Boolean) -> Unit,
    val onChangeOwnerInfoFallback: (String) -> Unit,
    val onChangeYPos: (Int) -> Unit,
    val onSelectPrimaryCountry: (ShardCountry?) -> Unit,
    val onToggleExtraCountry: (ShardCountry) -> Unit,
    val onToggleAutoDb: (Boolean) -> Unit,
    val onToggleRequireWifi: (Boolean) -> Unit,
    val onToggleRequireCharging: (Boolean) -> Unit,
    val onTogglePeriodicBackup: (Boolean) -> Unit,
    val onSelectBackupInterval: (PeriodicBackupInterval) -> Unit,
    val onSelectHistorySummaryDays: (Int) -> Unit,
    val onRestartShizukuRoot: () -> Unit,
    val onOpenAccessibility: () -> Unit,
    val onOpenBatterySettings: () -> Unit,
    val onOpenNotificationSettings: () -> Unit,
    val onOpenLicences: () -> Unit,
    val onOpenDatabaseBrowser: () -> Unit
)

private enum class ActiveSheet {
    PRIMARY_COUNTRY,
    EXTRA_COUNTRIES,
    PERIOD,
    BUFFER,
    OVERLAY_STYLE,
    OVERLAY_COLOUR,
    OVERLAY_CLICKED,
    OWNER_INFO_FALLBACK,
    BACKUP_INTERVAL,
    HISTORY_DAYS,
    GITHUB_UPDATE
}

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
    val context = LocalContext.current
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }

    val primaryCountryLabel = if (snapshot.primaryCountryCode.isBlank()) {
        "Automatic (${stringResource(snapshot.resolvedPrimaryCountry.countryName)})"
    } else {
        stringResource(snapshot.resolvedPrimaryCountry.countryName)
    }

    val extraCountriesLabel = if (snapshot.extraCountries.isEmpty()) {
        "None"
    } else {
        snapshot.extraCountries.joinToString(", ") { context.getString(it.countryName) }
    }

    OneUiHeroScaffold(
        title = "Settings",
        subtitle = "com.deang.Nowplaying",
        actions = emptyList(),
        upIcon = painterResource(R.drawable.oui_fallback_expand_less),
        hazeState = hazeState,
        bottomBar = bottomBar
    ) {
        // 1. Recognition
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
                    summary = "How often automatic recognition runs",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_audio_alarm_mtrl),
                    leadingCircleColor = c.accent,
                    onClick = { activeSheet = ActiveSheet.PERIOD }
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
                    onClick = { activeSheet = ActiveSheet.BUFFER }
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
                    summary = "Pause automatic recognition during set hours",
                    showDivider = snapshot.bedtimeEnabled,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.bedtimeEnabled,
                            onCheckedChange = callbacks.onToggleBedtime
                        )
                    },
                    onClick = { callbacks.onToggleBedtime(!snapshot.bedtimeEnabled) }
                )
                if (snapshot.bedtimeEnabled) {
                    OneUiListRow(
                        title = "Bedtime start",
                        value = formatMinutes(snapshot.bedtimeStartMinutes),
                        onClick = {
                            val h = ((snapshot.bedtimeStartMinutes / 60) % 24).toInt()
                            val m = (snapshot.bedtimeStartMinutes % 60).toInt()
                            TimePickerDialog(context, { _, hour, min ->
                                callbacks.onChangeBedtimeStart(hour * 60L + min)
                            }, h, m, true).show()
                        }
                    )
                    OneUiListRow(
                        title = "Bedtime end",
                        value = formatMinutes(snapshot.bedtimeEndMinutes),
                        showDivider = false,
                        onClick = {
                            val h = ((snapshot.bedtimeEndMinutes / 60) % 24).toInt()
                            val m = (snapshot.bedtimeEndMinutes % 60).toInt()
                            TimePickerDialog(context, { _, hour, min ->
                                callbacks.onChangeBedtimeEnd(hour * 60L + min)
                            }, h, m, true).show()
                        }
                    )
                }
            }
        }

        // 2. Offline Song Database & Countries
        item(key = "settings-database") {
            OneUiSectionLabel("Offline song database")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Primary country",
                    value = primaryCountryLabel,
                    summary = if (snapshot.shardTrackCount > 0) {
                        "${snapshot.shardTrackCount} songs indexed offline"
                    } else {
                        "Choose your primary regional song database"
                    },
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                    leadingCircleColor = c.accent,
                    onClick = { activeSheet = ActiveSheet.PRIMARY_COUNTRY }
                )
                OneUiListRow(
                    title = "Extra countries",
                    value = extraCountriesLabel,
                    summary = "Select up to 2 additional country databases (${snapshot.extraCountries.size}/2)",
                    onClick = { activeSheet = ActiveSheet.EXTRA_COUNTRIES }
                )
                OneUiListRow(
                    title = "Browse downloaded databases",
                    summary = if (snapshot.shardTrackCount > 0) {
                        "View & search all ${snapshot.shardTrackCount} offline songs by database"
                    } else {
                        "Inspect all downloaded offline song databases"
                    },
                    onClick = callbacks.onOpenDatabaseBrowser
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
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.requireCharging,
                            onCheckedChange = callbacks.onToggleRequireCharging
                        )
                    },
                    onClick = { callbacks.onToggleRequireCharging(!snapshot.requireCharging) }
                )
                OneUiListRow(
                    title = "Force database download now",
                    summary = "Expedite pending JobScheduler shard downloads",
                    showDivider = false,
                    onClick = callbacks.onForceSyncDatabase
                )
            }
        }

        // 3. Home Screen Widget & Lock Screen
        item(key = "settings-widget") {
            OneUiSectionLabel("Home screen widget")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Show album art in widget",
                    summary = "Display the recognised song's album cover in home screen widgets",
                    leadingIcon = painterResource(R.drawable.oui_list_ic_av_music_studio_5),
                    leadingCircleColor = c.accent,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.widgetShowAlbumArt,
                            onCheckedChange = callbacks.onToggleWidgetShowAlbumArt
                        )
                    },
                    onClick = { callbacks.onToggleWidgetShowAlbumArt(!snapshot.widgetShowAlbumArt) }
                )
                OneUiListRow(
                    title = "No widget background",
                    summary = "Transparent home screen widget over your wallpaper",
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.widgetNoBackground,
                            onCheckedChange = callbacks.onToggleWidgetNoBackground
                        )
                    },
                    onClick = { callbacks.onToggleWidgetNoBackground(!snapshot.widgetNoBackground) }
                )
            }
        }

        // 4. Lock Screen
        item(key = "settings-lockscreen") {
            OneUiSectionLabel("Lock screen")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Show song in Now Bar",
                    summary = "Display identified song as a Live notification in Samsung Now Bar",
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                    leadingCircleColor = c.accent,
                    trailing = {
                        OneUiSwitch(
                            checked = snapshot.showInNowBar,
                            onCheckedChange = callbacks.onToggleShowInNowBar
                        )
                    },
                    onClick = { callbacks.onToggleShowInNowBar(!snapshot.showInNowBar) }
                )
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
                    onClick = { activeSheet = ActiveSheet.OVERLAY_STYLE }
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
                    onClick = { activeSheet = ActiveSheet.OVERLAY_COLOUR }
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
                    onClick = { activeSheet = ActiveSheet.OVERLAY_CLICKED }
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
                if (rootStatus.shizukuIsRoot && snapshot.lockscreenOwnerInfo) {
                    OneUiListRow(
                        title = "Owner info music note icon",
                        summary = "Prefix lock screen owner info with a music note",
                        trailing = {
                            OneUiSwitch(
                                checked = snapshot.lockscreenOwnerInfoNote,
                                onCheckedChange = callbacks.onToggleOwnerInfoNote
                            )
                        },
                        onClick = { callbacks.onToggleOwnerInfoNote(!snapshot.lockscreenOwnerInfoNote) }
                    )
                    OneUiListRow(
                        title = "Owner info fallback text",
                        value = snapshot.lockscreenOwnerInfoFallback.ifBlank { "None" },
                        summary = "Text shown when no song is playing",
                        onClick = { activeSheet = ActiveSheet.OWNER_INFO_FALLBACK }
                    )
                }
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
                    title = "Clear album art cache",
                    summary = "Remove cached artwork from the Now Playing engine",
                    onClick = callbacks.onClearAlbumArtCache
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
                    onClick = { activeSheet = ActiveSheet.BACKUP_INTERVAL }
                )
                OneUiListRow(
                    title = "History summary window",
                    value = "${snapshot.historySummaryDays} days",
                    showDivider = false,
                    onClick = { activeSheet = ActiveSheet.HISTORY_DAYS }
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

        // 7. About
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
                    title = "Update from GitHub",
                    value = "v${BuildConfig.VERSION_NAME}",
                    summary = "Check ${GitHubUpdater.REPO} for new APK releases",
                    leadingIcon = painterResource(R.drawable.oui_ic_quick_settings),
                    leadingCircleColor = c.positive,
                    onClick = { activeSheet = ActiveSheet.GITHUB_UPDATE }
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

    // One UI 9 Modal Bottom Sheets for all multi-choice / multi-select / text settings
    activeSheet?.let { sheet ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            shape = OneUiShapes.Panel,
            containerColor = c.surface,
            tonalElevation = 0.dp
        ) {
            when (sheet) {
                ActiveSheet.PRIMARY_COUNTRY -> {
                    OneUiSheetWrapper(
                        title = "Primary country",
                        subtitle = "Select your main offline song catalog"
                    ) {
                        LazyColumn(Modifier.fillMaxWidth().height(380.dp)) {
                            item {
                                OneUiCardGroup {
                                    val isAuto = snapshot.primaryCountryCode.isBlank()
                                    OneUiListRow(
                                        title = "Automatic (System default)",
                                        trailing = {
                                            RadioButton(
                                                selected = isAuto,
                                                onClick = {
                                                    callbacks.onSelectPrimaryCountry(null)
                                                    activeSheet = null
                                                },
                                                colors = RadioButtonDefaults.colors(selectedColor = c.accent)
                                            )
                                        },
                                        onClick = {
                                            callbacks.onSelectPrimaryCountry(null)
                                            activeSheet = null
                                        }
                                    )
                                    val countries = ShardCountry.values()
                                    countries.forEachIndexed { idx, country ->
                                        val selected = !isAuto && country.code.equals(snapshot.primaryCountryCode, ignoreCase = true)
                                        OneUiListRow(
                                            title = stringResource(country.countryName),
                                            showDivider = idx < countries.lastIndex,
                                            trailing = {
                                                RadioButton(
                                                    selected = selected,
                                                    onClick = {
                                                        callbacks.onSelectPrimaryCountry(country)
                                                        activeSheet = null
                                                    },
                                                    colors = RadioButtonDefaults.colors(selectedColor = c.accent)
                                                )
                                            },
                                            onClick = {
                                                callbacks.onSelectPrimaryCountry(country)
                                                activeSheet = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ActiveSheet.EXTRA_COUNTRIES -> {
                    val available = ShardCountry.values().filterNot { it == snapshot.resolvedPrimaryCountry }
                    OneUiSheetWrapper(
                        title = "Extra countries",
                        subtitle = "Select up to 2 additional catalogs (${snapshot.extraCountries.size}/2 selected)"
                    ) {
                        LazyColumn(Modifier.fillMaxWidth().height(380.dp)) {
                            item {
                                OneUiCardGroup {
                                    available.forEachIndexed { idx, country ->
                                        val checked = snapshot.extraCountries.contains(country)
                                        val canToggle = checked || snapshot.extraCountries.size < 2
                                        OneUiListRow(
                                            title = stringResource(country.countryName),
                                            summary = if (!canToggle) "Max 2 extra countries selected" else null,
                                            showDivider = idx < available.lastIndex,
                                            trailing = {
                                                Checkbox(
                                                    checked = checked,
                                                    enabled = canToggle,
                                                    onCheckedChange = { callbacks.onToggleExtraCountry(country) },
                                                    colors = CheckboxDefaults.colors(checkedColor = c.accent)
                                                )
                                            },
                                            onClick = if (canToggle) {
                                                { callbacks.onToggleExtraCountry(country) }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ActiveSheet.PERIOD -> {
                    OneUiSingleSelectSheet(
                        title = "Recognition interval",
                        options = RecognitionPeriod.values().toList(),
                        selected = snapshot.period,
                        label = { stringResource(it.title) },
                        summary = { it.content?.let { res -> stringResource(res) } },
                        onSelect = {
                            callbacks.onSelectPeriod(it)
                            activeSheet = null
                        }
                    )
                }

                ActiveSheet.BUFFER -> {
                    OneUiSingleSelectSheet(
                        title = "Recognition buffer",
                        options = RecognitionBuffer.values().toList(),
                        selected = snapshot.buffer,
                        label = { stringResource(it.title) },
                        onSelect = {
                            callbacks.onSelectBuffer(it)
                            activeSheet = null
                        }
                    )
                }

                ActiveSheet.OVERLAY_STYLE -> {
                    OneUiSingleSelectSheet(
                        title = "Overlay style",
                        options = LockscreenOverlayStyle.values().toList(),
                        selected = snapshot.lockscreenStyle,
                        label = { it.name.lowercase(Locale.ROOT).replaceFirstChar { ch -> ch.uppercase() } },
                        onSelect = {
                            callbacks.onSelectLockscreenStyle(it)
                            activeSheet = null
                        }
                    )
                }

                ActiveSheet.OVERLAY_COLOUR -> {
                    OneUiSingleSelectSheet(
                        title = "Overlay text colour",
                        options = listOf(OverlayTextColour.AUTOMATIC, OverlayTextColour.BLACK, OverlayTextColour.WHITE),
                        selected = snapshot.lockscreenTextColour,
                        label = { stringResource(it.title) },
                        summary = { stringResource(it.content) },
                        onSelect = {
                            callbacks.onSelectLockscreenTextColour(it)
                            activeSheet = null
                        }
                    )
                }

                ActiveSheet.OVERLAY_CLICKED -> {
                    OneUiSingleSelectSheet(
                        title = "When overlay track is tapped",
                        options = LockscreenOnTrackClicked.values().toList(),
                        selected = snapshot.lockscreenClicked,
                        label = { stringResource(it.title) },
                        summary = { stringResource(it.content) },
                        onSelect = {
                            callbacks.onSelectLockscreenClicked(it)
                            activeSheet = null
                        }
                    )
                }

                ActiveSheet.BACKUP_INTERVAL -> {
                    OneUiSingleSelectSheet(
                        title = "Backup frequency",
                        options = PeriodicBackupInterval.values().toList(),
                        selected = snapshot.periodicBackupInterval,
                        label = { stringResource(it.title) },
                        onSelect = {
                            callbacks.onSelectBackupInterval(it)
                            activeSheet = null
                        }
                    )
                }

                ActiveSheet.HISTORY_DAYS -> {
                    OneUiSingleSelectSheet(
                        title = "History summary window",
                        options = listOf(7, 14, 30, 60, 90),
                        selected = snapshot.historySummaryDays,
                        label = { "$it days" },
                        onSelect = {
                            callbacks.onSelectHistorySummaryDays(it)
                            activeSheet = null
                        }
                    )
                }

                ActiveSheet.OWNER_INFO_FALLBACK -> {
                    var draft by remember { mutableStateOf(snapshot.lockscreenOwnerInfoFallback) }
                    OneUiSheetWrapper(
                        title = "Owner info fallback text",
                        subtitle = "Shown on your lock screen when no song is playing"
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .oneUiGlass(hazeState, CircleShape)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                singleLine = true,
                                textStyle = OneUi.type.body.copy(color = c.onSurface),
                                cursorBrush = SolidColor(c.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        OneUiCapsuleButton(
                            text = "Save",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                callbacks.onChangeOwnerInfoFallback(draft)
                                activeSheet = null
                            }
                        )
                    }
                }

                ActiveSheet.GITHUB_UPDATE -> {
                    val sheetScope = rememberCoroutineScope()
                    var checking by remember { mutableStateOf(true) }
                    var result by remember { mutableStateOf<GitHubUpdater.UpdateResult?>(null) }
                    var downloading by remember { mutableStateOf(false) }
                    var downloadProgress by remember { mutableIntStateOf(0) }
                    var downloadError by remember { mutableStateOf<String?>(null) }

                    fun runCheck() {
                        checking = true
                        downloadError = null
                        sheetScope.launch {
                            result = GitHubUpdater.checkLatestRelease()
                            checking = false
                        }
                    }

                    LaunchedEffect(Unit) { runCheck() }

                    OneUiSheetWrapper(
                        title = "Update from GitHub",
                        subtitle = GitHubUpdater.REPO
                    ) {
                        when {
                            checking -> {
                                Text(
                                    "Checking GitHub Releases…",
                                    style = OneUi.type.body,
                                    color = c.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = c.accent,
                                    trackColor = c.surfaceContainerHigh
                                )
                            }
                            result is GitHubUpdater.UpdateResult.UpdateAvailable -> {
                                val avail = result as GitHubUpdater.UpdateResult.UpdateAvailable
                                val sizeLabel = if (avail.apkSizeBytes > 0) {
                                    String.format(Locale.US, "%.1f MB", avail.apkSizeBytes / (1024f * 1024f))
                                } else ""
                                Text(
                                    "New version available: ${avail.releaseName}" +
                                        if (sizeLabel.isNotBlank()) " ($sizeLabel)" else "",
                                    style = OneUi.type.listPrimary,
                                    color = c.onSurface
                                )
                                if (avail.notes.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        avail.notes.take(360),
                                        style = OneUi.type.listSecondary,
                                        color = c.onSurfaceVariant
                                    )
                                }
                                if (downloading) {
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        "Downloading update… $downloadProgress%",
                                        style = OneUi.type.listSecondary,
                                        color = c.accent
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { downloadProgress / 100f },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = c.accent,
                                        trackColor = c.surfaceContainerHigh
                                    )
                                }
                                if (downloadError != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        downloadError.orEmpty(),
                                        style = OneUi.type.listSecondary,
                                        color = c.negative
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                                if (avail.apkUrl != null) {
                                    OneUiCapsuleButton(
                                        text = if (downloading) "Downloading…" else "Download & install APK",
                                        enabled = !downloading,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            downloading = true
                                            downloadProgress = 0
                                            downloadError = null
                                            sheetScope.launch {
                                                val res = GitHubUpdater.downloadAndInstall(
                                                    context = context,
                                                    apkUrl = avail.apkUrl,
                                                    apkName = avail.apkName ?: "nowplaying-${avail.tagName}.apk",
                                                    onProgress = { downloadProgress = it }
                                                )
                                                downloading = false
                                                res.onFailure { downloadError = it.message ?: "Download failed" }
                                            }
                                        }
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                OneUiCapsuleButton(
                                    text = "Open on GitHub",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { GitHubUpdater.openReleasesPage(context, avail.htmlUrl) }
                                )
                            }
                            result is GitHubUpdater.UpdateResult.UpToDate -> {
                                val up = result as GitHubUpdater.UpdateResult.UpToDate
                                Text(
                                    "You're up to date (${up.currentVersion}).",
                                    style = OneUi.type.listPrimary,
                                    color = c.positive
                                )
                                Spacer(Modifier.height(14.dp))
                                OneUiCapsuleButton(
                                    text = "Open GitHub releases",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { GitHubUpdater.openReleasesPage(context, up.htmlUrl) }
                                )
                            }
                            result is GitHubUpdater.UpdateResult.NoReleases -> {
                                Text(
                                    "No GitHub releases published yet for ${GitHubUpdater.REPO}.",
                                    style = OneUi.type.body,
                                    color = c.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                OneUiCapsuleButton(
                                    text = "Open GitHub releases",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { GitHubUpdater.openReleasesPage(context) }
                                )
                            }
                            result is GitHubUpdater.UpdateResult.Error -> {
                                val err = result as GitHubUpdater.UpdateResult.Error
                                Text(
                                    "Could not check for updates: ${err.message}",
                                    style = OneUi.type.body,
                                    color = c.negative
                                )
                                Spacer(Modifier.height(14.dp))
                                OneUiCapsuleButton(
                                    text = "Try again",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { runCheck() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OneUiSheetWrapper(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    val c = OneUi.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = OneUi.type.sectionHeader, color = c.onSurface)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
        }
        Spacer(Modifier.height(14.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun <T> OneUiSingleSelectSheet(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    summary: (@Composable (T) -> String?)? = null,
    onSelect: (T) -> Unit
) {
    val c = OneUi.colors
    OneUiSheetWrapper(title = title) {
        OneUiCardGroup {
            options.forEachIndexed { idx, opt ->
                val isSelected = opt == selected
                OneUiListRow(
                    title = label(opt),
                    summary = summary?.invoke(opt),
                    showDivider = idx < options.lastIndex,
                    trailing = {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelect(opt) },
                            colors = RadioButtonDefaults.colors(selectedColor = c.accent)
                        )
                    },
                    onClick = { onSelect(opt) }
                )
            }
        }
    }
}

private fun formatMinutes(totalMinutes: Long): String {
    val h = (totalMinutes / 60) % 24
    val m = totalMinutes % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}
