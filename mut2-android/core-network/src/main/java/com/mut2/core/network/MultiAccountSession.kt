package com.mut2.core.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class SavedAccount(val uid: String, val label: String)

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
        val user = session.user ?: return
        val uid = user.id
        prefs().edit()
            .putString(sessionKey(uid), json.encodeToString(UserSession.serializer(), session))
            .putString(labelKey(uid), user.email ?: uid.take(8))
            .putString(KEY_ACTIVE, uid)
            .apply()
    }

    /** Called by signOut(). Removes only the active account's login. */
    override suspend fun deleteSession() {
        val sp = prefs()
        val uid = sp.getString(KEY_ACTIVE, null) ?: return
        val next = accountIds(sp).firstOrNull { it != uid }
        sp.edit().remove(sessionKey(uid)).remove(labelKey(uid)).putString(KEY_ACTIVE, next).apply()
    }

    companion object {
        const val KEY_ACTIVE = "active"
        fun sessionKey(uid: String) = "session_$uid"
        fun labelKey(uid: String) = "label_$uid"
        fun accountIds(sp: SharedPreferences): List<String> =
            sp.all.keys.filter { it.startsWith("session_") }.map { it.removePrefix("session_") }
    }
}

object SessionStore {
    @Volatile var appContext: Context? = null
    private const val PLAIN = "mut2_accounts_v1"
    private const val SECURE = "mut2_accounts_secure"

    /** Keystore-backed encrypted storage for session tokens. */
    private val secure: SharedPreferences by lazy {
        val ctx = checkNotNull(appContext) { "SessionStore.appContext not set" }
        val master = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        val enc = EncryptedSharedPreferences.create(
            ctx, SECURE, master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        migratePlain(ctx, enc)
        enc
    }

    /** One-time copy of logins saved by the earlier plain storage. */
    private fun migratePlain(ctx: Context, enc: SharedPreferences) {
        if (enc.getBoolean("migrated", false)) return
        val old = ctx.getSharedPreferences(PLAIN, Context.MODE_PRIVATE)
        val edit = enc.edit()
        for ((k, v) in old.all) if (v is String) edit.putString(k, v)
        edit.putBoolean("migrated", true).apply()
        old.edit().clear().apply()
    }

    private val manager: MultiAccountSessionManager by lazy { MultiAccountSessionManager { secure } }

    fun manager(): MultiAccountSessionManager = manager
    fun prefs(): SharedPreferences = secure
    fun activeId(): String? = secure.getString(MultiAccountSessionManager.KEY_ACTIVE, null)
    fun setActive(uid: String?) { secure.edit().putString(MultiAccountSessionManager.KEY_ACTIVE, uid).apply() }
    fun accounts(): List<SavedAccount> = MultiAccountSessionManager.accountIds(secure).map { uid ->
        SavedAccount(uid, secure.getString(MultiAccountSessionManager.labelKey(uid), null) ?: uid.take(8))
    }
}

object AccountSession {
    /** Set once at app start from the injected Supabase client. */
    @Volatile var client: SupabaseClient? = null

    /** True only while another saved account is taking over, so the signed-out screen doesn't flash. */
    @Volatile var inTransition: Boolean = false

    /** Per-account local caches to clear. Registered in Application. */
    val wipeHooks = mutableListOf<(Context) -> Unit>()

    /** Logs out the active account: removes its login and local data, then opens the next saved account. */
    suspend fun logoutCurrent(client: SupabaseClient = checkNotNull(this.client)) {
        val uid = SessionStore.activeId()
        val hasNext = SessionStore.accounts().any { it.uid != uid }
        inTransition = hasNext
        try {
            runCatching { client.auth.signOut() }
            if (uid != null) wipeLocalData(uid)
            if (hasNext) runCatching { client.auth.loadFromStorage() }
        } finally {
            inTransition = false
        }
    }

    /** Opens another saved account. Its login stays saved. */
    suspend fun switchTo(uid: String): Boolean {
        val c = client ?: return false
        if (!SessionStore.prefs().contains(MultiAccountSessionManager.sessionKey(uid))) return false
        inTransition = true
        try {
            SessionStore.setActive(uid)
            wipeCaches()
            withContext(Dispatchers.IO) { runCatching { c.auth.loadFromStorage() } }
        } finally {
            inTransition = false
        }
        return true
    }

    /** Shows sign-in without deleting any saved account. */
    suspend fun addAccount(): Boolean {
        val c = client ?: return false
        SessionStore.setActive(null)
        withContext(Dispatchers.IO) { runCatching { c.auth.clearSession() } }
        return true
    }

    suspend fun wipeLocalData(uid: String) = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(SessionStore.appContext)
        ctx.deleteSharedPreferences("mut2_follow_graph_$uid")
        ctx.deleteSharedPreferences("mut2_stories_cache_$uid")
        wipeCaches()
    }

    fun wipeCaches() {
        val ctx = checkNotNull(SessionStore.appContext)
        ctx.getSharedPreferences("mut2_local_startup_cache_v3", Context.MODE_PRIVATE).edit().clear().apply()
        wipeHooks.forEach { runCatching { it(ctx) } }
    }
}
