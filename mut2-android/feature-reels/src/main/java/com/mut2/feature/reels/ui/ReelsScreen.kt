package com.mut2.feature.reels.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.core.ui.theme.Mut2TextStyles
import com.mut2.feature.feed.ui.components.Mut2CommentsBottomSheet
import com.mut2.feature.reels.R
import com.mut2.feature.reels.model.FakeReelsData
import com.mut2.feature.reels.model.ReelUiModel
import java.text.NumberFormat

private val SecondaryText = Color(0xFFA8A8A8)
private val LikedColor = Color(0xFFFF3040)
private val AvatarBorder = Color(0xFF262626)

/**
 * Full-screen vertical reels. Phase 1 uses mock data; media is a gradient stand-in.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReelsScreen(
    modifier: Modifier = Modifier,
    reels: List<ReelUiModel> = FakeReelsData.reels,
) {
    val pagerState = rememberPagerState(pageCount = { reels.size })
    var commentsOpen by remember { mutableStateOf(false) }

    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = false,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { reels[it].id },
            ) { page ->
                ReelPage(
                    reel = reels[page],
                    onCommentClick = { commentsOpen = true },
                )
            }
            ReelsTopBar(modifier = Modifier.align(Alignment.TopCenter))
        }
    }

    if (commentsOpen) {
        Mut2CommentsBottomSheet(onDismiss = { commentsOpen = false })
    }
}

@Composable
private fun ReelsTopBar(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(CoreR.drawable.ic_mut2_plus),
            contentDescription = stringResource(CoreR.string.tab_create),
            tint = Mut2TextPrimary,
            modifier = Modifier.size(26.dp),
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.reels_title),
                color = Mut2TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(18.dp))
            AvatarCircle(
                username = FakeReelsData.reels.first().username,
                color = FakeReelsData.reels.first().avatarColor,
                size = 20.dp,
                fontSize = 9.sp,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.reels_friends),
                color = SecondaryText,
                fontSize = 18.sp,
            )
        }
        // Balances the plus icon so the centered labels stay centered.
        Spacer(modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun ReelPage(
    reel: ReelUiModel,
    onCommentClick: () -> Unit,
) {
    var liked by remember(reel.id) { mutableStateOf(reel.isLiked) }
    var likes by remember(reel.id) { mutableLongStateOf(reel.likeCount) }
    var bookmarked by remember(reel.id) { mutableStateOf(reel.isBookmarked) }
    var bookmarks by remember(reel.id) { mutableLongStateOf(reel.bookmarkCount) }
    var following by remember(reel.id) { mutableStateOf(reel.isFollowing) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(reel.mediaStart, reel.mediaEnd))),
    ) {
        // Bottom-start: creator, follow toggle and caption.
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 80.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarCircle(
                    username = reel.username,
                    color = reel.avatarColor,
                    size = 32.dp,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = reel.username,
                    color = Mut2TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(8.dp))
                FollowPill(
                    following = following,
                    onClick = { following = !following },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = reel.caption,
                color = Mut2TextPrimary,
                fontSize = 13.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Right rail: vertically stacked actions with counts underneath.
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            RailItem(
                iconRes = if (liked) CoreR.drawable.ic_mut2_heart_filled else CoreR.drawable.ic_mut2_heart_outline,
                contentDescription = stringResource(CoreR.string.action_like),
                tint = if (liked) LikedColor else Mut2TextPrimary,
                count = formatCount(likes),
                onClick = {
                    liked = !liked
                    likes += if (liked) 1L else -1L
                },
            )
            RailItem(
                iconRes = CoreR.drawable.ic_mut2_comment,
                contentDescription = stringResource(CoreR.string.action_comment),
                tint = Mut2TextPrimary,
                count = formatCount(reel.commentCount),
                onClick = onCommentClick,
            )
            RailItem(
                iconRes = CoreR.drawable.ic_mut2_share,
                contentDescription = stringResource(CoreR.string.action_share),
                tint = Mut2TextPrimary,
                count = formatCount(reel.shareCount),
                onClick = {},
            )
            RailItem(
                iconRes = if (bookmarked) CoreR.drawable.ic_mut2_bookmark_filled else CoreR.drawable.ic_mut2_bookmark,
                contentDescription = stringResource(CoreR.string.cd_bookmark),
                tint = Mut2TextPrimary,
                count = formatCount(bookmarks),
                onClick = {
                    bookmarked = !bookmarked
                    bookmarks += if (bookmarked) 1L else -1L
                },
            )
            RailItem(
                iconRes = CoreR.drawable.ic_mut2_more,
                contentDescription = stringResource(CoreR.string.cd_more),
                tint = Mut2TextPrimary,
                count = null,
                iconSize = 24.dp,
                onClick = {},
            )
            // Audio thumbnail (rounded square).
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Brush.linearGradient(listOf(reel.mediaEnd, reel.mediaStart))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_mut2_music_note),
                    contentDescription = stringResource(R.string.reels_cd_audio),
                    tint = Mut2TextPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun RailItem(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    count: String?,
    onClick: () -> Unit,
    iconSize: Dp = 28.dp,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .clickable(onClick = onClick),
        )
        if (count != null) {
            Text(
                text = count,
                color = Mut2TextPrimary,
                style = Mut2TextStyles.ActionCounter,
            )
        }
    }
}

@Composable
private fun FollowPill(
    following: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .border(1.dp, Mut2TextPrimary, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = stringResource(if (following) R.string.reels_following else R.string.reels_follow),
            color = Mut2TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AvatarCircle(
    username: String,
    color: Color,
    size: Dp,
    fontSize: TextUnit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, AvatarBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "",
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun formatCount(value: Long): String = NumberFormat.getIntegerInstance().format(value)
