package com.mut2.core.network

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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
    @SerialName("created_at") val createdAt: String = "",
    val author: CommentAuthorDto? = null,
)

@Serializable
private data class RawCommentRow(
    val id: String,
    @SerialName("post_id") val postId: String,
    @SerialName("user_id") val userId: String,
    val content: String = "",
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
    @SerialName("likes_count") val likesCount: Int? = 0,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
private data class NewCommentInsert(
    @SerialName("post_id") val postId: String,
    @SerialName("user_id") val userId: String,
    val content: String,
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
)

@Serializable
data class CommentsPageResponse(
    val items: List<CommentDto> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

class CommentsRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    suspend fun fetchComments(
        postId: String,
        cursor: String? = null,
        limit: Int = 40,
    ): CommentsPageResponse {
        val rows = supabase.from("comments")
            .select(
                Columns.list(
                    "id",
                    "post_id",
                    "user_id",
                    "content",
                    "media_url",
                    "parent_comment_id",
                    "likes_count",
                    "created_at",
                )
            ) {
                filter {
                    eq("post_id", postId)
                    if (cursor != null) lt("created_at", cursor)
                }
                order("created_at", Order.DESCENDING)
                limit(limit.toLong())
            }
            .decodeList<RawCommentRow>()

        val authorIds = rows.map { it.userId }.distinct()
        val authorsById = if (authorIds.isEmpty()) {
            emptyMap()
        } else {
            runCatching {
                supabase.from("profiles")
                    .select(Columns.list("id", "username", "profile_image_url")) {
                        filter { isIn("id", authorIds) }
                    }
                    .decodeList<CommentAuthorDto>()
                    .associateBy { it.id }
            }.getOrDefault(emptyMap())
        }

        val mapped = rows.map { row ->
            CommentDto(
                id = row.id,
                postId = row.postId,
                userId = row.userId,
                content = row.content,
                mediaUrl = row.mediaUrl,
                parentCommentId = row.parentCommentId,
                likesCount = row.likesCount,
                createdAt = row.createdAt,
                author = authorsById[row.userId],
            )
        }
        return CommentsPageResponse(
            items = mapped,
            nextCursor = mapped.lastOrNull()?.createdAt,
        )
    }

    suspend fun postComment(
        postId: String,
        content: String,
        mediaUrl: String? = null,
        parentCommentId: String? = null,
    ): CommentDto {
        val uid = supabase.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val inserted = supabase.from("comments")
            .insert(
                NewCommentInsert(
                    postId = postId,
                    userId = uid,
                    content = content,
                    mediaUrl = mediaUrl,
                    parentCommentId = parentCommentId,
                )
            ) {
                select(
                    Columns.list(
                        "id",
                        "post_id",
                        "user_id",
                        "content",
                        "media_url",
                        "parent_comment_id",
                        "likes_count",
                        "created_at",
                    )
                )
            }
            .decodeSingle<RawCommentRow>()

        val author = runCatching {
            supabase.from("profiles")
                .select(Columns.list("id", "username", "profile_image_url")) {
                    filter { eq("id", uid) }
                }
                .decodeSingleOrNull<CommentAuthorDto>()
        }.getOrNull()

        return CommentDto(
            id = inserted.id,
            postId = inserted.postId,
            userId = inserted.userId,
            content = inserted.content,
            mediaUrl = inserted.mediaUrl,
            parentCommentId = inserted.parentCommentId,
            likesCount = inserted.likesCount,
            createdAt = inserted.createdAt,
            author = author,
        )
    }
}
