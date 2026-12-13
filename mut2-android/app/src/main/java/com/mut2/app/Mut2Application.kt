package com.mut2.app

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import com.mut2.core.sys.NativeFilters
import com.mut2.core.ui.cache.Mut2StartupCache
import com.mut2.core.ui.diagnosis.CrashVault
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.Executors

@HiltAndroidApp
class Mut2Application : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        Mut2StartupCache.markProcessStart()
        com.mut2.feature.auth.data.AuthSessionTracker.appContext = this
        com.mut2.core.network.SessionStore.appContext = this
        com.mut2.core.network.AccountSession.wipeHooks.add { ctx -> com.mut2.core.database.CacheWipe.clearDatabase(ctx) }
        CrashVault.install(this)
        super.onCreate()

        Executors.newSingleThreadExecutor().execute {
            runCatching {
                val warmPx = intArrayOf(0xFF000000.toInt())
                NativeFilters.grayscaleInPlace(warmPx)
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
}
