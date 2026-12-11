package com.mut2.app.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mut2.feature.feed.ui.HomeFeedRoute

/**
 * Home tab entry point. Posts and stories both come from Supabase.
 */
@Composable
fun HomeScreen(
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOpenUserProfile: (String) -> Unit = {},
    onFollowChanged: () -> Unit = {},
    selfUsername: String = "",
    selfAvatarUrl: String? = null,
    modifier: Modifier = Modifier,
) {
    HomeFeedRoute(
        hasNotifications = true,
        onCreateClick = onCreateClick,
        onNotificationsClick = onNotificationsClick,
        onOpenUserProfile = onOpenUserProfile,
        onFollowChanged = onFollowChanged,
        selfUsername = selfUsername,
        selfAvatarUrl = selfAvatarUrl,
        modifier = modifier,
    )
}
