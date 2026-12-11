package com.mut2.feature.feed.ui

import androidx.compose.runtime.Composable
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
    selfUsername: String = "",
    selfAvatarUrl: String? = null,
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val posts = viewModel.posts.collectAsLazyPagingItems()
    val stories by viewModel.stories.collectAsState()
    val activeComments by viewModel.activeComments.collectAsState()
    val commentsLoading by viewModel.commentsLoading.collectAsState()

    HomeFeedScreen(
        stories = stories,
        posts = posts,
        activeComments = activeComments,
        commentsLoading = commentsLoading,
        hasNotifications = hasNotifications,
        onCreateClick = onCreateClick,
        onNotificationsClick = onNotificationsClick,
        onLikeToggle = viewModel::onLikeToggle,
        onOpenComments = viewModel::loadCommentsForPost,
        onSubmitComment = { postId, text, justNow, gifUrl, parentId, replyTo ->
            viewModel.submitComment(postId, text, justNow, gifUrl, parentId, replyTo, selfUsername, selfAvatarUrl)
        },
        selfUsername = selfUsername,
        selfAvatarUrl = selfAvatarUrl,
        modifier = modifier,
    )
}
