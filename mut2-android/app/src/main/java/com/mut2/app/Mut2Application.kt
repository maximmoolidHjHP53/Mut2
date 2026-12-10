package com.mut2.app

import android.app.Application
import com.mut2.core.ui.diagnosis.CrashVault
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class Mut2Application : Application() {
    override fun onCreate() {
        CrashVault.install(this)
        super.onCreate()
    }
}
