package com.mut2.feature.feed.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.components.Mut2StoriesTray
import com.mut2.core.ui.components.Mut2TopBar
import com.mut2.core.ui.model.Mut2StoryUi
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.feature.feed.R
import com.mut2.feature.feed.model.CommentUiModel
import com.mut2.feature.feed.model.FeedPostUiModel
import com.mut2.feature.feed.ui.components.Mut2CommentsBottomSheet
import com.mut2.feature.feed.ui.components.Mut2PostCard

@Composable
fun HomeFeedScreen(
    stories: List<Mut2StoryUi>,
    posts: LazyPagingItems<FeedPostUiModel>,
    activeComments: List<CommentUiModel>,
    commentsLoading: Boolean,
    hasNotifications: Boolean,
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onLikeToggle: (String, Boolean) -> Unit,
    onOpenComments: (String) -> Unit,
    onSubmitComment: (String, String, String, String?, String?, String?) -> Unit,
    selfUsername: String = "",
    selfAvatarUrl: String? = null,
    modifier: Modifier = Modifier,
) {
    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    val justNowLabel = stringResource(R.string.time_just_now)
    val showEmpty = posts.itemCount == 0 && posts.loadState.refresh is LoadState.NotLoading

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
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                item(key = "stories", contentType = "stories") {
                    val context = LocalContext.current
                    val avatarReq = remember(selfAvatarUrl) {
                        selfAvatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(180, 180)
                                .allowHardware(true)
                                .crossfade(false)
                                .build()
                        }
                    }
                    Mut2StoriesTray(
                        stories = stories,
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
                        onAddStoryClick = onCreateClick,
                    )
                }
                if (showEmpty) {
                    item(key = "empty", contentType = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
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
                            Mut2PostCard(
                                post = post,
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
