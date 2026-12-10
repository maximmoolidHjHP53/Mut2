package com.mut2.feature.feed.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.theme.Mut2Scrim
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.core.ui.theme.Mut2TextStyles
import com.mut2.core.ui.theme.Mut2Theme
import com.mut2.feature.feed.R
import com.mut2.feature.feed.model.FeedPostUiModel
import kotlinx.coroutines.launch
import java.text.NumberFormat

private val CardBackground = Color(0xFF000000)
private val AvatarBorder = Color(0xFF262626)
private val TimestampColor = Color(0xFFA8A8A8)
private val LikedColor = Color(0xFFFF3040)
private val CaptionStyle = TextStyle(
    fontSize = 13.5.sp,
    lineHeight = 18.sp,
    color = Mut2TextPrimary,
)

/**
 * One feed post: header, media, action bar, caption and timestamp.
 *
 * Like state is kept here so the heart responds at once. [onLikeToggle] saves the change.
 * When the saved state changes (for example after a rollback), the card resets to it.
 * Bookmark and mute are still local UI state.
 *
 * Performance: gradients, count formatters and the caption annotated string are
 * built once per input and reused across recompositions. The like animation is read
 * inside graphicsLayer, so it redraws without recomposing the card.
 */
@Composable
fun Mut2PostCard(
    post: FeedPostUiModel,
    modifier: Modifier = Modifier,
    onCommentClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onMoreClick: () -> Unit = {},
    onLikeToggle: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val likeScale = remember { Animatable(1f) }

    // Keyed on the saved values, so a rollback or refresh replaces the local state.
    val likedState = remember(post.id, post.isLiked) { mutableStateOf(post.isLiked) }
    val likesState = remember(post.id, post.likeCount) { mutableLongStateOf(post.likeCount) }
    var bookmarked by remember(post.id) { mutableStateOf(post.isBookmarked) }
    var muted by remember(post.id) { mutableStateOf(true) }

    val onLikeClick = remember(post.id, post.isLiked, post.likeCount, onLikeToggle) {
        {
            val nowLiked = !likedState.value
            likedState.value = nowLiked
            likesState.longValue += if (nowLiked) 1L else -1L
            onLikeToggle(nowLiked)
            scope.launch {
                likeScale.animateTo(1.2f, animationSpec = tween(durationMillis = 100))
                likeScale.animateTo(1f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            }
            Unit
        }
    }
    val onMuteToggle = remember(post.id) { { muted = !muted; Unit } }
    val onBookmarkClick = remember(post.id) { { bookmarked = !bookmarked; Unit } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CardBackground),
    ) {
        PostHeader(post = post, onMoreClick = onMoreClick)
        PostMedia(
            post = post,
            muted = muted,
            onMuteToggle = onMuteToggle,
        )
        PostActionBar(
            liked = likedState.value,
            likes = likesState.longValue,
            commentCount = post.commentCount,
            shareCount = post.shareCount,
            bookmarked = bookmarked,
            likeScale = likeScale,
            onLikeClick = onLikeClick,
            onCommentClick = onCommentClick,
            onShareClick = onShareClick,
            onBookmarkClick = onBookmarkClick,
        )
        PostCaption(post = post)
    }
}

@Composable
private fun PostHeader(
    post: FeedPostUiModel,
    onMoreClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarBadge(
            username = post.username,
            color = post.avatarColor,
            imageUrl = post.avatarUrl,
            size = 34.dp,
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = post.username,
                style = Mut2TextStyles.PostUsername,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            post.audioLabel?.let { label ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_mut2_music_note),
                        contentDescription = null,
                        tint = Mut2TextPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = label,
                        style = Mut2TextStyles.AudioTrack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
        Icon(
            painter = painterResource(CoreR.drawable.ic_mut2_more),
            contentDescription = stringResource(CoreR.string.cd_more),
            tint = Mut2TextPrimary,
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onMoreClick),
        )
    }
}

@Composable
private fun PostMedia(
    post: FeedPostUiModel,
    muted: Boolean,
    onMuteToggle: () -> Unit,
) {
    // Built once per post, not on every recomposition.
    val mediaBrush = remember(post.mediaStart, post.mediaEnd) {
        Brush.linearGradient(listOf(post.mediaStart, post.mediaEnd))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(if (post.isPortrait) 4f / 5f else 16f / 9f)
            .background(mediaBrush),
    ) {
        // The gradient stays behind the image as the loading placeholder.
        val context = LocalContext.current
        val mediaRequest = remember(post.mediaUrl, post.isPortrait) {
            post.mediaUrl?.let { url ->
                ImageRequest.Builder(context)
                    .data(url)
                    .size(720, if (post.isPortrait) 900 else 405)
                    .allowHardware(true)
                    .crossfade(false)
                    .build()
            }
        }
        if (mediaRequest != null) {
            AsyncImage(
                model = mediaRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        AvatarBadge(
            username = post.username,
            color = post.avatarColor,
            imageUrl = post.avatarUrl,
            size = 28.dp,
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        )

        if (post.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Mut2Scrim)
                    .clickable(onClick = onMuteToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(
                        if (muted) CoreR.drawable.ic_mut2_mute else CoreR.drawable.ic_mut2_volume,
                    ),
                    contentDescription = stringResource(
                        if (muted) R.string.cd_unmute else CoreR.string.cd_mute,
                    ),
                    tint = Mut2TextPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PostActionBar(
    liked: Boolean,
    likes: Long,
    commentCount: Long,
    shareCount: Long,
    bookmarked: Boolean,
    likeScale: Animatable<Float, AnimationVector1D>,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onBookmarkClick: () -> Unit,
) {
    // The scale is read in the draw phase, so the bounce does not recompose the bar.
    val likeModifier = remember(likeScale) {
        Modifier.graphicsLayer {
            scaleX = likeScale.value
            scaleY = likeScale.value
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionItem(
                iconRes = if (liked) CoreR.drawable.ic_mut2_heart_filled else CoreR.drawable.ic_mut2_heart_outline,
                contentDescription = stringResource(CoreR.string.action_like),
                tint = if (liked) LikedColor else Mut2TextPrimary,
                count = likes,
                onClick = onLikeClick,
                iconModifier = likeModifier,
            )
            ActionItem(
                iconRes = CoreR.drawable.ic_mut2_comment,
                contentDescription = stringResource(CoreR.string.action_comment),
                tint = Mut2TextPrimary,
                count = commentCount,
                onClick = onCommentClick,
            )
            ActionItem(
                iconRes = CoreR.drawable.ic_mut2_share,
                contentDescription = stringResource(CoreR.string.action_share),
                tint = Mut2TextPrimary,
                count = shareCount,
                onClick = onShareClick,
            )
        }

        Icon(
            painter = painterResource(
                if (bookmarked) CoreR.drawable.ic_mut2_bookmark_filled else CoreR.drawable.ic_mut2_bookmark,
            ),
            contentDescription = stringResource(CoreR.string.cd_bookmark),
            tint = Mut2TextPrimary,
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onBookmarkClick),
        )
    }
}

@Composable
private fun ActionItem(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    count: Long,
    onClick: () -> Unit,
    iconModifier: Modifier = Modifier,
) {
    // One formatter per item instance; the formatted text is recomputed only when count changes.
    val formatter = remember { NumberFormat.getIntegerInstance() }
    val countText = remember(count) { formatter.format(count) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = iconModifier
                .size(24.dp)
                .clickable(onClick = onClick),
        )
        Text(
            text = countText,
            style = Mut2TextStyles.ActionCounter,
        )
    }
}

@Composable
private fun PostCaption(post: FeedPostUiModel) {
    val captionText = remember(post.username, post.caption) {
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                append(post.username)
            }
            append(" ")
            append(post.caption)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
    ) {
        Text(
            text = captionText,
            style = CaptionStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = relativeTime(post.ageMinutes),
            style = Mut2TextStyles.Timestamp.copy(color = TimestampColor),
        )
    }
}

@Composable
private fun AvatarBadge(
    username: String,
    color: Color,
    imageUrl: String?,
    size: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, AvatarBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "",
                color = Color.White,
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun relativeTime(ageMinutes: Long): String = when {
    ageMinutes < 1L -> stringResource(R.string.time_just_now)
    ageMinutes < 60L -> pluralStringResource(
        R.plurals.time_minutes_ago,
        ageMinutes.toInt(),
        ageMinutes.toInt(),
    )
    ageMinutes < 1440L -> (ageMinutes / 60L).toInt().let { hours ->
        pluralStringResource(R.plurals.time_hours_ago, hours, hours)
    }
    else -> (ageMinutes / 1440L).toInt().let { days ->
        pluralStringResource(R.plurals.time_days_ago, days, days)
    }
}

@Preview(name = "Post card - English", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun Mut2PostCardPreviewEnglish() {
    Mut2Theme {
        Mut2PostCard(post = previewPost("river.notes", "Golden hour on the ridge.", isPortrait = false))
    }
}

@Preview(
    name = "Post card - Arabic RTL",
    showBackground = true,
    backgroundColor = 0xFF000000,
    locale = "ar",
)
@Composable
private fun Mut2PostCardPreviewArabic() {
    Mut2Theme {
        Mut2PostCard(post = previewPost("sara_alwan", "Good morning from Amman.", isPortrait = true))
    }
}

/** Sample post for previews only. The app never shows this. */
private fun previewPost(name: String, caption: String, isPortrait: Boolean) = FeedPostUiModel(
    id = name,
    username = name,
    avatarColor = Color(0xFF3D5A80),
    audioLabel = null,
    caption = caption,
    ageMinutes = 45L,
    likeCount = 312L,
    commentCount = 12L,
    shareCount = 3L,
    isLiked = false,
    isBookmarked = false,
    isPortrait = isPortrait,
    isVideo = false,
    mediaStart = Color(0xFF0D1B2A),
    mediaEnd = Color(0xFFE76F51),
)
