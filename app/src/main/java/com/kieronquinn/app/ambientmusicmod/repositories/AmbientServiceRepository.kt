package com.kieronquinn.app.ambientmusicmod.repositories

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.kieronquinn.app.ambientmusicmod.PACKAGE_NAME_PAM
import com.kieronquinn.app.pixelambientmusic.IRecognitionService
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

interface AmbientServiceRepository {

    suspend fun getService(): IRecognitionService?
    suspend fun invalidateService()
    suspend fun <T> runWithService(block: (IRecognitionService) -> T): T?

}

class AmbientServiceRepositoryImpl(
    private val context: Context
): AmbientServiceRepository {

    companion object {
        private const val TAG = "AmbientServiceRepo"
        private const val BIND_TIMEOUT_MS = 5000L
        private const val RETRY_DELAY_MS = 300L
    }

    private var service: IRecognitionService? = null
    private var serviceConnection: ServiceConnection? = null
    private val serviceLock = Mutex()

    private val serviceIntent by lazy {
        Intent("com.kieronquinn.app.pixelambientmusic.RECOGNITION_SERVICE").apply {
            `package` = PACKAGE_NAME_PAM
        }
    }

    override suspend fun invalidateService() = serviceLock.withLock {
        clearConnectionLocked()
    }

    override suspend fun <T> runWithService(block: (IRecognitionService) -> T): T? {
        repeat(2) { attempt ->
            val current = getService() ?: return null
            try {
                return block(current)
            } catch (e: RemoteException) {
                Log.w(TAG, "Companion IPC failed on attempt ${attempt + 1}; reconnecting", e)
                invalidateService()
                if (attempt == 0) {
                    delay(RETRY_DELAY_MS)
                }
            }
        }
        return null
    }

    override suspend fun getService(): IRecognitionService? = serviceLock.withLock {
        if(!ApiRepository.assertCompatibility()) return@withLock null
        service?.let { existing ->
            if(existing.asBinder().isBinderAlive && existing.safePing()) {
                return@withLock existing
            }
            clearConnectionLocked()
        }
        val bound = withTimeoutOrNull(BIND_TIMEOUT_MS) {
            suspendCancellableCoroutine<IRecognitionService?> { continuation ->
                var hasResumed = false
                fun resumeOnce(result: IRecognitionService?) {
                    if (!hasResumed) {
                        hasResumed = true
                        if (continuation.isActive) {
                            continuation.resume(result)
                        }
                    }
                }

                val connection = object: ServiceConnection {
                    override fun onServiceConnected(component: ComponentName, binder: IBinder) {
                        val svc = IRecognitionService.Stub.asInterface(binder)
                        this@AmbientServiceRepositoryImpl.serviceConnection = this
                        this@AmbientServiceRepositoryImpl.service = svc
                        resumeOnce(svc)
                    }

                    override fun onServiceDisconnected(component: ComponentName) {
                        if (this@AmbientServiceRepositoryImpl.serviceConnection === this) {
                            this@AmbientServiceRepositoryImpl.service = null
                        }
                        resumeOnce(null)
                    }

                    override fun onBindingDied(component: ComponentName) {
                        Log.w(TAG, "Companion service binding died ($component)")
                        if (this@AmbientServiceRepositoryImpl.serviceConnection === this) {
                            this@AmbientServiceRepositoryImpl.service = null
                            this@AmbientServiceRepositoryImpl.serviceConnection = null
                        }
                        safeUnbind(this)
                        resumeOnce(null)
                    }

                    override fun onNullBinding(component: ComponentName) {
                        Log.w(TAG, "Companion service returned null binding ($component)")
                        safeUnbind(this)
                        resumeOnce(null)
                    }
                }

                continuation.invokeOnCancellation {
                    if (!hasResumed) {
                        safeUnbind(connection)
                    }
                }

                val started = try {
                    context.bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to bind companion service", e)
                    false
                }
                if (!started) {
                    safeUnbind(connection)
                    resumeOnce(null)
                }
            }
        }
        if (bound == null) {
            clearConnectionLocked()
        }
        bound
    }

    private fun clearConnectionLocked() {
        val conn = serviceConnection
        serviceConnection = null
        service = null
        if (conn != null) {
            safeUnbind(conn)
        }
    }

    private fun safeUnbind(connection: ServiceConnection) {
        try {
            context.unbindService(connection)
        } catch (_: IllegalArgumentException) {
            // Already unbound
        }
    }

    private fun IRecognitionService.safePing(): Boolean {
        return try {
            ping()
        }catch (e: RemoteException){
            false
        }
    }

}