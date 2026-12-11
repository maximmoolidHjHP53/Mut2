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
                    val rawItems = commentsSource.fetchComments(postId = postId).items
                    val authorsByCommentId = rawItems.associate { it.id to (it.author?.username ?: "user") }
                    rawItems.map { dto ->
                        dto.toCommentUiModel(
                            parentAuthorName = dto.parentCommentId?.let { authorsByCommentId[it] }
                        )
                    }
                }
                _activeComments.value = orderThreadedComments(mapped)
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
        parentCommentId: String? = null,
        replyToUsername: String? = null,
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
            parentCommentId = parentCommentId,
            replyToUsername = replyToUsername,
            age = justNowLabel,
            likeCount = 0L,
        )
        _activeComments.value = orderThreadedComments(listOf(optimistic) + _activeComments.value)

        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    commentsSource.postComment(
                        postId = postId,
                        content = clean,
                        mediaUrl = gifUrl,
                        parentCommentId = parentCommentId,
                    )
                }
                val updated = _activeComments.value.map {
                    if (it.id == optimistic.id) {
                        saved.toCommentUiModel(
                            fallbackUsername = displayUser,
                            fallbackAvatarUrl = selfAvatarUrl,
                            parentAuthorName = replyToUsername,
                        )
                    } else {
                        it
                    }
                }
                _activeComments.value = orderThreadedComments(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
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

private fun orderThreadedComments(all: List<CommentUiModel>): List<CommentUiModel> {
    val topLevel = all.filter { it.parentCommentId == null }
    val repliesByParent = all.filter { it.parentCommentId != null }.groupBy { it.parentCommentId }
    val result = ArrayList<CommentUiModel>(all.size)
    val placed = HashSet<String>(all.size)
    for (parent in topLevel) {
        if (placed.add(parent.id)) result.add(parent)
        val children = repliesByParent[parent.id].orEmpty().asReversed()
        for (child in children) {
            if (placed.add(child.id)) result.add(child)
        }
    }
    for (item in all) {
        if (placed.add(item.id)) result.add(item)
    }
    return result
}

private fun CommentDto.toCommentUiModel(
    fallbackUsername: String = "user",
    fallbackAvatarUrl: String? = null,
    parentAuthorName: String? = null,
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
        parentCommentId = parentCommentId,
        replyToUsername = parentAuthorName,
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
