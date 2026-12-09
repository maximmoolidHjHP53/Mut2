package com.mut2.app.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mut2.core.ui.R
import com.mut2.core.ui.components.Mut2PostCard
import com.mut2.core.ui.components.Mut2StoriesTray
import com.mut2.core.ui.components.Mut2TopBar
import com.mut2.core.ui.model.Mut2PostUi
import com.mut2.core.ui.model.Mut2StoryUi

@Composable
fun HomeScreen(
    stories: List<Mut2StoryUi>,
    posts: List<Mut2PostUi>,
    hasNotifications: Boolean,
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Mut2TopBar(
            hasNotifications = hasNotifications,
            onCreateClick = onCreateClick,
            onNotificationsClick = onNotificationsClick,
        )
        Mut2StoriesTray(stories = stories)

        if (posts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.feed_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(items = posts, key = { it.id }) { post ->
                    Mut2PostCard(post = post)
                }
            }
        }
    }
}
