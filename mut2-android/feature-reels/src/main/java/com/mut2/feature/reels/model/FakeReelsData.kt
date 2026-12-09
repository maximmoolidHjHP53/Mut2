package com.mut2.feature.reels.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class ReelUiModel(
    val id: String,
    val username: String,
    val avatarColor: Color,
    val caption: String,
    val audioLabel: String,
    val likeCount: Long,
    val commentCount: Long,
    val shareCount: Long,
    val bookmarkCount: Long,
    val isLiked: Boolean,
    val isBookmarked: Boolean,
    val isFollowing: Boolean,
    val mediaStart: Color,
    val mediaEnd: Color,
)

/** MOCK DATA for Phase 1 only. Gradient stand-ins, not video. */
object FakeReelsData {

    val reels: List<ReelUiModel> = listOf(
        ReelUiModel(
            id = "reel_1",
            username = "river.notes",
            avatarColor = Color(0xFF3D5A80),
            caption = "Ridge at sunrise. Worth the 4am alarm every time.",
            audioLabel = "Original audio",
            likeCount = 7698L,
            commentCount = 447L,
            shareCount = 211L,
            bookmarkCount = 723L,
            isLiked = false,
            isBookmarked = false,
            isFollowing = false,
            mediaStart = Color(0xFF0D1B2A),
            mediaEnd = Color(0xFFE76F51),
        ),
        ReelUiModel(
            id = "reel_2",
            username = "sara_alwan",
            avatarColor = Color(0xFF8A5A44),
            caption = "قهوة وكتاب ومطر خفيف. يوم مثالي.",
            audioLabel = "Rainy café",
            likeCount = 2483L,
            commentCount = 48L,
            shareCount = 9L,
            bookmarkCount = 130L,
            isLiked = true,
            isBookmarked = true,
            isFollowing = true,
            mediaStart = Color(0xFF2B2D42),
            mediaEnd = Color(0xFF8D99AE),
        ),
        ReelUiModel(
            id = "reel_3",
            username = "kenji_sora",
            avatarColor = Color(0xFF2A9D8F),
            caption = "雨上がりの街を歩く。",
            audioLabel = "Night drive mix",
            likeCount = 312L,
            commentCount = 12L,
            shareCount = 3L,
            bookmarkCount = 21L,
            isLiked = false,
            isBookmarked = false,
            isFollowing = false,
            mediaStart = Color(0xFF1B263B),
            mediaEnd = Color(0xFF778DA9),
        ),
        ReelUiModel(
            id = "reel_4",
            username = "mateo.luna",
            avatarColor = Color(0xFFE9C46A),
            caption = "Lunes de playa. ¿Quién se apunta?",
            audioLabel = "Original audio",
            likeCount = 57L,
            commentCount = 21L,
            shareCount = 2L,
            bookmarkCount = 4L,
            isLiked = false,
            isBookmarked = false,
            isFollowing = false,
            mediaStart = Color(0xFF264653),
            mediaEnd = Color(0xFF2A9D8F),
        ),
    )
}
