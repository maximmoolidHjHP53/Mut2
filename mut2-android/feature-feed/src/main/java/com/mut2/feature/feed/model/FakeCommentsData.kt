package com.mut2.feature.feed.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** One comment row. [age] is a preformatted short label such as "2w". */
@Immutable
data class CommentUiModel(
    val id: String,
    val username: String,
    val avatarColor: Color,
    val text: String,
    val age: String,
    val likeCount: Long,
    val isLiked: Boolean = false,
    val imageStart: Color? = null,
    val imageEnd: Color? = null,
)

/** MOCK DATA for Phase 1 only. Replace with the real comments source in Phase 2. */
object FakeCommentsData {

    val currentUsername: String = "you"
    val currentUserAvatarColor: Color = Color(0xFF8B7CFF)

    val comments: List<CommentUiModel> = listOf(
        CommentUiModel(
            id = "c_1",
            username = "sara_alwan",
            avatarColor = Color(0xFF8A5A44),
            text = "This light is unreal. Where was this taken?",
            age = "2w",
            likeCount = 48L,
        ),
        CommentUiModel(
            id = "c_2",
            username = "mateo.luna",
            avatarColor = Color(0xFFE9C46A),
            text = "Saving this for my next trip.",
            age = "1w",
            likeCount = 7L,
            isLiked = true,
        ),
        CommentUiModel(
            id = "c_3",
            username = "kenji_sora",
            avatarColor = Color(0xFF2A9D8F),
            text = "Ha, same feeling after the rain.",
            age = "5d",
            likeCount = 0L,
            imageStart = Color(0xFF1B263B),
            imageEnd = Color(0xFF778DA9),
        ),
    )
}
