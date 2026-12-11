package com.mut2.feature.feed.ui.components

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import java.io.File
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.theme.Mut2Scrim
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.core.ui.theme.Mut2TextStyles
import com.mut2.feature.feed.R
import com.mut2.feature.feed.model.FeedPostUiModel
import kotlinx.coroutines.launch
import java.text.NumberFormat

private val CardBackground = Color(0xFF000000)
private val MediaPlaceholder = Color(0xFF121216)
private val AvatarBorder = Color(0xFF262626)
private val TimestampColor = Color(0xFFA8A8A8)
private val LikedColor = Color(0xFFFF3040)
private val CaptionStyle = TextStyle(
    fontSize = 13.5.sp,
    lineHeight = 18.sp,
    color = Mut2TextPrimary,
)

enum class FollowRelation {
    Self,
    NotFollowing,
    FollowBack,
    Following,
}

@Composable
fun Mut2PostCard(
    post: FeedPostUiModel,
    followRelation: FollowRelation = FollowRelation.Self,
    onFollowToggle: (Boolean) -> Unit = {},
    onAuthorClick: () -> Unit = {},
    isPlaying: Boolean = true,
    globalMuted: Boolean = true,
    onGlobalMuteChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    onCommentClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onMoreClick: () -> Unit = {},
    onLikeToggle: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val likeScale = remember { Animatable(1f) }

    val likedState = remember(post.id, post.isLiked) { mutableStateOf(post.isLiked) }
    val likesState = remember(post.id, post.likeCount) { mutableLongStateOf(post.likeCount) }
    var bookmarked by remember(post.id) { mutableStateOf(post.isBookmarked) }
    val effectiveMuted = if (!isPlaying) true else globalMuted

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
    val onMuteToggle = remember(post.id, globalMuted, isPlaying) { { if (isPlaying) onGlobalMuteChange(!globalMuted) else onGlobalMuteChange(false); Unit } }
    val onBookmarkClick = remember(post.id) { { bookmarked = !bookmarked; Unit } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CardBackground),
    ) {
        PostHeader(post = post, followRelation = followRelation, onFollowToggle = onFollowToggle, onAuthorClick = onAuthorClick, onMoreClick = onMoreClick)
        PostMedia(
            post = post,
            isPlaying = isPlaying,
            muted = effectiveMuted,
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
    followRelation: FollowRelation,
    onFollowToggle: (Boolean) -> Unit,
    onAuthorClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).clickable(onClick = onAuthorClick),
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
        if (followRelation != FollowRelation.Self) {
            val isFollowing = followRelation == FollowRelation.Following
            val label = when (followRelation) {
                FollowRelation.Following -> "Following"
                FollowRelation.FollowBack -> "Follow back"
                FollowRelation.NotFollowing -> "Follow"
                FollowRelation.Self -> ""
            }
            Box(
                modifier = Modifier
                    .padding(end = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isFollowing) Color(0xFF262629) else Color(0xFF0095F6))
                    .clickable { onFollowToggle(!isFollowing) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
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
    isPlaying: Boolean,
    muted: Boolean,
    onMuteToggle: () -> Unit,
) {
    // Compact 16:9 edge-to-edge frame matching Instagram feed card proportions
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clipToBounds()
            .background(MediaPlaceholder),
    ) {
        val context = LocalContext.current
        val url = post.mediaUrl

        // Progressive blurred ambient placeholder while media initializes or caches
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(20.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            post.mediaStart.copy(alpha = 0.28f),
                            Color(0xFF181820),
                            post.mediaEnd.copy(alpha = 0.28f),
                        )
                    )
                ),
        )

        if (url != null && post.isVideo) {
            // Instant cached video thumbnail underneath TextureView so paused videos are never blank
            val cachedFrame by produceState<ImageBitmap?>(
                initialValue = Mut2MediaFrameCache.getMemory(url),
                url,
            ) {
                value = Mut2MediaFrameCache.getOrExtractVideoFrame(context, url)
            }
            cachedFrame?.let { frame ->
                Image(
                    bitmap = frame,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            InstagramFeedVideoSurface(
                videoUrl = url,
                isPlaying = isPlaying,
                muted = muted,
                onToggleMute = onMuteToggle,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (url != null) {
            var imageLoaded by remember(url) { mutableStateOf(false) }
            val mediaRequest = remember(url) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(720, 405)
                    .allowHardware(true)
                    .crossfade(180)
                    .build()
            }
            AsyncImage(
                model = mediaRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { imageLoaded = true },
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!imageLoaded) Modifier.blur(16.dp) else Modifier),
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
private fun InstagramFeedVideoSurface(
    videoUrl: String,
    isPlaying: Boolean,
    muted: Boolean,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var prepared by remember(videoUrl) { mutableStateOf(false) }
    var finished by remember(videoUrl) { mutableStateOf(false) }

    LaunchedEffect(isPlaying, prepared, player) {
        val mp = player ?: return@LaunchedEffect
        if (!prepared) return@LaunchedEffect
        runCatching {
            if (isPlaying) {
                if (!finished && !mp.isPlaying) mp.start()
            } else {
                if (mp.isPlaying) mp.pause()
                mp.setVolume(0f, 0f)
            }
        }
    }

    DisposableEffect(muted, isPlaying, player) {
        val vol = if (muted || !isPlaying) 0f else 1f
        runCatching { player?.setVolume(vol, vol) }
        onDispose {}
    }

    DisposableEffect(videoUrl) {
        onDispose {
            runCatching {
                player?.stop()
                player?.release()
            }
            player = null
        }
    }

    Box(modifier = modifier) {
        key(videoUrl) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                val mp = MediaPlayer()
                                player = mp
                                runCatching {
                                    mp.setDataSource(ctx, Uri.parse(videoUrl))
                                    mp.setSurface(Surface(st))
                                    mp.isLooping = false
                                    mp.setOnVideoSizeChangedListener { _, videoW, videoH ->
                                        applyCenterCropMatrix(this@apply, w, h, videoW, videoH)
                                    }
                                    mp.setOnPreparedListener { readyPlayer ->
                                        prepared = true
                                        val vol = if (muted || !isPlaying) 0f else 1f
                                        readyPlayer.setVolume(vol, vol)
                                        finished = false
                                        if (isPlaying) {
                                            readyPlayer.start()
                                        } else {
                                            readyPlayer.seekTo(1)
                                        }
                                    }
                                    mp.setOnCompletionListener {
                                        finished = true
                                    }
                                    mp.prepareAsync()
                                }
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                                val mp = player ?: return
                                if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                                    applyCenterCropMatrix(this@apply, w, h, mp.videoWidth, mp.videoHeight)
                                }
                            }

                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                runCatching {
                                    player?.stop()
                                    player?.release()
                                }
                                player = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                        setOnClickListener {
                            if (finished) {
                                finished = false
                                runCatching {
                                    player?.seekTo(0)
                                    player?.start()
                                }
                            } else {
                                onToggleMute()
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Smooth fade-in end-of-video overlay with ONLY "Watch again" (no "Watch more reels")
        AnimatedVisibility(
            visible = finished,
            enter = fadeIn(animationSpec = tween(durationMillis = 280)),
            exit = fadeOut(animationSpec = tween(durationMillis = 200)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable {
                        finished = false
                        runCatching {
                            player?.seekTo(0)
                            player?.start()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_mut2_repost),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.watch_again),
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private fun applyCenterCropMatrix(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    var scaleX = 1f
    var scaleY = 1f
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
    } else {
        scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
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
    val likeModifier = remember(likeScale) {
        Modifier.graphicsLayer {
            scaleX = likeScale.value
            scaleY = likeScale.value
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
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
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
    ) {
        Text(
            text = captionText,
            style = CaptionStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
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
    val context = LocalContext.current
    val req = remember(imageUrl) {
        imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            val model: Any = if (url.startsWith("/")) File(url) else url
            ImageRequest.Builder(context)
                .data(model)
                .size(120, 120)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, AvatarBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (req != null) {
            AsyncImage(
                model = req,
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

}