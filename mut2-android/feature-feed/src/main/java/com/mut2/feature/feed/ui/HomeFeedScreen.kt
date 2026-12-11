package com.mut2.feature.feed.ui

import androidx.compose.foundation.layout.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.network.FollowGraphSnapshot
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.components.Mut2StoriesTray
import com.mut2.core.ui.components.Mut2TopBar
import com.mut2.core.ui.model.Mut2StoryUi
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.feature.feed.R
import com.mut2.feature.feed.model.CommentUiModel
import com.mut2.feature.feed.model.FeedPostUiModel
import com.mut2.feature.feed.ui.components.*
import java.io.File

@Composable
fun HomeFeedScreen(
    stories: List<Mut2StoryUi>,
    followGraph: FollowGraphSnapshot = FollowGraphSnapshot("", emptySet(), emptySet()),
    onToggleFollow: (String, Boolean) -> Unit = { _, _ -> },
    onOpenUserProfile: (String) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    storyGroups: List<StoryAuthorGroupUi>,
    storyPublishing: Boolean,
    likedStoryIds: Set<String> = emptySet(),
    storyViewers: List<StoryViewerItemUi> = emptyList(),
    storyViewersLoading: Boolean = false,
    onStoryViewed: (String, Boolean) -> Unit = { _, _ -> },
    onToggleStoryLike: (String, Boolean) -> Unit = { _, _ -> },
    onSendStoryReply: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenStoryViewers: (String) -> Unit = {},
    posts: LazyPagingItems<FeedPostUiModel>,
    activeComments: List<CommentUiModel>,
    commentsLoading: Boolean,
    hasNotifications: Boolean,
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onLikeToggle: (String, Boolean) -> Unit,
    onOpenComments: (String) -> Unit,
    onPublishStory: (PickedStoryMedia, String, () -> Unit) -> Unit,
    onSubmitComment: (String, String, String, String?, String?, String?) -> Unit,
    selfUsername: String = "",
    selfAvatarUrl: String? = null,
    modifier: Modifier = Modifier,
) {
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var feedVideosMuted by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isAppForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                isAppForeground = false
            } else if (event == Lifecycle.Event.ON_RESUME) {
                isAppForeground = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Track single centered visible video post so at most 1 video plays at any moment
    val activeVideoPostId by remember(listState, posts.itemCount) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf null
            val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            var bestId: String? = null
            var bestDistance = Int.MAX_VALUE
            for (itemInfo in visible) {
                // LazyColumn item 0 is "stories", posts start at index 1
                val postIndex = itemInfo.index - 1
                if (postIndex in 0 until posts.itemCount) {
                    val candidate = posts.peek(postIndex)
                    if (candidate != null && candidate.isVideo) {
                        val itemCenter = itemInfo.offset + (itemInfo.size / 2)
                        val dist = kotlin.math.abs(itemCenter - viewportCenter)
                        if (dist < bestDistance) {
                            bestDistance = dist
                            bestId = candidate.id
                        }
                    }
                }
            }
            bestId
        }
    }
    var storyPickerOpen by remember { mutableStateOf(false) }
    var editingStoryMedia by remember { mutableStateOf<PickedStoryMedia?>(null) }
    var viewingStoryGroupIdx by remember { mutableStateOf<Int?>(null) }

    val justNowLabel = stringResource(R.string.time_just_now)
    val showEmpty = posts.itemCount == 0 && posts.loadState.refresh is LoadState.NotLoading
    val selfHasStory = storyGroups.any { it.isSelf && it.slides.isNotEmpty() }

    editingStoryMedia?.let { media ->
        StoryEditorScreen(
            media = media,
            publishing = storyPublishing,
            selfUsername = selfUsername,
            selfAvatarUrl = selfAvatarUrl,
            onClose = { editingStoryMedia = null },
            onPublishStory = { picked, text ->
                onPublishStory(picked, text) { editingStoryMedia = null }
            },
        )
        return
    }

    viewingStoryGroupIdx?.let { startIdx ->
        val resolvedGroups = remember(storyGroups, selfUsername, selfAvatarUrl) {
            storyGroups.map { g ->
                if (g.isSelf) {
                    g.copy(
                        username = selfUsername.ifBlank { g.username },
                        avatarUrl = selfAvatarUrl?.takeIf { it.isNotBlank() } ?: g.avatarUrl,
                    )
                } else g
            }
        }
        InstagramStoryViewerScreen(
            groups = resolvedGroups,
            initialAuthorIndex = startIdx,
            likedStoryIds = likedStoryIds,
            viewersList = storyViewers,
            viewersLoading = storyViewersLoading,
            onStoryViewed = onStoryViewed,
            onToggleStoryLike = onToggleStoryLike,
            onSendStoryReply = onSendStoryReply,
            onOpenViewers = onOpenStoryViewers,
            onAddMoreStory = {
                viewingStoryGroupIdx = null
                storyPickerOpen = true
            },
            onClose = { viewingStoryGroupIdx = null },
        )
        return
    }

    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = false,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Mut2TopBar(
                hasNotifications = hasNotifications,
                onCreateClick = onCreateClick,
                onNotificationsClick = onNotificationsClick,
            )
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
                item(key = "stories", contentType = "stories") {
                    val context = LocalContext.current
                    val avatarModel: Any? = selfAvatarUrl?.takeIf { it.isNotBlank() }?.let { path ->
                        if (path.startsWith("/")) File(path) else path
                    }
                    val avatarReq = remember(avatarModel) {
                        avatarModel?.let { src ->
                            ImageRequest.Builder(context)
                                .data(src)
                                .size(180, 180)
                                .allowHardware(true)
                                .crossfade(false)
                                .build()
                        }
                    }
                    Mut2StoriesTray(
                        stories = stories,
                        selfHasStory = selfHasStory,
                        selfAvatar = {
                            if (avatarReq != null) {
                                AsyncImage(
                                    model = avatarReq,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        },
                        otherAvatar = { item ->
                            val group = storyGroups.firstOrNull { it.userId == item.id }
                            val url = group?.avatarUrl
                            if (!url.isNullOrBlank()) {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        },
                        onStoryClick = { _, story ->
                            val idx = storyGroups.indexOfFirst { it.userId == story.id }
                            if (idx >= 0) viewingStoryGroupIdx = idx
                            else storyPickerOpen = true
                        },
                        onAddStoryClick = { storyPickerOpen = true },
                    )
                }
                if (showEmpty) {
                    item(key = "empty", contentType = "empty") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(CoreR.string.feed_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(
                        count = posts.itemCount,
                        key = posts.itemKey { it.id },
                        contentType = posts.itemContentType { "post" },
                    ) { index ->
                        posts[index]?.let { rawPost ->
                            val post = if (selfUsername.isNotBlank() && rawPost.username.equals(selfUsername, ignoreCase = true) && !selfAvatarUrl.isNullOrBlank()) {
                                rawPost.copy(avatarUrl = selfAvatarUrl)
                            } else {
                                rawPost
                            }
                            val relation = when {
                                post.authorId.isBlank() || post.authorId == followGraph.currentUserId -> FollowRelation.Self
                                post.authorId in followGraph.followingIds -> FollowRelation.Following
                                post.authorId in followGraph.followerIds -> FollowRelation.FollowBack
                                else -> FollowRelation.NotFollowing
                            }
                            Mut2PostCard(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ),
                                post = post,
                                followRelation = relation,
                                onFollowToggle = { shouldFollow -> onToggleFollow(post.authorId, shouldFollow) },
                                onAuthorClick = {
                                    if (post.authorId.isNotBlank()) onOpenUserProfile(post.authorId)
                                },
                                isPlaying = isAppForeground && post.isVideo && (post.id == activeVideoPostId) && viewingStoryGroupIdx == null && editingStoryMedia == null,
                                globalMuted = feedVideosMuted,
                                onGlobalMuteChange = { feedVideosMuted = it },
                                onCommentClick = {
                                    activeCommentPostId = post.id
                                    onOpenComments(post.id)
                                },
                                onLikeToggle = { liked -> onLikeToggle(post.id, liked) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (storyPickerOpen) {
        StoryCustomMediaPickerSheet(
            onDismiss = { storyPickerOpen = false },
            onMediaSelected = { picked ->
                storyPickerOpen = false
                editingStoryMedia = picked
            },
        )
    }

    activeCommentPostId?.let { postId ->
        Mut2CommentsBottomSheet(
            comments = activeComments,
            loading = commentsLoading,
            selfUsername = selfUsername,
            selfAvatarUrl = selfAvatarUrl,
            onSendComment = { text, parentId, replyTo -> onSubmitComment(postId, text, justNowLabel, null, parentId, replyTo) },
            onSendGif = { gifUrl, parentId, replyTo -> onSubmitComment(postId, "", justNowLabel, gifUrl, parentId, replyTo) },
            onDismiss = { activeCommentPostId = null },
        )
    }
}
