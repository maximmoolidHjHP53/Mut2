package com.mut2.core.ui.model

data class Mut2StoryUi(
    val id: String,
    val username: String,
)

data class Mut2PostUi(
    val id: String,
    val username: String,
    val timestamp: String,
    val audioTrack: String? = null,
    val isPortrait: Boolean = false,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val repostCount: Long = 0L,
    val shareCount: Long = 0L,
    val isLiked: Boolean = false,
    val isBookmarked: Boolean = false,
)
