package com.mut2.feature.feed.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.mut2.core.ui.model.Mut2StoryUi
import com.mut2.feature.feed.viewmodel.FeedViewModel

/**
 * Connects the feed screen to live data. The screen itself is unchanged apart from
 * taking paged items instead of a fixed list.
 */
@Composable
fun HomeFeedRoute(
    stories: List<Mut2StoryUi>,
    hasNotifications: Boolean,
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val posts = viewModel.posts.collectAsLazyPagingItems()
    HomeFeedScreen(
        stories = stories,
        posts = posts,
        hasNotifications = hasNotifications,
        onCreateClick = onCreateClick,
        onNotificationsClick = onNotificationsClick,
        modifier = modifier,
    )
}
