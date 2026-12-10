package com.mut2.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable
private data class PostLikeRow(
    @SerialName("post_id") val postId: String,
    @SerialName("user_id") val userId: String,
)

/** Saves likes to public.post_likes. RLS limits each user to their own rows. */
class PostLikeRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    suspend fun setLiked(postId: String, liked: Boolean) {
        val userId = supabase.auth.currentUserOrNull()?.id ?: error("Not signed in")
        if (liked) {
            supabase.from("post_likes").insert(PostLikeRow(postId = postId, userId = userId))
        } else {
            supabase.from("post_likes").delete {
                filter {
                    eq("post_id", postId)
                    eq("user_id", userId)
                }
            }
        }
    }
}
