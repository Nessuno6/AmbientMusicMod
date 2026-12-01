/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License
 */
package com.kieronquinn.app.ambientmusicmod.utils.alarm

import android.app.AlarmManager
import android.app.AlarmManager.OnAlarmListener
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * Schedules a Doze/AOD-proof timeout through [AlarmManager].
 * Uses [AlarmManager.setExactAndAllowWhileIdle] (with [AlarmManager.setAndAllowWhileIdle]
 * fallback) via a [PendingIntent] so background music recognition continues firing reliably
 * even when the device is in Always-On Display (AOD) or Deep Doze.
 */
class AlarmTimeout(
    private val context: Context,
    private val mAlarmManager: AlarmManager,
    private val mListener: OnAlarmListener,
    private val mTag: String,
    private val mHandler: Handler
) {
    private var isScheduled = false
    private val action = "${context.packageName}.action.ALARM_TIMEOUT.$mTag"
    private var receiverRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (!isScheduled) return
            isScheduled = false
            mHandler.post {
                mListener.onAlarm()
            }
        }
    }

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(action).apply {
            `package` = context.packageName
        }
        return PendingIntent.getBroadcast(
            context,
            mTag.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureReceiverRegistered() {
        if (receiverRegistered) return
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(action),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    fun schedule(timeout: Long, mode: Int): Boolean {
        when (mode) {
            MODE_CRASH_IF_SCHEDULED -> check(!isScheduled) { "$mTag timeout is already scheduled" }
            MODE_IGNORE_IF_SCHEDULED -> if (isScheduled) return false
            MODE_RESCHEDULE_IF_SCHEDULED -> if (isScheduled) cancel()
            else -> throw IllegalArgumentException("Illegal mode: $mode")
        }
        ensureReceiverRegistered()
        val triggerAt = SystemClock.elapsedRealtime() + timeout.coerceAtLeast(1000L)
        val pi = pendingIntent()
        return try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                mAlarmManager.canScheduleExactAlarms()
            if (canExact) {
                mAlarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            } else {
                mAlarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
            }
            isScheduled = true
            true
        } catch (_: SecurityException) {
            // Fallback to inexact AllowWhileIdle so recognition never stalls in AOD/Doze
            try {
                mAlarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pi
                )
                isScheduled = true
                true
            } catch (_: Throwable) {
                isScheduled = false
                false
            }
        }
    }

    fun cancel() {
        if (isScheduled) {
            mAlarmManager.cancel(pendingIntent())
            isScheduled = false
        }
    }

    fun release() {
        cancel()
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Throwable) {}
            receiverRegistered = false
        }
    }

    companion object {
        const val MODE_CRASH_IF_SCHEDULED = 0
        const val MODE_IGNORE_IF_SCHEDULED = 1
        const val MODE_RESCHEDULE_IF_SCHEDULED = 2
    }
}
