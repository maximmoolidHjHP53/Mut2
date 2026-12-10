package com.mut2.feature.feed.viewmodel

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.mut2.core.database.FeedRepository
import com.mut2.core.database.PostEntity
import com.mut2.core.database.PostInteractionRepository
import com.mut2.core.network.MediaUrls
import com.mut2.core.network.StoriesRemoteDataSource
import com.mut2.core.ui.model.Mut2StoryUi
import com.mut2.feature.feed.model.FeedPostUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FeedViewModel @Inject constructor(
    feedRepository: FeedRepository,
    private val interactions: PostInteractionRepository,
    private val storiesSource: StoriesRemoteDataSource,
) : ViewModel() {

    /** Live, offline-first feed. Cached in viewModelScope so rotation does not refetch. */
    val posts: Flow<PagingData<FeedPostUiModel>> = feedRepository.feedPages()
        .map { pages -> pages.map { it.toFeedPostUiModel() } }
        .cachedIn(viewModelScope)

    private val _stories = MutableStateFlow<List<Mut2StoryUi>>(emptyList())

    /** Active stories, one per author, newest first. */
    val stories: StateFlow<List<Mut2StoryUi>> = _stories.asStateFlow()

    init {
        refreshStories()
    }

    fun refreshStories() {
        viewModelScope.launch {
            try {
                val firstPerAuthor = storiesSource.activeStories().distinctBy { it.userId }
                val names = storiesSource.profileUsernames(firstPerAuthor.map { it.userId })
                _stories.value = firstPerAuthor.map { story ->
                    Mut2StoryUi(id = story.userId, username = names[story.userId].orEmpty())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Keep the last list. The tray stays usable when the network drops.
            }
        }
    }

    /**
     * Saves a like or unlike. The card has already updated itself, and the repository
     * updates the cache. If the save fails, the cache is rolled back and the card resets.
     */
    fun onLikeToggle(postId: String, liked: Boolean) {
        viewModelScope.launch {
            try {
                interactions.setLiked(postId, liked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Rolled back in the repository. Nothing else to do here.
            }
        }
    }
}

private fun PostEntity.toFeedPostUiModel(): FeedPostUiModel = FeedPostUiModel(
    id = id,
    username = username,
    avatarColor = colorFor(authorId),
    avatarUrl = MediaUrls.publicUrl(avatarPath, "avatars"),
    mediaUrl = MediaUrls.publicUrl(mediaPath, "posts"),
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
    // Gradient shown behind the image while it loads, or when there is no image.
    mediaStart = colorFor(id),
    mediaEnd = colorFor(id.reversed()),
)

/** Stable color derived from a seed string, so the same user or post always gets the same color. */
private fun colorFor(seed: String): Color =
    Color(0xFF000000.toInt() or (seed.hashCode() and 0x00FFFFFF))
