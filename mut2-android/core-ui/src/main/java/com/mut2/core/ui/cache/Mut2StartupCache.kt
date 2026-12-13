package com.mut2.core.ui.cache

import android.content.Context
import android.os.SystemClock
import java.io.File

object Mut2StartupCache {
    private const val PREFS = "mut2_local_startup_cache_v3"
    private const val KEY_ACTIVE_UID = "active_uid"

    @Volatile var appStartElapsedMs: Long = 0L
        private set
    @Volatile var startupDurationMs: Long = 0L
        private set

    fun markProcessStart() { if (appStartElapsedMs == 0L) appStartElapsedMs = SystemClock.elapsedRealtime() }
    fun markFirstFrameReady() { if (appStartElapsedMs > 0L && startupDurationMs == 0L) startupDurationMs = (SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(1L) }

    fun isGooglePhoto(url: String?): Boolean =
        !url.isNullOrBlank() && (url.contains("googleusercontent.com", ignoreCase = true) || url.contains("ggpht.com", ignoreCase = true))

    fun setActiveUser(context: Context, uid: String?) {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prev = sp.getString(KEY_ACTIVE_UID, null)
        if (uid.isNullOrBlank() || (prev != null && prev != uid)) {
            sp.edit().clear().apply()
        }
        if (!uid.isNullOrBlank()) {
            sp.edit().putString(KEY_ACTIVE_UID, uid).apply()
        }
    }

    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun prefix(context: Context, uid: String?): String {
        val id = uid?.takeIf { it.isNotBlank() }
            ?: context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ACTIVE_UID, null)
        return if (id.isNullOrBlank()) "anon_" else "${id}_"
    }

    fun saveProfileSnapshot(
        context: Context,
        username: String,
        avatarUrl: String?,
        backgroundUrl: String? = null,
        backgroundType: String? = null,
        uid: String? = null,
    ) {
        val p = prefix(context, uid)
        val e = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (!uid.isNullOrBlank()) e.putString(KEY_ACTIVE_UID, uid)
        if (username.isNotBlank()) e.putString("${p}username", username)
        if (avatarUrl != null && !isGooglePhoto(avatarUrl)) e.putString("${p}avatar_url", avatarUrl)
        if (backgroundUrl != null) e.putString("${p}bg_url", backgroundUrl)
        if (backgroundType != null) e.putString("${p}bg_type", backgroundType)
        e.apply()
    }

    fun saveLocalCachedMedia(
        context: Context,
        localAvatarPath: String? = null,
        localBgPath: String? = null,
        bgType: String? = null,
        uid: String? = null,
    ) {
        val p = prefix(context, uid)
        val e = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (!uid.isNullOrBlank()) e.putString(KEY_ACTIVE_UID, uid)
        if (!localAvatarPath.isNullOrBlank()) e.putString("${p}local_avatar", localAvatarPath)
        if (!localBgPath.isNullOrBlank()) e.putString("${p}local_bg", localBgPath)
        if (!bgType.isNullOrBlank()) e.putString("${p}bg_type", bgType)
        e.apply()
    }

    fun getCachedUsername(context: Context, uid: String? = null): String {
        val p = prefix(context, uid)
        return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("${p}username", "").orEmpty()
    }

    fun getCachedAvatarUrl(context: Context, uid: String? = null): String? {
        val p = prefix(context, uid)
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val local = sp.getString("${p}local_avatar", null)
        if (!local.isNullOrBlank() && File(local).exists()) return local
        val remote = sp.getString("${p}avatar_url", null)
        return remote?.takeUnless { isGooglePhoto(it) }
    }

    fun getCachedBackgroundUrl(context: Context, uid: String? = null): String? {
        val p = prefix(context, uid)
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val local = sp.getString("${p}local_bg", null)
        return if (!local.isNullOrBlank() && File(local).exists()) local else sp.getString("${p}bg_url", null)
    }

    fun getCachedBackgroundType(context: Context, uid: String? = null): String? {
        val p = prefix(context, uid)
        return context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("${p}bg_type", null)
    }
}
