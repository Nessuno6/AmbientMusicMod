package com.deang.nowplaying.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.deang.nowplaying.ui.oneui.OneUi
import com.deang.nowplaying.ui.oneui.OneUiAction
import com.deang.nowplaying.ui.oneui.OneUiCapsuleButton
import com.deang.nowplaying.ui.oneui.OneUiCardGroup
import com.deang.nowplaying.ui.oneui.OneUiHeroScaffold
import com.deang.nowplaying.ui.oneui.OneUiListRow
import com.deang.nowplaying.ui.oneui.OneUiSectionLabel
import com.deang.nowplaying.ui.oneui.OneUiTextButton
import com.deang.nowplaying.utils.AlbumArtThumbnail
import com.kieronquinn.app.ambientmusicmod.R
import com.kieronquinn.app.ambientmusicmod.model.settings.BannerMessage
import com.kieronquinn.app.ambientmusicmod.repositories.RecognitionRepository.RecognitionState
import com.kieronquinn.app.ambientmusicmod.repositories.RemoteSettingsRepository.SettingsState
import com.kieronquinn.app.pixelambientmusic.model.RecognitionFailureReason
import dev.chrisbanes.haze.HazeState

@Composable
fun NowPlayingHubScreen(
    settingsState: SettingsState?,
    rootStatus: RootStatus,
    recognitionState: RecognitionState?,
    accessibilityEnabled: Boolean,
    historyCount: Int,
    latestSong: HistorySong? = null,
    hazeState: HazeState,
    bottomBar: (@Composable (Modifier) -> Unit)?,
    onToggleMain: (Boolean) -> Unit,
    onToggleOnDemand: (Boolean) -> Unit,
    onRecogniseOffline: () -> Unit,
    onRecogniseOnDemand: () -> Unit,
    onRestartShizukuRoot: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccessibility: () -> Unit
) {
    val c = OneUi.colors
    val available = settingsState as? SettingsState.Available
    val isEnabled = available?.mainEnabled == true

    val subtitle = when {
        settingsState == null -> "Connecting to Now Playing…"
        settingsState is SettingsState.NoShizuku -> "Shizuku not connected"
        settingsState is SettingsState.NoPAM -> "Now Playing engine not installed"
        available != null && available.mainEnabled -> {
            when (available.bannerMessage) {
                is BannerMessage.AppUsingDeviceAudio -> "Paused • Device playing audio"
                else -> if (rootStatus.shizukuIsRoot) "Listening offline • Root active"
                        else "Listening offline • Shell mode"
            }
        }
        else -> "Paused"
    }

    OneUiHeroScaffold(
        title = "Now Playing",
        subtitle = subtitle,
        actions = listOf(
            OneUiAction(
                icon = painterResource(R.drawable.oui_tw_ic_ab_setting_mtrl),
                label = "Settings",
                onClick = onOpenSettings
            )
        ),
        upIcon = painterResource(R.drawable.oui_fallback_expand_less),
        hazeState = hazeState,
        bottomBar = bottomBar
    ) {
        // Master toggle card
        item(key = "master-toggle") {
            OneUiCardGroup {
                OneUiListRow(
                    title = "Identify songs playing nearby",
                    summary = if (isEnabled) "Automatically recognises songs offline" else "Turn on to start listening",
                    leadingIcon = painterResource(R.drawable.oui_ic_audio_media_note_solid),
                    leadingCircleColor = c.accent,
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = isEnabled,
                            enabled = available != null,
                            onCheckedChange = onToggleMain
                        )
                    },
                    onClick = { if (available != null) onToggleMain(!isEnabled) }
                )
            }
        }

        // Live recognition & last song card
        item(key = "recognition-section") {
            OneUiSectionLabel("Recognition")
            OneUiCardGroup {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    val lastSong = available?.lastRecognisedSong
                    val statusHeadline = when (recognitionState) {
                        is RecognitionState.Recording -> "Listening to audio…"
                        is RecognitionState.Recognising -> "Matching song…"
                        is RecognitionState.Recognised -> recognitionState.recognitionResult.trackName
                        is RecognitionState.Failed -> {
                            if (recognitionState.recognitionFailure.failureReason is RecognitionFailureReason.SkippedMusicPlaying) {
                                "Paused — device is playing audio"
                            } else {
                                "No match found"
                            }
                        }
                        is RecognitionState.Error -> "Recognition error (${recognitionState.errorReason.name})"
                        null -> lastSong?.track ?: "Ready to listen"
                    }
                    val statusSub = when (recognitionState) {
                        is RecognitionState.Recording -> "Keep your phone near the music"
                        is RecognitionState.Recognising -> "Checking offline fingerprint database"
                        is RecognitionState.Recognised -> recognitionState.recognitionResult.artist
                        is RecognitionState.Failed -> {
                            if (recognitionState.recognitionFailure.failureReason is RecognitionFailureReason.SkippedMusicPlaying) {
                                "Songs aren't recognised while your phone is playing audio"
                            } else {
                                "Try again closer to the speaker"
                            }
                        }
                        is RecognitionState.Error -> "Check Shizuku / Root status below"
                        null -> if (lastSong != null) {
                            val rel = DateUtils.getRelativeTimeSpanString(lastSong.timestamp)
                            "${lastSong.artist} • $rel"
                        } else {
                            "Tap below to identify a song right now"
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val activeRecognised = recognitionState as? RecognitionState.Recognised
                        val artTrack = activeRecognised?.recognitionResult?.trackName ?: latestSong?.title
                        val artArtist = activeRecognised?.recognitionResult?.artist ?: latestSong?.artist
                        val artSpotifyUrl = activeRecognised?.recognitionResult?.players
                            ?.firstOrNull { it.contains("spotify.com", ignoreCase = true) }
                        if (!artTrack.isNullOrBlank()) {
                            AlbumArtThumbnail(
                                track = artTrack,
                                artist = artArtist.orEmpty(),
                                fallbackColor = c.accent,
                                size = 48.dp,
                                spotifyUrl = artSpotifyUrl
                            )
                        } else {
                            Box(
                                Modifier.size(48.dp).background(c.accent.copy(alpha = 0.14f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painterResource(R.drawable.oui_ic_notifications_sound),
                                    contentDescription = null,
                                    tint = c.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(statusHeadline, style = OneUi.type.listPrimary, color = c.onSurface)
                            Spacer(Modifier.height(2.dp))
                            Text(statusSub, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OneUiCapsuleButton(
                            text = "Recognise",
                            enabled = isEnabled,
                            modifier = Modifier.weight(1f),
                            onClick = onRecogniseOffline
                        )
                        OneUiCapsuleButton(
                            text = "On Demand",
                            enabled = isEnabled,
                            modifier = Modifier.weight(1f),
                            onClick = onRecogniseOnDemand
                        )
                    }
                }
            }
        }

        // Root & Shizuku service status card
        item(key = "root-section") {
            OneUiSectionLabel("Root & Service")
            OneUiCardGroup {
                val shizukuTitle = when {
                    rootStatus.checking -> "Checking Shizuku & Root…"
                    rootStatus.shizukuIsRoot -> "Shizuku running as Root (uid 0)"
                    rootStatus.shizukuConnected -> "Shizuku running as Shell (uid 2000)"
                    else -> "Shizuku not running"
                }
                val shizukuSummary = when {
                    rootStatus.shizukuIsRoot -> "Full root features enabled (On Demand & Lock Screen)"
                    rootStatus.directSuAvailable -> "Direct root (su) detected — tap below to elevate Shizuku"
                    rootStatus.shizukuConnected -> "Offline recognition active via ADB Shizuku"
                    else -> "Start Shizuku via Root or Wireless Debugging"
                }
                val badgeColor = when {
                    rootStatus.shizukuIsRoot -> c.positive
                    rootStatus.shizukuConnected -> c.warning
                    else -> c.negative
                }
                OneUiListRow(
                    title = shizukuTitle,
                    summary = shizukuSummary,
                    leadingIcon = painterResource(R.drawable.oui_ic_category_security_privacy),
                    leadingCircleColor = badgeColor,
                    showDivider = rootStatus.directSuAvailable && !rootStatus.shizukuIsRoot,
                    onClick = if (rootStatus.directSuAvailable && !rootStatus.shizukuIsRoot) onRestartShizukuRoot else null
                )
                if (rootStatus.directSuAvailable && !rootStatus.shizukuIsRoot) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OneUiTextButton(
                            text = "Restart Shizuku as Root",
                            onClick = onRestartShizukuRoot
                        )
                    }
                }
            }
        }

        // Quick navigation & toggles
        item(key = "quick-section") {
            OneUiSectionLabel("Library & Display")
            OneUiCardGroup {
                OneUiListRow(
                    title = "Song history",
                    value = if (historyCount > 0) "$historyCount songs" else null,
                    summary = if (historyCount == 0) "Recognised songs appear here" else null,
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_audio_alarm_mtrl),
                    leadingCircleColor = Color(0xFF7B61FF),
                    onClick = onOpenHistory
                )
                OneUiListRow(
                    title = "Lock screen overlay",
                    value = if (accessibilityEnabled) "Enabled" else null,
                    summary = if (!accessibilityEnabled) "Tap to enable Accessibility service" else "Showing recognised tracks on lock screen",
                    leadingIcon = painterResource(R.drawable.oui_tw_ic_audio_accessibility_mtrl),
                    leadingCircleColor = Color(0xFF25B871),
                    onClick = onOpenAccessibility
                )
                OneUiListRow(
                    title = "On Demand search",
                    summary = "Use Google Assistant for songs not in offline DB",
                    leadingIcon = painterResource(R.drawable.oui_list_ic_av_music_studio_5),
                    leadingCircleColor = Color(0xFFF59E1B),
                    showDivider = false,
                    trailing = {
                        OneUiSwitch(
                            checked = available?.onDemandEnabled == true,
                            enabled = available != null,
                            onCheckedChange = onToggleOnDemand
                        )
                    },
                    onClick = { if (available != null) onToggleOnDemand(available.onDemandEnabled != true) }
                )
            }
        }
    }
}
