package com.deang.nowplaying.ui.screens

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.deang.nowplaying.ui.oneui.OneUi
import com.google.audio.ambientmusic.HistoryData
import com.kieronquinn.app.ambientmusicmod.utils.extensions.safeQuery
import com.kieronquinn.app.ambientmusicmod.utils.extensions.safeRegisterContentObserver
import com.kieronquinn.app.pixelambientmusic.model.RecognitionSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

data class HistorySong(
    val id: Long,
    val title: String,
    val artist: String,
    val timestamp: Long,
    val source: RecognitionSource
)

data class RootStatus(
    val shizukuConnected: Boolean = false,
    val shizukuIsRoot: Boolean = false,
    val directSuAvailable: Boolean = false,
    val checking: Boolean = true
)

/**
 * One UI 9 styled Switch (references/14 §A: checkedTrack = accent, uncheckedTrack = transparent + outline gray).
 */
@Composable
fun OneUiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = OneUi.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color(0xFFFCFCFF),
            checkedTrackColor = c.accent,
            checkedBorderColor = c.accent,
            uncheckedThumbColor = Color(0xFFFCFCFF),
            uncheckedTrackColor = c.surfaceContainerHigh,
            uncheckedBorderColor = c.onSurfaceTertiary,
            disabledCheckedTrackColor = c.accent.copy(alpha = 0.4f),
            disabledUncheckedTrackColor = c.surfaceContainer.copy(alpha = 0.4f)
        )
    )
}

object HistoryLoader {
    private val URI_HISTORY = Uri.Builder()
        .scheme("content")
        .authority("com.google.android.as.pam.ambientmusic.historyprovider")
        .path("recognizedsongs")
        .build()

    private const val COL_TIMESTAMP = "timestamp"
    private const val COL_ENTRY = "history_entry"
    private const val CONSECUTIVE_DEDUP_WINDOW_MS = 10 * 60 * 1000L

    private fun isSameSong(a: HistorySong, b: HistorySong): Boolean {
        return a.title.trim().equals(b.title.trim(), ignoreCase = true) &&
            a.artist.trim().equals(b.artist.trim(), ignoreCase = true)
    }

    /**
     * Collapses consecutive recognitions of the same track (list ordered newest-first)
     * when adjacent detections are within [CONSECUTIVE_DEDUP_WINDOW_MS] (10 minutes),
     * keeping the most recent timestamp for the merged entry.
     */
    internal fun collapseConsecutiveDuplicates(raw: List<HistorySong>): List<HistorySong> {
        if (raw.size <= 1) return raw
        val merged = ArrayList<HistorySong>(raw.size)
        var lastRawTimestamp = raw[0].timestamp
        merged.add(raw[0])
        for (i in 1 until raw.size) {
            val current = raw[i]
            val previousKept = merged.last()
            val gapMs = kotlin.math.abs(lastRawTimestamp - current.timestamp)
            if (isSameSong(previousKept, current) && gapMs <= CONSECUTIVE_DEDUP_WINDOW_MS) {
                lastRawTimestamp = current.timestamp
                continue
            }
            merged.add(current)
            lastRawTimestamp = current.timestamp
        }
        return merged
    }

    fun observeHistory(context: Context): Flow<List<HistorySong>> = callbackFlow {
        fun load(): List<HistorySong> {
            val results = mutableListOf<HistorySong>()
            val cursor = context.contentResolver.safeQuery(
                URI_HISTORY,
                arrayOf(COL_TIMESTAMP, COL_ENTRY),
                null,
                null,
                "$COL_TIMESTAMP DESC"
            ) ?: return emptyList()
            cursor.use { c ->
                while (c.moveToNext()) {
                    val ts = c.getLong(0)
                    val blob = c.getBlob(1) ?: continue
                    try {
                        val item = HistoryData.Item.parseFrom(blob)
                        val title = item.track.title
                        val artist = item.track.artist
                        if (title.isNotBlank()) {
                            results.add(
                                HistorySong(
                                    id = ts,
                                    title = title,
                                    artist = artist,
                                    timestamp = ts,
                                    source = if (item.source == "ON_DEMAND") {
                                        RecognitionSource.ON_DEMAND
                                    } else {
                                        RecognitionSource.NNFP
                                    }
                                )
                            )
                        }
                    } catch (_: Throwable) {
                        // Skip malformed protobuf entry
                    }
                }
            }
            return collapseConsecutiveDuplicates(results)
        }

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(load())
            }
        }
        context.contentResolver.safeRegisterContentObserver(URI_HISTORY, true, observer)
        trySend(load())
        awaitClose {
            try {
                context.contentResolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {}
        }
    }.flowOn(Dispatchers.IO)
}
