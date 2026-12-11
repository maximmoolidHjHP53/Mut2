package com.mut2.feature.feed.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Immutable UI model for one feed post.
 *
 * [ageMinutes] is minutes since the post was published. The card turns it into a
 * localized relative time such as "14 hours ago".
 * [avatarUrl] and [mediaUrl] are loadable URLs. Null means the placeholder is shown.
 */
@Immutable
data class FeedPostUiModel(
    val id: String,
    val authorId: String = "",
    val username: String,
    val avatarColor: Color,
    val audioLabel: String?,
    val caption: String,
    val ageMinutes: Long,
    val likeCount: Long,
    val commentCount: Long,
    val shareCount: Long,
    val isLiked: Boolean,
    val isBookmarked: Boolean,
    val isPortrait: Boolean,
    val isVideo: Boolean,
    val mediaStart: Color,
    val mediaEnd: Color,
    val avatarUrl: String? = null,
    val mediaUrl: String? = null,
)
