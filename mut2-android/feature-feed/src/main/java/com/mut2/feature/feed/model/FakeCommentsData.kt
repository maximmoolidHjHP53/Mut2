package com.mut2.feature.feed.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class CommentUiModel(
    val id: String,
    val username: String,
    val avatarColor: Color,
    val avatarUrl: String? = null,
    val text: String,
    val gifUrl: String? = null,
    val parentCommentId: String? = null,
    val replyToUsername: String? = null,
    val age: String,
    val likeCount: Long,
    val isLiked: Boolean = false,
    val imageStart: Color? = null,
    val imageEnd: Color? = null,
)
