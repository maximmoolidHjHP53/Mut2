package com.mut2.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

@Serializable
data class CommentAuthorDto(
    val id: String,
    val username: String? = null,
    @SerialName("profile_image_url") val avatarPath: String? = null,
)

@Serializable
data class CommentDto(
    val id: String,
    @SerialName("post_id") val postId: String,
    @SerialName("user_id") val userId: String,
    val content: String = "",
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
    @SerialName("likes_count") val likesCount: Int? = 0,
    @SerialName("created_at") val createdAt: String,
    val author: CommentAuthorDto? = null,
)

@Serializable
data class CommentsPageResponse(
    val items: List<CommentDto> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

class CommentsRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    suspend fun fetchComments(
        postId: String,
        cursor: String? = null,
        limit: Int = 25,
    ): CommentsPageResponse {
        val query = buildString {
            append("comments?post_id=").append(postId)
            append("&limit=").append(limit)
            if (cursor != null) append("&cursor=").append(cursor)
        }
        val response = supabase.functions.invoke(
            function = query,
            method = HttpMethod.Get,
        )
        return response.body<CommentsPageResponse>()
    }

    suspend fun postComment(
        postId: String,
        content: String,
        parentCommentId: String? = null,
    ): CommentDto {
        val response = supabase.functions.invoke(
            function = "comments",
            body = buildJsonObject {
                put("post_id", postId)
                put("content", content)
                if (parentCommentId != null) put("parent_comment_id", parentCommentId)
            },
            headers = Headers.build {
                append(HttpHeaders.ContentType, "application/json")
            }
        )
        return response.body<CommentDto>()
    }
}
