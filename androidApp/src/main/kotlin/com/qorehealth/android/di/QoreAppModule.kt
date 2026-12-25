package com.qorehealth.android.di

import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.qorehealth.android.ble.AndroidBleManager
import com.qorehealth.android.data.AppUpdateChecker
import com.qorehealth.android.data.GymExtrasPrefs
import com.qorehealth.android.data.HealthConnectBridge
import com.qorehealth.android.data.SharedPreferencesAppPrefs
import com.qorehealth.android.ui.QoreViewModel
import com.qorehealth.android.workout.LiveGymController
import com.qorehealth.android.workout.LiveWorkoutController
import com.qorehealth.android.workout.RestVoiceCoach
import com.qorehealth.core.data.SqlDelightGymExtrasRepository
import com.qorehealth.core.data.SqlDelightGymRepository
import com.qorehealth.core.data.SqlDelightHealthRepository
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import com.qorehealth.core.domain.repository.GymRepository
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.protocol.BleDeviceTransport
import com.qorehealth.core.protocol.QoreProtocolDecoder
import com.qorehealth.core.protocol.UnverifiedPebbleQoreDecoder
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val qoreAppModule = module {
    single {
        val driver = AndroidSqliteDriver(
            schema = QoreDatabase.Schema,
            context = androidContext(),
            name = "qore_health.db"
        )
        QoreDatabase(driver)
    }
    single<HealthRepository> { SqlDelightHealthRepository(get()) }
    single { SqlDelightGymRepository(get()) }
    single<GymRepository> { get<SqlDelightGymRepository>() }
    single { SqlDelightGymExtrasRepository(get()) }
    single { GymExtrasPrefs(androidContext()) }
    single { RestVoiceCoach(androidContext()) }
    single<AppPreferencesRepository> { SharedPreferencesAppPrefs(androidContext()) }
    single<BleDeviceTransport> { AndroidBleManager(androidContext()) }
    single<QoreProtocolDecoder> { UnverifiedPebbleQoreDecoder() }
    single { HealthConnectBridge(androidContext()) }
    single { AppUpdateChecker(cacheDir = androidContext().cacheDir) }
    single { LiveWorkoutController(context = androidContext(), healthRepo = get()) }
    single {
        LiveGymController(
            context = androidContext(),
            gymRepo = get(),
            extrasPrefs = get(),
            voiceCoach = get()
        )
    }

    viewModel {
        QoreViewModel(
            appContext = androidContext(),
            healthRepo = get(),
            gymRepo = get(),
            gymExtrasRepo = get(),
            gymExtrasPrefs = get(),
            prefsRepo = get(),
            bleTransport = get(),
            protocolDecoder = get(),
            healthConnectBridge = get(),
            updateChecker = get(),
            liveWorkoutController = get(),
            liveGymController = get()
        )
    }
}
