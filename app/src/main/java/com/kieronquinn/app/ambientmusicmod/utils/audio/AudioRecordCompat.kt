package com.kieronquinn.app.ambientmusicmod.utils.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.os.Build
import com.kieronquinn.app.ambientmusicmod.utils.context.ShellContext

/**
 * Reflection-based helper for constructing a privileged [AudioRecord] across Android 11–17+.
 *
 * Android 14 (API 34) added `halInputFlags` to the hidden constructor, and later releases
 * (Android 15/16/17) may append additional optional parameters. Matching the declared
 * constructor dynamically keeps both Shell and Root recognition working without hardcoding
 * a single SDK's signature.
 */
object AudioRecordCompat {

    @SuppressLint("NewApi", "MissingPermission")
    fun create(
        context: Context,
        isRoot: Boolean,
        audioAttributes: AudioAttributes,
        audioFormat: AudioFormat,
        sessionId: Int,
        bufferSizeInBytes: Int
    ): AudioRecord {
        val shellContext = ShellContext(context, isRoot)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // 1. Prefer dynamic match for constructors starting with:
            //    (AudioAttributes, AudioFormat, int, int, Context, ...)
            val matchingConstructors = AudioRecord::class.java.declaredConstructors
                .filter { ctor ->
                    val params = ctor.parameterTypes
                    params.size >= 5 &&
                        params[0] == AudioAttributes::class.java &&
                        params[1] == AudioFormat::class.java &&
                        params[2] == Integer.TYPE &&
                        params[3] == Integer.TYPE &&
                        params[4] == Context::class.java
                }
                .sortedByDescending { it.parameterTypes.size }

            for (ctor in matchingConstructors) {
                try {
                    ctor.isAccessible = true
                    val params = ctor.parameterTypes
                    val args = Array<Any?>(params.size) { index ->
                        when (index) {
                            0 -> audioAttributes
                            1 -> audioFormat
                            2 -> bufferSizeInBytes
                            3 -> sessionId
                            4 -> shellContext
                            else -> defaultArgFor(params[index])
                        }
                    }
                    return ctor.newInstance(*args) as AudioRecord
                } catch (_: Throwable) {
                    // Try next candidate constructor
                }
            }
        }

        // Fallback for API 28-30 or if the 5+ arg constructor signature ever disappears
        return AudioRecord::class.java.getDeclaredConstructor(
            AudioAttributes::class.java,
            AudioFormat::class.java,
            Integer.TYPE,
            Integer.TYPE
        ).apply {
            isAccessible = true
        }.newInstance(
            audioAttributes,
            audioFormat,
            bufferSizeInBytes,
            sessionId
        )
    }

    private fun defaultArgFor(type: Class<*>): Any? = when (type) {
        Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Boolean.TYPE -> false
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Byte.TYPE -> 0.toByte()
        else -> null
    }
}
