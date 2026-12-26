package com.qorehealth.android.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.qorehealth.android.widget.QoreWidgetProvider
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.BleDeviceTransport
import com.qorehealth.core.protocol.BleScanResult
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

object BackgroundSyncScheduler {
    private const val UNIQUE_WORK = "qore_periodic_ble_sync"

    fun applyEnabled(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val req = PeriodicWorkRequestBuilder<BackgroundSyncWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK)
    }
}

class BackgroundSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params), KoinComponent {

    private val prefsRepo: AppPreferencesRepository by inject()
    private val bleTransport: BleDeviceTransport by inject()

    override suspend fun doWork(): Result {
        if (!prefsRepo.backgroundSyncEnabled.first()) {
            BackgroundSyncScheduler.cancel(applicationContext)
            return Result.success()
        }
        val paired = prefsRepo.pairedDevice.first() ?: return Result.success()
        if (!bleTransport.isBluetoothEnabled.value) return Result.success()

        val hasConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!hasConnect) return Result.success()

        when (bleTransport.connectionState.value) {
            BleConnectionState.CONNECTED -> {
                Log.i(TAG, "Periodic sync triggering readStandardInfoIfPresent()")
                bleTransport.readStandardInfoIfPresent()
                QoreWidgetProvider.refreshAll(applicationContext)
            }
            BleConnectionState.DISCONNECTED -> {
                Log.i(TAG, "Periodic sync triggering reconnect for ${paired.address}")
                bleTransport.connect(
                    BleScanResult(
                        address = paired.address,
                        name = paired.name,
                        rssi = 0,
                        lastSeenEpochMs = System.currentTimeMillis(),
                        isConnectable = true
                    )
                )
            }
            else -> Unit
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "QoreBgSync"
    }
}
