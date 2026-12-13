package com.mut2.core.network

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class FollowPairRow(
    @SerialName("follower_id") val followerId: String,
    @SerialName("following_id") val followingId: String,
)

data class FollowGraphSnapshot(
    val currentUserId: String,
    val followingIds: Set<String>,
    val followerIds: Set<String>,
)

@Singleton
class FollowRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
    @ApplicationContext private val context: Context,
) {
    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    private fun prefs() = context.applicationContext.getSharedPreferences(
        "mut2_follow_graph_${currentUserId() ?: "anon"}",
        Context.MODE_PRIVATE,
    )

    fun getCachedGraph(): FollowGraphSnapshot {
        val uid = currentUserId().orEmpty()
        val sp = prefs()
        return FollowGraphSnapshot(
            currentUserId = uid,
            followingIds = sp.getStringSet("following_ids", emptySet()).orEmpty(),
            followerIds = sp.getStringSet("follower_ids", emptySet()).orEmpty(),
        )
    }

    suspend fun fetchGraph(): FollowGraphSnapshot {
        val uid = currentUserId() ?: return FollowGraphSnapshot("", emptySet(), emptySet())
        val rows = supabase.from("followers")
            .select(Columns.list("follower_id", "following_id")) {
                filter {
                    or {
                        eq("follower_id", uid)
                        eq("following_id", uid)
                    }
                }
            }
            .decodeList<FollowPairRow>()

        val following = rows.filter { it.followerId == uid }.map { it.followingId }.toSet()
        val followers = rows.filter { it.followingId == uid }.map { it.followerId }.toSet()

        if (FollowWriteQueue.anyPending()) {
            return FollowGraphSnapshot(uid, prefs().getStringSet("following_ids", emptySet()).orEmpty(), followers)
        }
        prefs().edit()
            .putStringSet("following_ids", following)
            .putStringSet("follower_ids", followers)
            .apply()

        return FollowGraphSnapshot(uid, following, followers)
    }

    suspend fun setFollowing(targetUserId: String, follow: Boolean) {
        FollowWriteQueue.lockFor(targetUserId).lock()
        try { setFollowingUnlocked(targetUserId, follow) } finally { FollowWriteQueue.lockFor(targetUserId).unlock() }
    }

    private suspend fun setFollowingUnlocked(targetUserId: String, follow: Boolean) {
        val uid = currentUserId() ?: error("Not signed in")
        if (targetUserId.isBlank() || targetUserId == uid) return

        // Update local cache immediately
        val current = prefs().getStringSet("following_ids", emptySet()).orEmpty().toMutableSet()
        if (follow) current.add(targetUserId) else current.remove(targetUserId)
        prefs().edit().putStringSet("following_ids", current).apply()

        if (follow) {
            supabase.from("followers").upsert(
                listOf(FollowPairRow(followerId = uid, followingId = targetUserId))
            ) {
                onConflict = "follower_id,following_id"
            }
        } else {
            supabase.from("followers").delete {
                filter {
                    eq("follower_id", uid)
                    eq("following_id", targetUserId)
                }
            }
        }
    }
}
