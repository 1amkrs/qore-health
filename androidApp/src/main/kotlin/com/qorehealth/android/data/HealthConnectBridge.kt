package com.qorehealth.android.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

/**
 * Privacy-first Android Health Connect bridge.
 * Reports exact SDK availability without forcing cloud sync or accounts.
 */
class HealthConnectBridge(private val context: Context) {
    fun checkAvailability(): HealthConnectAvailability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
}
