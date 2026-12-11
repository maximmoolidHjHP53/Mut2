package com.mut2.feature.auth.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth

object AuthSessionTracker {
    @Volatile var cachedClient: SupabaseClient? = null
    fun currentUid(): String = cachedClient?.auth?.currentUserOrNull()?.id.orEmpty()
}
