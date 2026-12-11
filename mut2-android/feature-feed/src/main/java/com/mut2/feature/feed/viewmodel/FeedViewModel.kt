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
import com.mut2.core.network.CommentDto
import com.mut2.core.network.CommentsRemoteDataSource
import com.mut2.core.network.MediaUrls
import com.mut2.core.network.StoriesRemoteDataSource
import com.mut2.core.ui.model.Mut2StoryUi
import com.mut2.feature.feed.model.CommentUiModel
import com.mut2.feature.feed.model.FeedPostUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime
import javax.inject.Inject

@HiltViewModel
class FeedViewModel @Inject constructor(
    feedRepository: FeedRepository,
    private val interactions: PostInteractionRepository,
    private val storiesSource: StoriesRemoteDataSource,
    private val commentsSource: CommentsRemoteDataSource,
) : ViewModel() {

    val posts: Flow<PagingData<FeedPostUiModel>> = feedRepository.feedPages()
        .map { pages -> pages.map { it.toFeedPostUiModel() } }
        .cachedIn(viewModelScope)

    private val _stories = MutableStateFlow<List<Mut2StoryUi>>(emptyList())
    val stories: StateFlow<List<Mut2StoryUi>> = _stories.asStateFlow()

    private val _activeComments = MutableStateFlow<List<CommentUiModel>>(emptyList())
    val activeComments: StateFlow<List<CommentUiModel>> = _activeComments.asStateFlow()

    private val _commentsLoading = MutableStateFlow(false)
    val commentsLoading: StateFlow<Boolean> = _commentsLoading.asStateFlow()

    init {
        refreshStories()
    }

    fun refreshStories() {
        viewModelScope.launch {
            val currentUid = storiesSource.currentUserId()
            val selfItem = Mut2StoryUi(
                id = currentUid ?: "self_story",
                username = "Your story",
            )
            _stories.value = listOf(selfItem)
            try {
                val firstPerAuthor = storiesSource.activeStories()
                    .distinctBy { it.userId }
                    .filter { it.userId != currentUid }
                val names = storiesSource.profileUsernames(firstPerAuthor.map { it.userId })
                val others = firstPerAuthor.map { story ->
                    Mut2StoryUi(id = story.userId, username = names[story.userId].orEmpty())
                }
                _stories.value = listOf(selfItem) + others
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun loadCommentsForPost(postId: String) {
        _activeComments.value = emptyList()
        _commentsLoading.value = true
        viewModelScope.launch {
            try {
                val mapped = withContext(Dispatchers.IO) {
                    commentsSource.fetchComments(postId = postId).items.map { it.toCommentUiModel() }
                }
                _activeComments.value = mapped
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                _commentsLoading.value = false
            }
        }
    }

    fun submitComment(
        postId: String,
        text: String,
        justNowLabel: String,
        gifUrl: String? = null,
        selfUsername: String = "",
        selfAvatarUrl: String? = null,
    ) {
        val clean = text.trim()
        if (clean.isEmpty() && gifUrl.isNullOrBlank()) return

        val displayUser = selfUsername.ifBlank { "you" }
        val optimistic = CommentUiModel(
            id = "local_${System.nanoTime()}",
            username = displayUser,
            avatarColor = Color(0xFF8B7CFF),
            avatarUrl = selfAvatarUrl,
            text = clean,
            gifUrl = gifUrl,
            age = justNowLabel,
            likeCount = 0L,
        )
        _activeComments.value = listOf(optimistic) + _activeComments.value

        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    commentsSource.postComment(
                        postId = postId,
                        content = clean,
                        mediaUrl = gifUrl,
                    )
                }
                _activeComments.value = _activeComments.value.map {
                    if (it.id == optimistic.id) {
                        saved.toCommentUiModel(
                            fallbackUsername = displayUser,
                            fallbackAvatarUrl = selfAvatarUrl,
                        )
                    } else {
                        it
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep optimistic comment visible or reload
            }
        }
    }

    fun onLikeToggle(postId: String, liked: Boolean) {
        viewModelScope.launch {
            try {
                interactions.setLiked(postId, liked)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }
}

private fun CommentDto.toCommentUiModel(
    fallbackUsername: String = "user",
    fallbackAvatarUrl: String? = null,
): CommentUiModel {
    val name = author?.username?.takeIf { it.isNotBlank() } ?: fallbackUsername
    val resolvedAvatar = MediaUrls.publicUrl(author?.avatarPath, "avatars") ?: fallbackAvatarUrl
    val resolvedGif = mediaUrl?.takeIf { it.isNotBlank() }?.let { raw ->
        if (raw.startsWith("http://") || raw.startsWith("https://")) raw
        else MediaUrls.publicUrl(raw, "posts")
    }
    val ageLabel = try {
        val mins = ((System.currentTimeMillis() - OffsetDateTime.parse(createdAt).toInstant().toEpochMilli()) / 60_000L).coerceAtLeast(0L)
        when {
            mins < 1L -> "now"
            mins < 60L -> "${mins}m"
            mins < 1440L -> "${mins / 60L}h"
            mins < 10080L -> "${mins / 1440L}d"
            else -> "${mins / 10080L}w"
        }
    } catch (_: Exception) {
        "now"
    }
    return CommentUiModel(
        id = id,
        username = name,
        avatarColor = colorFor(userId),
        avatarUrl = resolvedAvatar,
        text = content,
        gifUrl = resolvedGif,
        age = ageLabel,
        likeCount = (likesCount ?: 0).toLong(),
    )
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
    mediaStart = colorFor(id),
    mediaEnd = colorFor(id.reversed()),
)

private fun colorFor(seed: String): Color =
    Color(0xFF000000.toInt() or (seed.hashCode() and 0x00FFFFFF))
