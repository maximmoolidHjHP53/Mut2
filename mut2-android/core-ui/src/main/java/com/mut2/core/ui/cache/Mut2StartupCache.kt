package com.mut2.core.ui.cache

import android.content.Context
import android.os.SystemClock
import java.io.File

object Mut2StartupCache {
    private const val PREFS = "mut2_local_startup_cache_v2"
    private const val KEY_USERNAME = "cached_username"
    private const val KEY_AVATAR_URL = "cached_avatar_url"
    private const val KEY_BG_URL = "cached_bg_url"
    private const val KEY_BG_TYPE = "cached_bg_type"
    private const val KEY_LOCAL_AVATAR = "cached_local_avatar"
    private const val KEY_LOCAL_BG = "cached_local_bg"

    @Volatile var appStartElapsedMs: Long = 0L
        private set
    @Volatile var startupDurationMs: Long = 0L
        private set

    fun markProcessStart() { if (appStartElapsedMs == 0L) appStartElapsedMs = SystemClock.elapsedRealtime() }
    fun markFirstFrameReady() { if (appStartElapsedMs > 0L && startupDurationMs == 0L) startupDurationMs = (SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(1L) }

    fun isGooglePhoto(url: String?): Boolean =
        !url.isNullOrBlank() && (url.contains("googleusercontent.com", ignoreCase = true) || url.contains("ggpht.com", ignoreCase = true))

    fun saveProfileSnapshot(context: Context, username: String, avatarUrl: String?, backgroundUrl: String? = null, backgroundType: String? = null) {
        val e = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (username.isNotBlank()) e.putString(KEY_USERNAME, username)
        if (!avatarUrl.isNullOrBlank() && !isGooglePhoto(avatarUrl)) e.putString(KEY_AVATAR_URL, avatarUrl)
        if (!backgroundUrl.isNullOrBlank()) e.putString(KEY_BG_URL, backgroundUrl)
        if (!backgroundType.isNullOrBlank()) e.putString(KEY_BG_TYPE, backgroundType)
        e.apply()
    }

    fun saveLocalCachedMedia(context: Context, localAvatarPath: String? = null, localBgPath: String? = null, bgType: String? = null) {
        val e = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (!localAvatarPath.isNullOrBlank()) e.putString(KEY_LOCAL_AVATAR, localAvatarPath)
        if (!localBgPath.isNullOrBlank()) e.putString(KEY_LOCAL_BG, localBgPath)
        if (!bgType.isNullOrBlank()) e.putString(KEY_BG_TYPE, bgType)
        e.apply()
    }

    fun getCachedUsername(context: Context): String =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_USERNAME, "").orEmpty()

    fun getCachedAvatarUrl(context: Context): String? {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val local = sp.getString(KEY_LOCAL_AVATAR, null)
        if (!local.isNullOrBlank() && File(local).exists()) return local
        val remote = sp.getString(KEY_AVATAR_URL, null)
        return remote?.takeUnless { isGooglePhoto(it) }
    }

    fun getCachedBackgroundUrl(context: Context): String? {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val local = sp.getString(KEY_LOCAL_BG, null)
        return if (!local.isNullOrBlank() && File(local).exists()) local else sp.getString(KEY_BG_URL, null)
    }

    fun getCachedBackgroundType(context: Context): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BG_TYPE, null)
}
