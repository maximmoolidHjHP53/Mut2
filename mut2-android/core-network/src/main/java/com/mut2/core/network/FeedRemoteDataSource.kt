package com.mut2.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

/** One row from public.get_mut2_feed(). Field names match the SQL columns. */
@Serializable
data class FeedPostDto(
    val id: String,
    @SerialName("user_id") val authorId: String,
    val username: String? = null,
    @SerialName("profile_image_url") val avatarPath: String? = null,
    val caption: String? = null,
    @SerialName("image_url") val mediaPath: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("audio_label") val audioLabel: String? = null,
    @SerialName("is_portrait") val isPortrait: Boolean? = null,
    @SerialName("likes_count") val likeCount: Int? = null,
    @SerialName("comments_count") val commentCount: Int? = null,
    @SerialName("shares_count") val shareCount: Int? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("liked_by_me") val likedByMe: Boolean? = null,
)

/** Calls public.get_mut2_feed. Pass a null cursor for the first page. */
class FeedRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    /**
     * [cursorCreatedAt] is the created_at of the last item already shown.
     * [cursorId] is accepted for the paging layer's signature; the server orders
     * by created_at, so only the timestamp is sent.
     */
    suspend fun fetchPage(
        cursorCreatedAt: String?,
        @Suppress("UNUSED_PARAMETER") cursorId: String?,
        limit: Int,
    ): List<FeedPostDto> =
        supabase.postgrest
            .rpc(
                function = "get_mut2_feed",
                parameters = buildJsonObject {
                    put("p_cursor", cursorCreatedAt)
                    put("p_limit", limit)
                },
            )
            .decodeList<FeedPostDto>()
}
