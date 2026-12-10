package com.mut2.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mut2.core.network.FeedPostDto
import java.time.OffsetDateTime

/**
 * Cached feed post. [createdAtMillis] sorts the feed locally. [createdAtIso] keeps the
 * server's exact timestamp, which the next-page cursor needs.
 */
@Entity(tableName = "posts")
data class PostEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val username: String,
    val avatarPath: String?,
    val caption: String,
    val mediaPath: String?,
    val isPortrait: Boolean,
    val isVideo: Boolean,
    val audioLabel: String?,
    val likeCount: Int,
    val commentCount: Int,
    val shareCount: Int,
    val createdAtMillis: Long,
    val createdAtIso: String,
    val likedByMe: Boolean,
    val bookmarkedByMe: Boolean,
)

fun FeedPostDto.toEntity(): PostEntity = PostEntity(
    id = id,
    authorId = authorId,
    username = username.orEmpty(),
    avatarPath = avatarPath,
    caption = caption.orEmpty(),
    mediaPath = mediaPath,
    isPortrait = isPortrait ?: false,
    isVideo = mediaType == "video",
    audioLabel = audioLabel,
    likeCount = likeCount ?: 0,
    commentCount = commentCount ?: 0,
    shareCount = shareCount ?: 0,
    createdAtMillis = OffsetDateTime.parse(createdAt).toInstant().toEpochMilli(),
    createdAtIso = createdAt,
    likedByMe = likedByMe ?: false,
    // Bookmarks are not wired yet, so this stays false.
    bookmarkedByMe = false,
)
