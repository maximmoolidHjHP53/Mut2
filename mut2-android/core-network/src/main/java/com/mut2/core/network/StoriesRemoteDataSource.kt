package com.mut2.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import javax.inject.Inject

@Serializable
data class ActiveStoryDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class StoryProfileDto(
    val id: String,
    val username: String? = null,
)

/** Reads active stories and the usernames of their authors. */
class StoriesRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    /** Stories that have not expired yet, newest first. */
    suspend fun activeStories(): List<ActiveStoryDto> {
        val now = Instant.now().toString()
        return supabase.from("stories").select {
            filter { gt("expires_at", now) }
            order("created_at", Order.DESCENDING)
        }.decodeList<ActiveStoryDto>()
    }

    /** Maps user id to username for the given authors. */
    suspend fun profileUsernames(userIds: List<String>): Map<String, String> {
        if (userIds.isEmpty()) return emptyMap()
        return supabase.from("profiles").select {
            filter { isIn("id", userIds) }
        }.decodeList<StoryProfileDto>()
            .associate { it.id to it.username.orEmpty() }
    }
}
