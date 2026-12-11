package com.mut2.app

import android.app.Application
import com.mut2.core.sys.NativeFilters
import com.mut2.core.ui.cache.Mut2StartupCache
import com.mut2.core.ui.diagnosis.CrashVault
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.Executors

@HiltAndroidApp
class Mut2Application : Application() {
    override fun onCreate() {
        Mut2StartupCache.markProcessStart()
        CrashVault.install(this)
        super.onCreate()

        // Warm up native C++ NDK bridge off the main thread during cold start
        Executors.newSingleThreadExecutor().execute {
            runCatching {
                val warmPx = intArrayOf(0xFF000000.toInt())
                NativeFilters.grayscaleInPlace(warmPx)
            }
        }
    }
}
