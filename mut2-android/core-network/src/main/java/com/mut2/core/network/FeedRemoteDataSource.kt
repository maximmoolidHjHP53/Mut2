package com.mut2.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** One row returned by the feed_page RPC. Field names match the SQL columns. */
@Serializable
data class FeedPostDto(
    val id: String,
    @SerialName("author_id") val authorId: String,
    val username: String,
    @SerialName("avatar_path") val avatarPath: String? = null,
    val caption: String = "",
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("is_portrait") val isPortrait: Boolean = false,
    @SerialName("is_video") val isVideo: Boolean = false,
    @SerialName("audio_label") val audioLabel: String? = null,
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("share_count") val shareCount: Int = 0,
    @SerialName("created_at") val createdAt: String,
    @SerialName("liked_by_me") val likedByMe: Boolean = false,
    @SerialName("bookmarked_by_me") val bookmarkedByMe: Boolean = false,
)

@Serializable
private data class FeedPageParams(
    @SerialName("p_cursor_created_at") val cursorCreatedAt: String?,
    @SerialName("p_cursor_id") val cursorId: String?,
    @SerialName("p_limit") val limit: Int,
)

/** Calls the feed_page RPC. Pass null cursors for the first page. */
class FeedRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    suspend fun fetchPage(
        cursorCreatedAt: String?,
        cursorId: String?,
        limit: Int,
    ): List<FeedPostDto> =
        supabase.postgrest
            .rpc(
                function = "feed_page",
                parameters = FeedPageParams(cursorCreatedAt, cursorId, limit),
            )
            .decodeList<FeedPostDto>()
}
