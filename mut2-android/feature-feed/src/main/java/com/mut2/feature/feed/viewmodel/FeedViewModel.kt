package com.mut2.feature.feed.viewmodel

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.mut2.core.database.FeedRepository
import com.mut2.core.database.PostEntity
import com.mut2.feature.feed.model.FeedPostUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@HiltViewModel
class FeedViewModel @Inject constructor(
    feedRepository: FeedRepository,
) : ViewModel() {

    /** Live, offline-first feed. Cached in viewModelScope so rotation does not refetch. */
    val posts: Flow<PagingData<FeedPostUiModel>> = feedRepository.feedPages()
        .map { pages -> pages.map { it.toFeedPostUiModel() } }
        .cachedIn(viewModelScope)
}

private fun PostEntity.toFeedPostUiModel(): FeedPostUiModel = FeedPostUiModel(
    id = id,
    username = username,
    avatarColor = colorFor(authorId),
    audioLabel = audioLabel,
    caption = caption,
    ageMinutes = ((System.currentTimeMillis() - createdAtMillis) / 60_000L).coerceAtLeast(0L),
    likeCount = likeCount.toLong(),
    commentCount = commentCount.toLong(),
    shareCount = shareCount.toLong(),
    isLiked = likedByMe,
    isBookmarked = bookmarkedByMe,
    isPortrait = isPortrait,
    isVideo = isVideo,
    // Placeholder gradients until real media loads (Coil, in a later batch).
    mediaStart = colorFor(id),
    mediaEnd = colorFor(id.reversed()),
)

/** Stable color derived from a seed string, so the same user or post always gets the same color. */
private fun colorFor(seed: String): Color =
    Color(0xFF000000.toInt() or (seed.hashCode() and 0x00FFFFFF))
