package com.qorehealth.android

import android.app.Application
import com.qorehealth.android.di.qoreAppModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class QoreHealthApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@QoreHealthApp)
            modules(qoreAppModule)
        }
    }
}
