package com.kieronquinn.app.ambientmusicmod.utils.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Monitors whether the device itself is actively playing audible media/audio (e.g. Spotify,
 * YouTube, TikTok, games, alarms, ringtones, or VoIP calls) so Now Playing does not listen to
 * and falsely recognise music coming out of the phone's own speaker.
 */
interface DeviceAudioPlaybackMonitor {

    class RecognitionSession internal constructor(initialPlaybackDetected: Boolean) {
        private val playbackDetected = AtomicBoolean(initialPlaybackDetected)

        internal fun markPlaybackDetected() {
            playbackDetected.set(true)
        }

        fun wasPlaybackDetected(): Boolean = playbackDetected.get()
    }

    val isDevicePlayingMediaFlow: StateFlow<Boolean>

    /**
     * Returns `true` if the device is currently playing audible media/audio, or was playing
     * within [graceMs] milliseconds ago.
     */
    fun isDevicePlayingMedia(graceMs: Long = 0L): Boolean

    /**
     * Starts tracking whether device media playback occurs at any point during a recognition run.
     */
    fun beginRecognitionSession(): RecognitionSession

    /**
     * Ends tracking for a previously started [RecognitionSession].
     */
    fun endRecognitionSession(session: RecognitionSession)

    /**
     * Called from the AudioRecord proxy if device media playback starts mid-recording, ensuring
     * all active recognition sessions are immediately flagged.
     */
    fun notifyPlaybackObservedDuringRecording()
}

internal data class PlaybackConfigSnapshot(
    val usage: Int,
    val contentType: Int,
    val isActive: Boolean
)

internal object DeviceAudioPlaybackPolicy {

    private const val MODE_CALL_SCREENING = 4 // AudioManager.MODE_CALL_SCREENING (API 30+)
    private const val PLAYER_STATE_STARTED = 2
    private const val PLAYER_STATE_UNKNOWN = -1

    fun isPlayerStateActive(playerState: Int): Boolean {
        // Public (anonymized) AudioPlaybackConfigurations report PLAYER_STATE_UNKNOWN (-1) because
        // Android already strips non-active players before returning them to non-system callers.
        return playerState == PLAYER_STATE_STARTED || playerState == PLAYER_STATE_UNKNOWN
    }

    fun shouldSuppressPlayback(
        isMusicActive: Boolean,
        audioMode: Int,
        musicStreamAudible: Boolean,
        alarmStreamAudible: Boolean,
        ringStreamAudible: Boolean,
        activeConfigs: List<PlaybackConfigSnapshot>
    ): Boolean {
        if (audioMode == AudioManager.MODE_IN_CALL ||
            audioMode == AudioManager.MODE_IN_COMMUNICATION ||
            audioMode == AudioManager.MODE_RINGTONE ||
            audioMode == MODE_CALL_SCREENING
        ) {
            return true
        }

        if (isMusicActive && musicStreamAudible) {
            return true
        }

        for (config in activeConfigs) {
            if (!config.isActive) continue
            when (config.usage) {
                AudioAttributes.USAGE_VOICE_COMMUNICATION,
                AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING -> return true

                AudioAttributes.USAGE_MEDIA,
                AudioAttributes.USAGE_GAME,
                AudioAttributes.USAGE_UNKNOWN -> {
                    if (musicStreamAudible) return true
                }

                AudioAttributes.USAGE_ALARM -> {
                    if (alarmStreamAudible) return true
                }

                AudioAttributes.USAGE_NOTIFICATION_RINGTONE -> {
                    if (ringStreamAudible) return true
                }

                // Ignore transient UI touch clicks, keyboard feedback, and short notification dings
                AudioAttributes.USAGE_ASSISTANCE_SONIFICATION,
                AudioAttributes.USAGE_NOTIFICATION,
                AudioAttributes.USAGE_NOTIFICATION_EVENT -> Unit

                else -> {
                    if ((config.contentType == AudioAttributes.CONTENT_TYPE_MUSIC ||
                            config.contentType == AudioAttributes.CONTENT_TYPE_MOVIE) &&
                        musicStreamAudible
                    ) {
                        return true
                    }
                }
            }
        }
        return false
    }
}

class DeviceAudioPlaybackMonitorImpl(
    context: Context
) : DeviceAudioPlaybackMonitor {

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val activeSessions = CopyOnWriteArraySet<DeviceAudioPlaybackMonitor.RecognitionSession>()

    @Volatile
    private var lastPlaybackActiveElapsedMs: Long = 0L

    private val _isDevicePlayingMediaFlow = MutableStateFlow(false)
    override val isDevicePlayingMediaFlow: StateFlow<Boolean> =
        _isDevicePlayingMediaFlow.asStateFlow()

    private val playerStateMethod by lazy {
        try {
            AudioPlaybackConfiguration::class.java.getMethod("getPlayerState")
        } catch (_: Throwable) {
            null
        }
    }

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            evaluateAndUpdate(configs)
        }
    }

    init {
        evaluateAndUpdate(safeActivePlaybackConfigs())
        try {
            audioManager.registerAudioPlaybackCallback(
                playbackCallback,
                Handler(Looper.getMainLooper())
            )
        } catch (_: Throwable) {
            // Fall back to direct live polling in isDevicePlayingMedia()
        }
    }

    override fun isDevicePlayingMedia(graceMs: Long): Boolean {
        val activeNow = evaluateAndUpdate(safeActivePlaybackConfigs())
        if (activeNow) return true
        if (graceMs > 0L) {
            val lastActive = lastPlaybackActiveElapsedMs
            if (lastActive > 0L && (SystemClock.elapsedRealtime() - lastActive) < graceMs) {
                return true
            }
        }
        return false
    }

    override fun beginRecognitionSession(): DeviceAudioPlaybackMonitor.RecognitionSession {
        val playingNow = isDevicePlayingMedia()
        val session = DeviceAudioPlaybackMonitor.RecognitionSession(playingNow)
        activeSessions.add(session)
        return session
    }

    override fun endRecognitionSession(session: DeviceAudioPlaybackMonitor.RecognitionSession) {
        activeSessions.remove(session)
    }

    override fun notifyPlaybackObservedDuringRecording() {
        lastPlaybackActiveElapsedMs = SystemClock.elapsedRealtime()
        _isDevicePlayingMediaFlow.value = true
        activeSessions.forEach { it.markPlaybackDetected() }
    }

    private fun evaluateAndUpdate(configs: List<AudioPlaybackConfiguration>): Boolean {
        val snapshots = configs.map { config ->
            val attrs = config.audioAttributes
            val state = readPlayerState(config)
            PlaybackConfigSnapshot(
                usage = attrs.usage,
                contentType = attrs.contentType,
                isActive = DeviceAudioPlaybackPolicy.isPlayerStateActive(state)
            )
        }
        val isPlaying = DeviceAudioPlaybackPolicy.shouldSuppressPlayback(
            isMusicActive = safeIsMusicActive(),
            audioMode = safeAudioMode(),
            musicStreamAudible = isStreamAudible(AudioManager.STREAM_MUSIC),
            alarmStreamAudible = isStreamAudible(AudioManager.STREAM_ALARM),
            ringStreamAudible = isStreamAudible(AudioManager.STREAM_RING),
            activeConfigs = snapshots
        )
        if (isPlaying) {
            lastPlaybackActiveElapsedMs = SystemClock.elapsedRealtime()
            activeSessions.forEach { it.markPlaybackDetected() }
        }
        _isDevicePlayingMediaFlow.value = isPlaying
        return isPlaying
    }

    private fun readPlayerState(config: AudioPlaybackConfiguration): Int {
        val method = playerStateMethod ?: return -1
        return try {
            (method.invoke(config) as? Int) ?: -1
        } catch (_: Throwable) {
            -1
        }
    }

    private fun safeActivePlaybackConfigs(): List<AudioPlaybackConfiguration> {
        return try {
            audioManager.activePlaybackConfigurations
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun safeIsMusicActive(): Boolean {
        return try {
            audioManager.isMusicActive
        } catch (_: Throwable) {
            false
        }
    }

    private fun safeAudioMode(): Int {
        return try {
            audioManager.mode
        } catch (_: Throwable) {
            AudioManager.MODE_NORMAL
        }
    }

    private fun isStreamAudible(streamType: Int): Boolean {
        return try {
            if (audioManager.isVolumeFixed) return true
            !audioManager.isStreamMute(streamType) && audioManager.getStreamVolume(streamType) > 0
        } catch (_: Throwable) {
            true
        }
    }
}
