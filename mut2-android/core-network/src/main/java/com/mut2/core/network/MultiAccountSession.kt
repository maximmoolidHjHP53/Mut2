package com.mut2.core.network

import android.content.Context
import android.content.SharedPreferences
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.serialization.json.Json

/** Saves one login per account on this device. Only the active account is loaded. */
class MultiAccountSessionManager(
    private val prefs: () -> SharedPreferences,
) : SessionManager {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun loadSession(): UserSession? {
        val sp = prefs()
        val uid = sp.getString(KEY_ACTIVE, null) ?: return null
        val raw = sp.getString(sessionKey(uid), null) ?: return null
        return runCatching { json.decodeFromString(UserSession.serializer(), raw) }.getOrNull()
    }

    override suspend fun saveSession(session: UserSession) {
        val uid = session.user?.id ?: return
        prefs().edit()
            .putString(sessionKey(uid), json.encodeToString(UserSession.serializer(), session))
            .putString(KEY_ACTIVE, uid)
            .apply()
    }

    /** Called by signOut(). Removes only the active account's login. */
    override suspend fun deleteSession() {
        val sp = prefs()
        val uid = sp.getString(KEY_ACTIVE, null) ?: return
        val next = accountIds(sp).firstOrNull { it != uid }
        sp.edit().remove(sessionKey(uid)).putString(KEY_ACTIVE, next).apply()
    }

    companion object {
        const val KEY_ACTIVE = "active"
        fun sessionKey(uid: String) = "session_$uid"
        fun accountIds(sp: SharedPreferences): List<String> =
            sp.all.keys.filter { it.startsWith("session_") }.map { it.removePrefix("session_") }
    }
}

object SessionStore {
    @Volatile var appContext: Context? = null

    private val manager: MultiAccountSessionManager by lazy {
        MultiAccountSessionManager { prefs() }
    }

    fun manager(): MultiAccountSessionManager = manager
    fun prefs(): SharedPreferences =
        checkNotNull(appContext) { "SessionStore.appContext not set" }
            .getSharedPreferences("mut2_accounts_v1", Context.MODE_PRIVATE)
    fun activeId(): String? = prefs().getString(MultiAccountSessionManager.KEY_ACTIVE, null)
    fun accountIds(): List<String> = MultiAccountSessionManager.accountIds(prefs())
}

object AccountSession {
    /** Logs out the active account: removes its login and all of its local data. */
    suspend fun logoutCurrent(client: SupabaseClient) {
        val uid = SessionStore.activeId()
        runCatching { client.auth.signOut() }
        if (uid != null) wipeLocalData(uid)
        if (SessionStore.activeId() != null) runCatching { client.auth.loadFromStorage() }
    }

    /** Opens another saved account. Its login stays saved. */
    suspend fun switchTo(client: SupabaseClient, uid: String): Boolean {
        val sp = SessionStore.prefs()
        if (!sp.contains(MultiAccountSessionManager.sessionKey(uid))) return false
        sp.edit().putString(MultiAccountSessionManager.KEY_ACTIVE, uid).apply()
        runCatching { client.auth.loadFromStorage() }
        return true
    }

    fun wipeLocalData(uid: String) {
        val ctx = checkNotNull(SessionStore.appContext)
        ctx.getSharedPreferences("mut2_local_startup_cache_v3", Context.MODE_PRIVATE).edit().clear().apply()
        ctx.deleteSharedPreferences("mut2_follow_graph_$uid")
        ctx.deleteSharedPreferences("mut2_stories_cache_$uid")
        ctx.deleteDatabase("mut2.db")
    }
}
