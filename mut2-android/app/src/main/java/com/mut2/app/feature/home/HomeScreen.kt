package com.mut2.app.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mut2.feature.feed.model.FakeFeedData
import com.mut2.feature.feed.ui.HomeFeedRoute

/**
 * Home tab entry point. Posts come from the live feed. Stories are still mock data
 * until the stories backend is built.
 */
@Composable
fun HomeScreen(
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HomeFeedRoute(
        stories = FakeFeedData.stories,
        hasNotifications = true,
        onCreateClick = onCreateClick,
        onNotificationsClick = onNotificationsClick,
        modifier = modifier,
    )
}
