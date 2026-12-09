package com.mut2.feature.feed.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.mut2.core.ui.model.Mut2StoryUi

/**
 * Immutable UI model for one feed post.
 *
 * [ageMinutes] is minutes since the post was published. The card turns it into a
 * localized relative time such as "14 hours ago".
 */
@Immutable
data class FeedPostUiModel(
    val id: String,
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
)

/**
 * MOCK DATA for the Phase 1 UI only. The media is a gradient stand-in, not a photo.
 * Replace this object with the real feed source when Supabase is wired in.
 */
object FakeFeedData {

    val stories: List<Mut2StoryUi> = listOf(
        Mut2StoryUi(id = "story_1", username = "river.notes"),
        Mut2StoryUi(id = "story_2", username = "sara_alwan"),
        Mut2StoryUi(id = "story_3", username = "kenji_sora"),
        Mut2StoryUi(id = "story_4", username = "mateo.luna"),
    )

    val posts: List<FeedPostUiModel> = listOf(
        FeedPostUiModel(
            id = "post_1",
            username = "river.notes",
            avatarColor = Color(0xFF3D5A80),
            audioLabel = "Original audio",
            caption = "Golden hour on the ridge. Finally got the shot I have been chasing all month.",
            ageMinutes = 840L,
            likeCount = 1097L,
            commentCount = 6L,
            shareCount = 14L,
            isLiked = false,
            isBookmarked = false,
            isPortrait = false,
            isVideo = true,
            mediaStart = Color(0xFF0D1B2A),
            mediaEnd = Color(0xFFE76F51),
        ),
        FeedPostUiModel(
            id = "post_2",
            username = "sara_alwan",
            avatarColor = Color(0xFF8A5A44),
            audioLabel = null,
            caption = "صباح الخير من عمّان. القهوة الأولى دائمًا أفضل مع كتاب جديد.",
            ageMinutes = 200L,
            likeCount = 2483L,
            commentCount = 48L,
            shareCount = 9L,
            isLiked = true,
            isBookmarked = true,
            isPortrait = true,
            isVideo = false,
            mediaStart = Color(0xFF2B2D42),
            mediaEnd = Color(0xFF8D99AE),
        ),
        FeedPostUiModel(
            id = "post_3",
            username = "kenji_sora",
            avatarColor = Color(0xFF2A9D8F),
            audioLabel = "Night drive mix",
            caption = "雨上がりの帰り道。空気がきれいで、少し遠回りして歩いて帰りました。",
            ageMinutes = 45L,
            likeCount = 312L,
            commentCount = 12L,
            shareCount = 3L,
            isLiked = false,
            isBookmarked = false,
            isPortrait = true,
            isVideo = false,
            mediaStart = Color(0xFF1B263B),
            mediaEnd = Color(0xFF778DA9),
        ),
        FeedPostUiModel(
            id = "post_4",
            username = "mateo.luna",
            avatarColor = Color(0xFFE9C46A),
            audioLabel = "Original audio",
            caption = "Primer día de la semana y ya tengo ganas de que llegue el fin de semana. ¿Alguien más?",
            ageMinutes = 2880L,
            likeCount = 57L,
            commentCount = 21L,
            shareCount = 2L,
            isLiked = false,
            isBookmarked = false,
            isPortrait = false,
            isVideo = false,
            mediaStart = Color(0xFF264653),
            mediaEnd = Color(0xFF2A9D8F),
        ),
    )
}
