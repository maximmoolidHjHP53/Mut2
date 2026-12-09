package com.mut2.app.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mut2.feature.feed.model.FakeFeedData
import com.mut2.feature.feed.ui.HomeFeedScreen

/**
 * Home tab entry point. Feeds the feature-feed screen with mock data for Phase 1.
 */
@Composable
fun HomeScreen(
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HomeFeedScreen(
        stories = FakeFeedData.stories,
        posts = FakeFeedData.posts,
        hasNotifications = true,
        onCreateClick = onCreateClick,
        onNotificationsClick = onNotificationsClick,
        modifier = modifier,
    )
}
