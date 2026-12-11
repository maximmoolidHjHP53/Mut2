package com.mut2.feature.feed.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.mut2.feature.feed.viewmodel.FeedViewModel

@Composable
fun HomeFeedRoute(
    hasNotifications: Boolean,
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOpenUserProfile: (String) -> Unit = {},
    onFollowChanged: () -> Unit = {},
    selfUsername: String = "",
    selfAvatarUrl: String? = null,
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val posts = viewModel.posts.collectAsLazyPagingItems()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.feedRefreshEvents.collect {
            posts.refresh()
            runCatching { listState.animateScrollToItem(0) }
        }
    }
    val followGraph by viewModel.followGraph.collectAsState()
    val stories by viewModel.stories.collectAsState()
    val storyGroups by viewModel.storyGroups.collectAsState()
    val storyPublishing by viewModel.storyPublishing.collectAsState()
    val likedStoryIds by viewModel.likedStoryIds.collectAsState()
    val storyViewers by viewModel.storyViewers.collectAsState()
    val storyViewersLoading by viewModel.storyViewersLoading.collectAsState()
    val activeComments by viewModel.activeComments.collectAsState()
    val commentsLoading by viewModel.commentsLoading.collectAsState()

    HomeFeedScreen(
        listState = listState,
        followGraph = followGraph,
        onToggleFollow = { uid, follow -> viewModel.toggleFollowUser(uid, follow, onFollowChanged) },
        onOpenUserProfile = onOpenUserProfile,
        stories = stories,
        storyGroups = storyGroups,
        storyPublishing = storyPublishing,
        likedStoryIds = likedStoryIds,
        storyViewers = storyViewers,
        storyViewersLoading = storyViewersLoading,
        onStoryViewed = viewModel::onStoryViewed,
        onToggleStoryLike = viewModel::toggleStoryLike,
        onSendStoryReply = viewModel::sendStoryReply,
        onOpenStoryViewers = viewModel::loadStoryInsights,
        posts = posts,
        activeComments = activeComments,
        commentsLoading = commentsLoading,
        hasNotifications = hasNotifications,
        onCreateClick = onCreateClick,
        onNotificationsClick = onNotificationsClick,
        onLikeToggle = viewModel::onLikeToggle,
        onOpenComments = viewModel::loadCommentsForPost,
        onPublishStory = { media, text, done -> viewModel.publishStory(media, text, done) },
        onSubmitComment = { postId, text, justNow, gifUrl, parentId, replyTo ->
            viewModel.submitComment(postId, text, justNow, gifUrl, parentId, replyTo, selfUsername, selfAvatarUrl)
        },
        selfUsername = selfUsername,
        selfAvatarUrl = selfAvatarUrl,
        modifier = modifier,
    )
}
