package com.mut2.core.ui.cache

import android.content.Context
import android.os.SystemClock

/**
 * Local-first startup cache & cold-start timing tracker.
 * Persists user avatar/username locally so the UI renders with zero network wait.
 */
object Mut2StartupCache {
    private const val PREFS = "mut2_local_startup_cache"
    private const val KEY_USERNAME = "cached_username"
    private const val KEY_AVATAR_URL = "cached_avatar_url"

    @Volatile
    var appStartElapsedMs: Long = 0L
        private set

    @Volatile
    var startupDurationMs: Long = 0L
        private set

    fun markProcessStart() {
        if (appStartElapsedMs == 0L) {
            appStartElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    fun markFirstFrameReady() {
        if (appStartElapsedMs > 0L && startupDurationMs == 0L) {
            startupDurationMs = (SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(1L)
        }
    }

    fun saveProfileSnapshot(context: Context, username: String, avatarUrl: String?) {
        if (username.isBlank() && avatarUrl.isNullOrBlank()) return
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_AVATAR_URL, avatarUrl)
            .apply()
    }

    fun getCachedUsername(context: Context): String =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_USERNAME, "")
            .orEmpty()

    fun getCachedAvatarUrl(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_AVATAR_URL, null)
}
