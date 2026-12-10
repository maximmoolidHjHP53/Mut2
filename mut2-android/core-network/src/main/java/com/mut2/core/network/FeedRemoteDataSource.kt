package com.mut2.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.call.body
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

/** One row from rank-feed or public.get_mut2_feed(). */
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

@Serializable
private data class RankedFeedResponse(
    val items: List<FeedPostDto> = emptyList(),
    val ranked: Boolean = false,
    @SerialName("next_cursor") val nextCursor: String? = null,
)

/** Calls the Groq-backed rank-feed Edge Function, falling back to get_mut2_feed RPC if needed. */
class FeedRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    suspend fun fetchPage(
        cursorCreatedAt: String?,
        @Suppress("UNUSED_PARAMETER") cursorId: String?,
        limit: Int,
    ): List<FeedPostDto> {
        return try {
            val response = supabase.functions.invoke(
                function = "rank-feed",
                body = buildJsonObject {
                    if (cursorCreatedAt != null) put("cursor", cursorCreatedAt)
                    put("limit", limit)
                },
                headers = Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                }
            )
            response.body<RankedFeedResponse>().items
        } catch (_: Exception) {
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
    }
}
