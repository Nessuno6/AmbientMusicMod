package com.kieronquinn.app.ambientmusicmod.utils.audio

import android.media.AudioAttributes
import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceAudioPlaybackMonitorTest {

    @Test
    fun `suppresses when music is actively playing and audible`() {
        assertTrue(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = true,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = true,
                alarmStreamAudible = true,
                ringStreamAudible = true,
                activeConfigs = emptyList()
            )
        )
    }

    @Test
    fun `does not suppress when music stream is muted`() {
        assertFalse(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = true,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = false,
                alarmStreamAudible = true,
                ringStreamAudible = true,
                activeConfigs = listOf(
                    PlaybackConfigSnapshot(
                        usage = AudioAttributes.USAGE_MEDIA,
                        contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
                        isActive = true
                    )
                )
            )
        )
    }

    @Test
    fun `suppresses when active media playback configuration is present`() {
        assertTrue(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = true,
                alarmStreamAudible = true,
                ringStreamAudible = true,
                activeConfigs = listOf(
                    PlaybackConfigSnapshot(
                        usage = AudioAttributes.USAGE_MEDIA,
                        contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
                        isActive = true
                    )
                )
            )
        )
    }

    @Test
    fun `ignores paused or idle playback configurations`() {
        assertFalse(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = true,
                alarmStreamAudible = true,
                ringStreamAudible = true,
                activeConfigs = listOf(
                    PlaybackConfigSnapshot(
                        usage = AudioAttributes.USAGE_MEDIA,
                        contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
                        isActive = false
                    )
                )
            )
        )
    }

    @Test
    fun `ignores UI sonification clicks and short notifications`() {
        assertFalse(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = true,
                alarmStreamAudible = true,
                ringStreamAudible = true,
                activeConfigs = listOf(
                    PlaybackConfigSnapshot(
                        usage = AudioAttributes.USAGE_ASSISTANCE_SONIFICATION,
                        contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION,
                        isActive = true
                    ),
                    PlaybackConfigSnapshot(
                        usage = AudioAttributes.USAGE_NOTIFICATION,
                        contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION,
                        isActive = true
                    )
                )
            )
        )
    }

    @Test
    fun `suppresses during voice communication and ringtone modes`() {
        assertTrue(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_IN_COMMUNICATION,
                musicStreamAudible = false,
                alarmStreamAudible = false,
                ringStreamAudible = false,
                activeConfigs = emptyList()
            )
        )
        assertTrue(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_RINGTONE,
                musicStreamAudible = false,
                alarmStreamAudible = false,
                ringStreamAudible = true,
                activeConfigs = emptyList()
            )
        )
    }

    @Test
    fun `suppresses audible alarm and game playback`() {
        assertTrue(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = false,
                alarmStreamAudible = true,
                ringStreamAudible = false,
                activeConfigs = listOf(
                    PlaybackConfigSnapshot(
                        usage = AudioAttributes.USAGE_ALARM,
                        contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
                        isActive = true
                    )
                )
            )
        )
        assertTrue(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = true,
                alarmStreamAudible = false,
                ringStreamAudible = false,
                activeConfigs = listOf(
                    PlaybackConfigSnapshot(
                        usage = AudioAttributes.USAGE_GAME,
                        contentType = AudioAttributes.CONTENT_TYPE_UNKNOWN,
                        isActive = true
                    )
                )
            )
        )
    }

    @Test
    fun `does not suppress when phone is idle and external music plays`() {
        assertFalse(
            DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
                isMusicActive = false,
                audioMode = AudioManager.MODE_NORMAL,
                musicStreamAudible = true,
                alarmStreamAudible = true,
                ringStreamAudible = true,
                activeConfigs = emptyList()
            )
        )
    }

    @Test
    fun `treats started and anonymized unknown player states as active`() {
        assertTrue(DeviceAudioPlaybackPolicy.isPlayerStateActive(2))   // PLAYER_STATE_STARTED
        assertTrue(DeviceAudioPlaybackPolicy.isPlayerStateActive(-1))  // PLAYER_STATE_UNKNOWN (anonymized)
        assertFalse(DeviceAudioPlaybackPolicy.isPlayerStateActive(0))  // PLAYER_STATE_RELEASED
        assertFalse(DeviceAudioPlaybackPolicy.isPlayerStateActive(1))  // PLAYER_STATE_IDLE
        assertFalse(DeviceAudioPlaybackPolicy.isPlayerStateActive(3))  // PLAYER_STATE_PAUSED
        assertFalse(DeviceAudioPlaybackPolicy.isPlayerStateActive(4))  // PLAYER_STATE_STOPPED
    }

    @Test
    fun `recognition session tracks playback detected mid-recording`() {
        val session = DeviceAudioPlaybackMonitor.RecognitionSession(initialPlaybackDetected = false)
        assertFalse(session.wasPlaybackDetected())
        session.markPlaybackDetected()
        assertTrue(session.wasPlaybackDetected())
    }
}
