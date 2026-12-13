package com.mut2.app.diagnosis

import com.mut2.feature.auth.data.AuthSessionTracker
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

@Serializable
private data class DiagProfile(
    val id: String,
    val username: String? = null,
    @SerialName("profile_image_url") val profileImageUrl: String? = null,
    @SerialName("followers_count") val followersCount: Int? = 0,
    @SerialName("following_count") val followingCount: Int? = 0,
)

@Serializable
private data class DiagEdge(
    @SerialName("follower_id") val followerId: String,
    @SerialName("following_id") val followingId: String,
)

private fun httpStatus(url: String): Int? = runCatching {
    (URL(url).openConnection() as HttpURLConnection).run {
        requestMethod = "HEAD"
        connectTimeout = 8_000
        readTimeout = 8_000
        try { responseCode } finally { disconnect() }
    }
}.getOrNull()

/** Live account checks for the System Diagnosis screen. Runs on the IO dispatcher. */
suspend fun accountDiagnosisChecks(): List<DiagnosticCheck> {
    val out = mutableListOf<DiagnosticCheck>()
    fun add(id: String, title: String, category: String, ok: Boolean, detail: String) {
        out.add(DiagnosticCheck(id = id, title = title, category = category, passed = ok, detail = detail))
    }

    val client = AuthSessionTracker.cachedClient
    if (client == null) {
        add("sess_client", "Supabase client ready", "Session", false, "Client not initialized yet")
        return out
    }

    // Session
    val user = runCatching { client.auth.currentUserOrNull() }.getOrNull()
    val tracked = AuthSessionTracker.uid.value
    add("sess_present", "Signed-in session", "Session", user != null,
        user?.let { "uid ${it.id.take(8)}…" } ?: "No session. Sign in again.")
    add("sess_tracker", "Session tracker matches login", "Session",
        user?.id.orEmpty() == tracked,
        "tracker=${tracked.take(8).ifEmpty { "none" }} login=${user?.id?.take(8) ?: "none"}")

    // Messages inbox, all tabs
    for (tab in listOf("primary", "general", "requests")) {
        val r = runCatching {
            client.postgrest.rpc("get_inbox", buildJsonObject { put("p_status", tab) }).data
        }
        add("inbox_$tab", "Messages inbox: $tab", "Messages", r.isSuccess,
            r.fold(
                onSuccess = { "Loaded" },
                onFailure = { "${it.javaClass.simpleName}: ${it.message?.take(160)}" },
            ))
    }

    if (user == null) return out

    // All profiles and follow rows
    val profilesResult = runCatching {
        client.from("profiles")
            .select(Columns.list("id", "username", "profile_image_url", "followers_count", "following_count"))
            .decodeList<DiagProfile>()
    }
    profilesResult.onFailure {
        add("profiles_query", "Profiles table readable", "Profile", false,
            "${it.javaClass.simpleName}: ${it.message?.take(160)}")
    }
    val profiles = profilesResult.getOrDefault(emptyList())

    val edgesResult = runCatching {
        client.from("followers").select(Columns.list("follower_id", "following_id")).decodeList<DiagEdge>()
    }
    edgesResult.onFailure {
        add("edges_query", "Follow graph readable", "Follow", false,
            "${it.javaClass.simpleName}: ${it.message?.take(160)}")
    }
    val edges = edgesResult.getOrDefault(emptyList())

    // Own profile
    val me = profiles.firstOrNull { it.id == user.id }
    add("prof_row", "Own profile row", "Profile", me != null,
        if (me != null) "@${me.username ?: "(no username)"}" else "No profiles row for this login")
    add("prof_avatar_db", "Own avatar saved in database", "Profile", me?.profileImageUrl != null,
        me?.profileImageUrl?.takeLast(50) ?: "profile_image_url is NULL")
    me?.profileImageUrl?.let { url ->
        val code = httpStatus(com.mut2.core.network.MediaUrls.publicUrl(url, "avatars") ?: url)
        add("prof_avatar_http", "Own avatar URL loads", "Profile", code == 200, "HTTP ${code ?: "no response"}")
    }

    // Follow graph integrity
    val ids = profiles.map { it.id }.toSet()
    val orphans = edges.count { it.followerId !in ids || it.followingId !in ids }
    add("edges_orphans", "No orphan follow rows", "Follow", orphans == 0,
        if (orphans == 0) "${edges.size} follow rows valid" else "$orphans rows point to missing profiles")

    // Every user
    add("users_count", "Users in database", "All users", profiles.isNotEmpty(), "${profiles.size} profiles")
    for (p in profiles) {
        val realFollowers = edges.count { it.followingId == p.id }
        val realFollowing = edges.count { it.followerId == p.id }
        val storedFollowers = p.followersCount ?: 0
        val storedFollowing = p.followingCount ?: 0
        val problems = mutableListOf<String>()
        if (p.username.isNullOrBlank()) problems.add("no username")
        if (storedFollowers != realFollowers) problems.add("followers stored $storedFollowers, real $realFollowers")
        if (storedFollowing != realFollowing) problems.add("following stored $storedFollowing, real $realFollowing")
        val avatar = p.profileImageUrl
        val code = avatar?.let { httpStatus(com.mut2.core.network.MediaUrls.publicUrl(it, "avatars") ?: it) }
        if (avatar != null && code != 200) problems.add("avatar HTTP ${code ?: "no response"}")
        val photo = if (avatar == null) "no photo" else "photo HTTP $code"
        add("user_${p.id}", "@${p.username ?: "(no username)"}", "All users",
            problems.isEmpty(),
            if (problems.isEmpty()) "OK · $photo · followers $storedFollowers · following $storedFollowing"
            else problems.joinToString(" · "))
    }
    return out
}
