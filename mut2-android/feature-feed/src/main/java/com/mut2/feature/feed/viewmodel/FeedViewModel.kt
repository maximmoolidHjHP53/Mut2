package com.mut2.feature.feed.viewmodel

import com.mut2.core.network.FollowWriteQueue
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.mut2.core.database.FeedRepository
import com.mut2.core.database.PostEntity
import com.mut2.core.database.PostInteractionRepository
import com.mut2.core.network.ActiveStoryDto
import com.mut2.core.network.CommentDto
import com.mut2.core.network.CommentsRemoteDataSource
import com.mut2.core.network.FollowGraphSnapshot
import com.mut2.core.network.FollowRemoteDataSource
import com.mut2.core.network.MediaUrls
import com.mut2.core.network.StoriesRemoteDataSource
import com.mut2.core.ui.cache.Mut2StartupCache
import com.mut2.core.ui.model.Mut2StoryUi
import com.mut2.feature.feed.model.CommentUiModel
import com.mut2.feature.feed.model.FeedPostUiModel
import com.mut2.feature.feed.ui.components.PickedStoryMedia
import com.mut2.feature.feed.ui.components.StoryAuthorGroupUi
import com.mut2.feature.feed.ui.components.StorySlideUi
import com.mut2.feature.feed.ui.components.StoryViewerItemUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.OffsetDateTime
import javax.inject.Inject

@HiltViewModel
class FeedViewModel @Inject constructor(
    feedRepository: FeedRepository,
    private val interactions: PostInteractionRepository,
    private val storiesSource: StoriesRemoteDataSource,
    private val commentsSource: CommentsRemoteDataSource,
    private val followSource: FollowRemoteDataSource,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _feedRefreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val feedRefreshEvents = _feedRefreshEvents.asSharedFlow()

    fun triggerFeedRefresh() {
        _feedRefreshEvents.tryEmit(Unit)
        refreshFollowGraph()
        refreshStories()
    }

    val posts: Flow<PagingData<FeedPostUiModel>> = feedRepository.feedPages()
        .map { pages -> pages.map { it.toFeedPostUiModel() } }
        .cachedIn(viewModelScope)

    private val _followGraph = MutableStateFlow(followSource.getCachedGraph())
    val followGraph: StateFlow<FollowGraphSnapshot> = _followGraph.asStateFlow()

    fun refreshFollowGraph() {
        viewModelScope.launch {
            runCatching {
                _followGraph.value = withContext(Dispatchers.IO) { followSource.fetchGraph() }
            }
        }
    }

    fun toggleFollowUser(targetUserId: String, follow: Boolean, onSynced: () -> Unit = {}) {
        // A change for this user is still saving: ignore the tap so writes can't race
        if (com.mut2.core.network.FollowWriteQueue.lockFor(targetUserId).isLocked) return
        val prev = _followGraph.value
        val nextFollowing = if (follow) prev.followingIds + targetUserId else prev.followingIds - targetUserId
        _followGraph.value = prev.copy(followingIds = nextFollowing)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { followSource.setFollowing(targetUserId, follow) }
                refreshStories()
                onSynced()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Undo only this user's change, keep everything else as it is
                val now = _followGraph.value
                val rolled = if (follow) now.followingIds - targetUserId else now.followingIds + targetUserId
                _followGraph.value = now.copy(followingIds = rolled)
            }
        }
    }

    private fun toggleFollowUserLegacy(targetUserId: String, follow: Boolean, onSynced: () -> Unit = {}) {
        val prev = _followGraph.value
        val nextFollowing = if (follow) prev.followingIds + targetUserId else prev.followingIds - targetUserId
        _followGraph.value = prev.copy(followingIds = nextFollowing)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { followSource.setFollowing(targetUserId, follow) }
                refreshStories()
                onSynced()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _followGraph.value = prev
            }
        }
    }

    private val _stories = MutableStateFlow<List<Mut2StoryUi>>(emptyList())
    val stories: StateFlow<List<Mut2StoryUi>> = _stories.asStateFlow()

    private val _storyGroups = MutableStateFlow<List<StoryAuthorGroupUi>>(emptyList())
    val storyGroups: StateFlow<List<StoryAuthorGroupUi>> = _storyGroups.asStateFlow()

    private val _storyPublishing = MutableStateFlow(false)
    val storyPublishing: StateFlow<Boolean> = _storyPublishing.asStateFlow()

    private val _likedStoryIds = MutableStateFlow<Set<String>>(emptySet())
    val likedStoryIds: StateFlow<Set<String>> = _likedStoryIds.asStateFlow()

    private val _storyViewers = MutableStateFlow<List<StoryViewerItemUi>>(emptyList())
    val storyViewers: StateFlow<List<StoryViewerItemUi>> = _storyViewers.asStateFlow()

    private val _storyViewersLoading = MutableStateFlow(false)
    val storyViewersLoading: StateFlow<Boolean> = _storyViewersLoading.asStateFlow()

    fun onStoryViewed(storyId: String, isSelf: Boolean) {
        viewModelScope.launch {
            if (isSelf) {
                loadStoryInsights(storyId)
            } else {
                withContext(Dispatchers.IO) { storiesSource.recordView(storyId) }
                val liked = withContext(Dispatchers.IO) { storiesSource.isStoryLikedByMe(storyId) }
                if (liked) _likedStoryIds.value = _likedStoryIds.value + storyId
            }
        }
    }

    fun toggleStoryLike(storyId: String, liked: Boolean) {
        _likedStoryIds.value = if (liked) _likedStoryIds.value + storyId else _likedStoryIds.value - storyId
        viewModelScope.launch {
            withContext(Dispatchers.IO) { storiesSource.setStoryLiked(storyId, liked) }
        }
    }

    fun sendStoryReply(storyId: String, ownerId: String, text: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { storiesSource.sendStoryReply(storyId, ownerId, text) }
        }
    }

    fun loadStoryInsights(storyId: String) {
        _storyViewersLoading.value = true
        viewModelScope.launch {
            val details = withContext(Dispatchers.IO) { storiesSource.fetchStoryInsights(storyId) }
            _storyViewers.value = details.map { d ->
                StoryViewerItemUi(
                    userId = d.userId,
                    username = d.username,
                    avatarUrl = d.avatarPath?.takeUnless { Mut2StartupCache.isGooglePhoto(it) }?.let { MediaUrls.publicUrl(it, "avatars") },
                    liked = d.liked,
                    replyText = d.replyText,
                )
            }
            _storyViewersLoading.value = false
        }
    }

    private val _activeComments = MutableStateFlow<List<CommentUiModel>>(emptyList())
    val activeComments: StateFlow<List<CommentUiModel>> = _activeComments.asStateFlow()

    private val _commentsLoading = MutableStateFlow(false)
    val commentsLoading: StateFlow<Boolean> = _commentsLoading.asStateFlow()

    init {
        val cached = storiesSource.getCachedStories()
        if (cached.isNotEmpty()) {
            applyStoriesState(cached, emptyMap())
        }
        refreshStories()

        // Subscribe to Supabase Realtime changes via :core-network
        viewModelScope.launch {
            runCatching {
                storiesSource.realtimePostsFlow().collect {
                    _feedRefreshEvents.tryEmit(Unit)
                }
            }
        }
        viewModelScope.launch {
            runCatching {
                storiesSource.realtimeStoriesFlow().collect {
                    refreshStories()
                }
            }
        }
    }

    private fun applyStoriesState(
        allRows: List<ActiveStoryDto>,
        profiles: Map<String, com.mut2.core.network.StoryProfileDto>,
    ) {
        val currentUid = storiesSource.currentUserId()
        val selfId = currentUid ?: "self_story"
        val byUser = allRows.groupBy { it.userId }

        val selfSlides = byUser[currentUid].orEmpty().mapNotNull { dto ->
            val url = MediaUrls.publicUrl(dto.mediaUrl, "stories") ?: dto.mediaUrl.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            StorySlideUi(
                id = dto.id,
                mediaUrl = url,
                isVideo = url.endsWith(".mp4", ignoreCase = true),
                ageLabel = formatShortAge(dto.createdAt),
            )
        }

        val groups = ArrayList<StoryAuthorGroupUi>()
        if (selfSlides.isNotEmpty()) {
            groups.add(
                StoryAuthorGroupUi(
                    userId = selfId,
                    username = "Your story",
                    avatarUrl = Mut2StartupCache.getCachedAvatarUrl(context),
                    isSelf = true,
                    slides = selfSlides,
                )
            )
        }

        val trayItems = ArrayList<Mut2StoryUi>()
        trayItems.add(Mut2StoryUi(id = selfId, username = "Your story"))

        for ((uid, userRows) in byUser) {
            if (uid == currentUid) continue
            val prof = profiles[uid]
            val name = prof?.username?.takeIf { it.isNotBlank() } ?: "user"
            val av = prof?.avatarPath?.takeUnless { Mut2StartupCache.isGooglePhoto(it) }?.let { MediaUrls.publicUrl(it, "avatars") }
            val slides = userRows.mapNotNull { dto ->
                val url = MediaUrls.publicUrl(dto.mediaUrl, "stories") ?: return@mapNotNull null
                StorySlideUi(
                    id = dto.id,
                    mediaUrl = url,
                    isVideo = url.endsWith(".mp4", ignoreCase = true),
                    ageLabel = formatShortAge(dto.createdAt),
                )
            }
            if (slides.isNotEmpty()) {
                trayItems.add(Mut2StoryUi(id = uid, username = name))
                groups.add(
                    StoryAuthorGroupUi(
                        userId = uid,
                        username = name,
                        avatarUrl = av,
                        isSelf = false,
                        slides = slides,
                    )
                )
            }
        }

        _stories.value = trayItems
        _storyGroups.value = groups
    }

    fun refreshStories() {
        viewModelScope.launch {
            val currentUid = storiesSource.currentUserId()
            if (_stories.value.isEmpty()) {
                _stories.value = listOf(Mut2StoryUi(id = currentUid ?: "self_story", username = "Your story"))
            }
            try {
                val rows = withContext(Dispatchers.IO) { storiesSource.activeStories() }
                val profs = withContext(Dispatchers.IO) { storiesSource.profilesByIds(rows.map { it.userId }) }
                applyStoriesState(rows, profs)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun publishStory(
        media: PickedStoryMedia,
        @Suppress("UNUSED_PARAMETER") overlayText: String,
        onDone: () -> Unit,
    ) {
        if (_storyPublishing.value) return
        viewModelScope.launch {
            _storyPublishing.value = true
            try {
                val stamp = System.currentTimeMillis()
                val ext = if (media.isVideo) "mp4" else "jpg"
                val cacheDir = File(context.cacheDir, "stories_cache").apply { mkdirs() }
                val bytes = withContext(Dispatchers.IO) {
                    if (media.isVideo) {
                        context.contentResolver.openInputStream(media.uri)?.use { it.readBytes() } ?: error("Cannot read video")
                    } else {
                        encodeStoryJpeg(media.uri)
                    }
                }
                val localFile = File(cacheDir, "story_$stamp.$ext").apply { writeBytes(bytes) }

                val selfId = storiesSource.currentUserId() ?: "self_story"
                val optimisticSlide = StorySlideUi(
                    id = "local_$stamp",
                    mediaUrl = localFile.absolutePath,
                    isVideo = media.isVideo,
                    ageLabel = "now",
                )
                val existingSelf = _storyGroups.value.firstOrNull { it.isSelf }
                val updatedSelf = if (existingSelf != null) {
                    existingSelf.copy(slides = existingSelf.slides + optimisticSlide)
                } else {
                    StoryAuthorGroupUi(
                        userId = selfId,
                        username = "Your story",
                        avatarUrl = Mut2StartupCache.getCachedAvatarUrl(context),
                        isSelf = true,
                        slides = listOf(optimisticSlide),
                    )
                }
                _storyGroups.value = listOf(updatedSelf) + _storyGroups.value.filterNot { it.isSelf }

                withContext(Dispatchers.IO) {
                    storiesSource.publishStory(bytes = bytes, isVideo = media.isVideo)
                }
                refreshStories()
                _storyPublishing.value = false
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _storyPublishing.value = false
                onDone()
            }
        }
    }

    private fun encodeStoryJpeg(uri: Uri): ByteArray {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight, 1)
        var sample = 1
        while (maxDim / (sample * 2) >= 1080) sample *= 2
        val bmp = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Cannot decode story image")
        return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 86, it) }.toByteArray()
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
                        dto.toCommentUiModel(parentAuthorName = dto.parentCommentId?.let { authorsByCommentId[it] })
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
        postId: String, text: String, justNowLabel: String,
        gifUrl: String? = null, parentCommentId: String? = null, replyToUsername: String? = null,
        selfUsername: String = "", selfAvatarUrl: String? = null,
    ) {
        val clean = text.trim()
        if (clean.isEmpty() && gifUrl.isNullOrBlank()) return
        val displayUser = selfUsername.ifBlank { "you" }
        val optimistic = CommentUiModel(
            id = "local_${System.nanoTime()}", username = displayUser, avatarColor = Color(0xFF8B7CFF),
            avatarUrl = selfAvatarUrl, text = clean, gifUrl = gifUrl,
            parentCommentId = parentCommentId, replyToUsername = replyToUsername, age = justNowLabel, likeCount = 0L,
        )
        _activeComments.value = orderThreadedComments(listOf(optimistic) + _activeComments.value)
        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    commentsSource.postComment(postId = postId, content = clean, mediaUrl = gifUrl, parentCommentId = parentCommentId)
                }
                val updated = _activeComments.value.map {
                    if (it.id == optimistic.id) saved.toCommentUiModel(displayUser, selfAvatarUrl, replyToUsername) else it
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
            try { interactions.setLiked(postId, liked) } catch (e: CancellationException) { throw e } catch (_: Exception) {}
        }
    }
}

private fun formatShortAge(iso: String): String = try {
    val mins = ((System.currentTimeMillis() - OffsetDateTime.parse(iso).toInstant().toEpochMilli()) / 60_000L).coerceAtLeast(0L)
    when {
        mins < 1L -> "now"
        mins < 60L -> "${mins}m"
        else -> "${mins / 60L}h"
    }
} catch (_: Exception) { "now" }

private fun orderThreadedComments(all: List<CommentUiModel>): List<CommentUiModel> {
    val topLevel = all.filter { it.parentCommentId == null }
    val repliesByParent = all.filter { it.parentCommentId != null }.groupBy { it.parentCommentId }
    val result = ArrayList<CommentUiModel>(all.size)
    val placed = HashSet<String>(all.size)
    for (parent in topLevel) {
        if (placed.add(parent.id)) result.add(parent)
        for (child in repliesByParent[parent.id].orEmpty().asReversed()) {
            if (placed.add(child.id)) result.add(child)
        }
    }
    for (item in all) if (placed.add(item.id)) result.add(item)
    return result
}

private fun CommentDto.toCommentUiModel(
    fallbackUsername: String = "user", fallbackAvatarUrl: String? = null, parentAuthorName: String? = null,
): CommentUiModel {
    val name = author?.username?.takeIf { it.isNotBlank() } ?: fallbackUsername
    val cleanAuthorPath = author?.avatarPath?.takeUnless { Mut2StartupCache.isGooglePhoto(it) }
    val resolvedAvatar = MediaUrls.publicUrl(cleanAuthorPath, "avatars") ?: fallbackAvatarUrl
    val resolvedGif = mediaUrl?.takeIf { it.isNotBlank() }?.let { raw ->
        if (raw.startsWith("http://") || raw.startsWith("https://")) raw else MediaUrls.publicUrl(raw, "posts")
    }
    return CommentUiModel(
        id = id, username = name, avatarColor = colorFor(userId), avatarUrl = resolvedAvatar,
        text = content, gifUrl = resolvedGif, parentCommentId = parentCommentId,
        replyToUsername = parentAuthorName, age = formatShortAge(createdAt), likeCount = (likesCount ?: 0).toLong(),
    )
}

private fun PostEntity.toFeedPostUiModel(): FeedPostUiModel = FeedPostUiModel(
    id = id, authorId = authorId, username = username, avatarColor = colorFor(authorId),
    avatarUrl = avatarPath?.takeUnless { Mut2StartupCache.isGooglePhoto(it) }?.let { MediaUrls.publicUrl(it, "avatars") },
    mediaUrl = MediaUrls.publicUrl(mediaPath, "posts"),
    audioLabel = audioLabel, caption = caption,
    ageMinutes = ((System.currentTimeMillis() - createdAtMillis) / 60_000L).coerceAtLeast(0L),
    likeCount = likeCount.toLong(), commentCount = commentCount.toLong(), shareCount = shareCount.toLong(),
    isLiked = likedByMe, isBookmarked = bookmarkedByMe, isPortrait = isPortrait, isVideo = isVideo,
    mediaStart = colorFor(id), mediaEnd = colorFor(id.reversed()),
)

private fun colorFor(seed: String): Color = Color(0xFF000000.toInt() or (seed.hashCode() and 0x00FFFFFF))
