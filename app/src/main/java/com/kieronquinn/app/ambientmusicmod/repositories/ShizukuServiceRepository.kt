package com.kieronquinn.app.ambientmusicmod.repositories

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.RemoteException
import com.kieronquinn.app.ambientmusicmod.BuildConfig
import com.kieronquinn.app.ambientmusicmod.IShellProxy
import com.kieronquinn.app.ambientmusicmod.repositories.ShizukuServiceRepository.ShizukuServiceResponse
import com.kieronquinn.app.ambientmusicmod.repositories.ShizukuServiceRepository.ShizukuServiceResponse.FailureReason
import com.kieronquinn.app.ambientmusicmod.service.ShizukuService
import com.kieronquinn.app.ambientmusicmod.utils.extensions.suspendCancellableCoroutineWithTimeout
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

interface ShizukuServiceRepository {

    sealed class ShizukuServiceResponse<T> {
        data class Success<T>(val result: T): ShizukuServiceResponse<T>()
        data class Failed<T>(val reason: FailureReason): ShizukuServiceResponse<T>()

        enum class FailureReason {
            /**
             *  Shizuku is not bound, likely the user has not started it since rebooting
             */
            NO_BINDER,

            /**
             *  Permission to access Shizuku has not been granted
             */
            PERMISSION_DENIED,

            /**
             *  The service is not immediately available (only used in [runWithServiceIfAvailable])
             */
            NOT_AVAILABLE
        }

        /**
         *  Unwraps a result into either its value or null if it failed
         */
        fun unwrap(): T? {
            return (this as? Success)?.result
        }
    }

    val isReady: Flow<Boolean>
    suspend fun assertReady(): Boolean
    suspend fun <T> runWithService(block: (IShellProxy) -> T): ShizukuServiceResponse<T>
    fun <T> runWithServiceIfAvailable(block: (IShellProxy) -> T): ShizukuServiceResponse<T>
    fun disconnect()

}

class ShizukuServiceRepositoryImpl(
    private val settingsRepository: SettingsRepository,
    context: Context
): ShizukuServiceRepository {

    companion object {
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
        private const val SHIZUKU_TIMEOUT = 5000L
        private const val SHIZUKU_BIND_TIMEOUT = 5000L
    }

    private val shizukuComponent by lazy {
        ComponentName(context, ShizukuService::class.java)
    }

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(shizukuComponent).apply {
            daemon(false)
            debuggable(BuildConfig.DEBUG)
            version(BuildConfig.VERSION_CODE)
            processNameSuffix("shizuku")
        }
    }

    private var serviceConnection: ServiceConnection? = null
    private var service: IShellProxy? = null
    private val serviceLock = Mutex()
    private val runLock = Mutex()
    private val scope = MainScope()

    private val onConnectionChange = MutableStateFlow(System.currentTimeMillis())

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        service = null
        serviceConnection = null
        scope.launch {
            onConnectionChange.emit(System.currentTimeMillis())
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        scope.launch {
            onConnectionChange.emit(System.currentTimeMillis())
        }
    }

    init {
        try {
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addBinderReceivedListener(binderReceivedListener)
        } catch (_: Throwable) {
            // Shizuku provider not yet initialized
        }
    }

    override val isReady = onConnectionChange.map {
        assertReady()
    }.onEach {
        if(it) {
            callServiceOnCreate()
        }
    }

    override suspend fun assertReady(): Boolean {
        val result = runWithService {
            it.ping()
        }
        return result is ShizukuServiceResponse.Success
    }

    override suspend fun <T> runWithService(
        block: (IShellProxy) -> T
    ): ShizukuServiceResponse<T> = runLock.withLock {
        service?.let {
            if(!it.safePing()){
                //Service has disconnected or died
                service = null
                serviceConnection = null
                return@let
            }
            return try {
                ShizukuServiceResponse.Success(block(it))
            } catch (e: RemoteException) {
                service = null
                serviceConnection = null
                ShizukuServiceResponse.Failed(FailureReason.NO_BINDER)
            }
        }
        if(awaitShizuku() != true)
            return ShizukuServiceResponse.Failed(FailureReason.NO_BINDER)
        if(!requestPermission())
            return ShizukuServiceResponse.Failed(FailureReason.PERMISSION_DENIED)
        val boundService = getService()
            ?: return ShizukuServiceResponse.Failed(FailureReason.NO_BINDER)
        return try {
            ShizukuServiceResponse.Success(block(boundService))
        } catch (e: RemoteException) {
            service = null
            serviceConnection = null
            ShizukuServiceResponse.Failed(FailureReason.NO_BINDER)
        }
    }

    override fun <T> runWithServiceIfAvailable(
        block: (IShellProxy) -> T
    ): ShizukuServiceResponse<T> {
        return service?.let {
            try {
                ShizukuServiceResponse.Success(block(it))
            } catch (e: RemoteException) {
                service = null
                serviceConnection = null
                ShizukuServiceResponse.Failed(FailureReason.NOT_AVAILABLE)
            }
        } ?: ShizukuServiceResponse.Failed(FailureReason.NOT_AVAILABLE)
    }

    override fun disconnect() {
        serviceConnection?.let {
            try {
                Shizuku.unbindUserService(userServiceArgs, it, true)
            } catch (_: Throwable) {
                // Ignore if Shizuku binder is already dead
            }
        }
        service = null
        serviceConnection = null
    }

    private fun safePingBinder(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    private suspend fun awaitShizuku() = suspendCancellableCoroutineWithTimeout<Boolean>(SHIZUKU_TIMEOUT) {
        var hasResumed = false
        if(safePingBinder()) {
            if(!hasResumed) {
                hasResumed = true
                it.resume(true) //Already connected
            }
            return@suspendCancellableCoroutineWithTimeout
        }
        val listener = object: Shizuku.OnBinderReceivedListener {
            override fun onBinderReceived() {
                try {
                    Shizuku.removeBinderReceivedListener(this)
                } catch (_: Throwable) {}
                if(!hasResumed) {
                    hasResumed = true
                    it.resume(true)
                }
            }
        }
        try {
            Shizuku.addBinderReceivedListener(listener)
        } catch (_: Throwable) {
            if (!hasResumed) {
                hasResumed = true
                it.resume(false)
            }
            return@suspendCancellableCoroutineWithTimeout
        }
        it.invokeOnCancellation {
            try {
                Shizuku.removeBinderReceivedListener(listener)
            } catch (_: Throwable) {}
        }
    }

    private suspend fun requestPermission(): Boolean {
        // On Shizuku 14+ (Android 16/17), checkSelfPermission() can throw
        // IllegalStateException("Not an attached client") during root/shell switches.
        val initialCheck = try {
            Shizuku.checkSelfPermission()
        } catch (_: IllegalStateException) {
            // Wait briefly for Shizuku client attachment and retry once
            kotlinx.coroutines.delay(400L)
            try {
                if (!safePingBinder()) return false
                Shizuku.checkSelfPermission()
            } catch (_: Throwable) {
                return false
            }
        } catch (_: Throwable) {
            return false
        }
        if (initialCheck == PackageManager.PERMISSION_GRANTED) {
            return true
        }
        return suspendCancellableCoroutineWithTimeout<Boolean>(SHIZUKU_TIMEOUT * 6) {
            var hasResumed = false
            val listener = object: Shizuku.OnRequestPermissionResultListener {
                override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                    if(requestCode != SHIZUKU_PERMISSION_REQUEST_CODE) return
                    try {
                        Shizuku.removeRequestPermissionResultListener(this)
                    } catch (_: Throwable) {}
                    if(!hasResumed) {
                        hasResumed = true
                        it.resume(grantResult == PackageManager.PERMISSION_GRANTED)
                    }
                }
            }
            try {
                Shizuku.addRequestPermissionResultListener(listener)
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            } catch (_: Throwable) {
                try {
                    Shizuku.removeRequestPermissionResultListener(listener)
                } catch (_: Throwable) {}
                if (!hasResumed) {
                    hasResumed = true
                    it.resume(false)
                }
                return@suspendCancellableCoroutineWithTimeout
            }
            it.invokeOnCancellation {
                try {
                    Shizuku.removeRequestPermissionResultListener(listener)
                } catch (_: Throwable) {}
            }
        } ?: false
    }

    private suspend fun getService(): IShellProxy? = serviceLock.withLock {
        service?.let { existing ->
            if (existing.safePing()) return@withLock existing
            service = null
            serviceConnection = null
        }
        suspendCancellableCoroutineWithTimeout<IShellProxy>(SHIZUKU_BIND_TIMEOUT) {
            var hasResumed = false
            val connection = object: ServiceConnection {
                override fun onServiceConnected(component: ComponentName, binder: IBinder) {
                    serviceConnection = this
                    val bound = IShellProxy.Stub.asInterface(binder)
                    this@ShizukuServiceRepositoryImpl.service = bound
                    scope.launch {
                        onConnectionChange.emit(System.currentTimeMillis())
                    }
                    if(!hasResumed){
                        hasResumed = true
                        it.resume(bound)
                    }
                }

                override fun onServiceDisconnected(component: ComponentName) {
                    serviceConnection = null
                    service = null
                    scope.launch {
                        onConnectionChange.emit(System.currentTimeMillis())
                    }
                }
            }
            try {
                Shizuku.bindUserService(userServiceArgs, connection)
            } catch (_: Throwable) {
                if (!hasResumed) {
                    hasResumed = true
                    it.cancel()
                }
            }
        }
    }

    private fun IShellProxy.safePing(): Boolean {
        return try {
            ping()
        }catch (e: RemoteException){
            false
        }
    }

    private suspend fun callServiceOnCreate() {
        //Notifications + Accessibility only became an issue on 13+
        val shouldSetPermissions = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val config = if(shouldSetPermissions){
            ShizukuService.createConfigBundle(
                !settingsRepository.hasSetNotificationPermission.get(),
                !settingsRepository.hasSetAccessibilityPermission.get()
            )
        }else Bundle.EMPTY
        val result = runWithService {
            it.onCreate(config)
        }
        if (result is ShizukuServiceResponse.Success && shouldSetPermissions) {
            settingsRepository.hasSetAccessibilityPermission.set(true)
            settingsRepository.hasSetNotificationPermission.set(true)
        }
    }

}