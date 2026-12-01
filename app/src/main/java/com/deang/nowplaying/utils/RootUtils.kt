package com.deang.nowplaying.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Direct root (`su` / KernelSU / Magisk / APatch) helper so root detection works reliably
 * even if Shizuku was originally launched via ADB shell (`uid 2000`).
 */
object RootUtils {

    suspend fun hasDirectRoot(): Boolean = withContext(Dispatchers.IO) {
        try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val output = process.inputStream.bufferedReader().readText()
            val exit = process.waitFor()
            exit == 0 && output.contains("uid=0")
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun restartShizukuAsRoot(): Boolean = withContext(Dispatchers.IO) {
        try {
            val cmd = """
                APK=${'$'}(pm path moe.shizuku.privileged.api | head -n1 | cut -d: -f2)
                DIR=${'$'}(dirname "${'$'}APK")
                "${'$'}DIR/lib/arm64/libshizuku.so"
            """.trimIndent()
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val exit = process.waitFor()
            exit == 0
        } catch (_: Throwable) {
            false
        }
    }
}
