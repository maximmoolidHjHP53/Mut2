package com.mut2.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mut2.core.ui.R
import com.mut2.core.ui.model.Mut2PostUi
import com.mut2.core.ui.theme.Mut2Dimens
import com.mut2.core.ui.theme.Mut2Like
import com.mut2.core.ui.theme.Mut2Scrim
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.core.ui.theme.Mut2TextStyles
import java.text.NumberFormat

@Composable
fun Mut2PostCard(
    post: Mut2PostUi,
    modifier: Modifier = Modifier,
    media: @Composable () -> Unit = {},
    onMoreClick: () -> Unit = {},
    onMuteClick: () -> Unit = {},
    onLikeClick: () -> Unit = {},
    onCommentClick: () -> Unit = {},
    onRepostClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onBookmarkClick: () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Mut2PostHeader(
            username = post.username,
            audioTrack = post.audioTrack,
            onMoreClick = onMoreClick,
        )
        Mut2PostMedia(
            isPortrait = post.isPortrait,
            onMuteClick = onMuteClick,
            content = media,
        )
        Mut2ActionBar(
            post = post,
            onLikeClick = onLikeClick,
            onCommentClick = onCommentClick,
            onRepostClick = onRepostClick,
            onShareClick = onShareClick,
            onBookmarkClick = onBookmarkClick,
        )
        if (post.timestamp.isNotBlank()) {
            Text(
                text = post.timestamp,
                style = Mut2TextStyles.Timestamp,
                modifier = Modifier.padding(horizontal = Mut2Dimens.ActionBarHorizontalPadding),
            )
        }
    }
}

@Composable
private fun Mut2PostHeader(
    username: String,
    audioTrack: String?,
    onMoreClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(Mut2Dimens.PostHeaderHeight)
            .padding(horizontal = Mut2Dimens.PostHeaderHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Mut2Avatar(size = Mut2Dimens.PostAvatarSize)
        Spacer(modifier = Modifier.width(Mut2Dimens.PostHeaderGap))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = username,
                style = Mut2TextStyles.PostUsername,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!audioTrack.isNullOrBlank()) {
                Text(
                    text = audioTrack,
                    style = Mut2TextStyles.AudioTrack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_mut2_more),
            contentDescription = stringResource(R.string.cd_more),
            tint = Mut2TextPrimary,
            modifier = Modifier
                .size(Mut2Dimens.PostMenuIconSize)
                .clickable(onClick = onMoreClick),
        )
    }
}

@Composable
private fun Mut2PostMedia(
    isPortrait: Boolean,
    onMuteClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (isPortrait) 4f / 5f else 16f / 9f)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        content()

        Mut2Avatar(
            size = Mut2Dimens.PostOverlayAvatarSize,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Mut2Dimens.PostOverlayInset),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Mut2Dimens.PostOverlayInset)
                .size(Mut2Dimens.PostMuteSize)
                .clip(CircleShape)
                .background(Mut2Scrim)
                .clickable(onClick = onMuteClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mut2_mute),
                contentDescription = stringResource(R.string.cd_mute),
                tint = Mut2TextPrimary,
                modifier = Modifier.size(Mut2Dimens.PostMuteIconSize),
            )
        }
    }
}

@Composable
private fun Mut2ActionBar(
    post: Mut2PostUi,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onRepostClick: () -> Unit,
    onShareClick: () -> Unit,
    onBookmarkClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(Mut2Dimens.ActionBarHeight)
            .padding(horizontal = Mut2Dimens.ActionBarHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Mut2Dimens.ActionGroupSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Mut2ActionItem(
                iconRes = if (post.isLiked) R.drawable.ic_mut2_heart_filled else R.drawable.ic_mut2_heart_outline,
                contentDescription = stringResource(R.string.action_like),
                tint = if (post.isLiked) Mut2Like else Mut2TextPrimary,
                count = post.likeCount,
                onClick = onLikeClick,
            )
            Mut2ActionItem(
                iconRes = R.drawable.ic_mut2_comment,
                contentDescription = stringResource(R.string.action_comment),
                tint = Mut2TextPrimary,
                count = post.commentCount,
                onClick = onCommentClick,
            )
            Mut2ActionItem(
                iconRes = R.drawable.ic_mut2_repost,
                contentDescription = stringResource(R.string.cd_repost),
                tint = Mut2TextPrimary,
                count = post.repostCount,
                onClick = onRepostClick,
            )
            Mut2ActionItem(
                iconRes = R.drawable.ic_mut2_share,
                contentDescription = stringResource(R.string.action_share),
                tint = Mut2TextPrimary,
                count = post.shareCount,
                onClick = onShareClick,
            )
        }

        Icon(
            painter = painterResource(
                if (post.isBookmarked) R.drawable.ic_mut2_bookmark_filled else R.drawable.ic_mut2_bookmark,
            ),
            contentDescription = stringResource(R.string.cd_bookmark),
            tint = Mut2TextPrimary,
            modifier = Modifier
                .size(Mut2Dimens.ActionIconSize)
                .clickable(onClick = onBookmarkClick),
        )
    }
}

@Composable
private fun Mut2ActionItem(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    count: Long,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Mut2Dimens.ActionItemSpacing),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(Mut2Dimens.ActionIconSize)
                .clickable(onClick = onClick),
        )
        if (count > 0L) {
            Text(
                text = NumberFormat.getIntegerInstance().format(count),
                style = Mut2TextStyles.ActionCounter,
            )
        }
    }
}
