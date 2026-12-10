package com.mut2.feature.feed.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.mut2.feature.feed.viewmodel.FeedViewModel

/**
 * Connects the home screen to live posts and live stories.
 */
@Composable
fun HomeFeedRoute(
    hasNotifications: Boolean,
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val posts = viewModel.posts.collectAsLazyPagingItems()
    val stories by viewModel.stories.collectAsState()
    HomeFeedScreen(
        stories = stories,
        posts = posts,
        hasNotifications = hasNotifications,
        onCreateClick = onCreateClick,
        onNotificationsClick = onNotificationsClick,
        onLikeToggle = viewModel::onLikeToggle,
        modifier = modifier,
    )
}
