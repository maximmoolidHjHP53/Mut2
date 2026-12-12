package com.mut2.feature.auth.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth

object AuthSessionTracker {
    @Volatile var cachedClient: SupabaseClient? = null
    @Volatile var appContext: android.content.Context? = null
    val uid = kotlinx.coroutines.flow.MutableStateFlow("")

    fun currentUid(): String = cachedClient?.auth?.currentUserOrNull()?.id.orEmpty()

    /** Single entry point for account changes. An empty string means signed out. */
    fun onSessionChanged(newUid: String) {
        val previous = uid.value
        if (previous == newUid) return
        uid.value = newUid
        // Only clear when switching or signing out, not on a normal cold start.
        if (previous.isNotBlank()) {
            appContext?.getSharedPreferences("mut2_local_startup_cache_v3", android.content.Context.MODE_PRIVATE)
                ?.edit()?.clear()?.apply()
        }
    }
}
