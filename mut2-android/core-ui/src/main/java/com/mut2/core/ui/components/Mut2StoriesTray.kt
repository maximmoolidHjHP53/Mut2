package com.mut2.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R
import com.mut2.core.ui.model.Mut2StoryUi
import com.mut2.core.ui.theme.Mut2Background
import com.mut2.core.ui.theme.Mut2Dimens
import com.mut2.core.ui.theme.Mut2StoryRingEnd
import com.mut2.core.ui.theme.Mut2StoryRingMid
import com.mut2.core.ui.theme.Mut2StoryRingStart
import com.mut2.core.ui.theme.Mut2TextStyles

@Composable
fun Mut2StoryRing(
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit = {},
) {
    val ringBrush = Brush.linearGradient(
        colors = listOf(Mut2StoryRingStart, Mut2StoryRingMid, Mut2StoryRingEnd),
    )
    // 76dp outer = 2.5dp gradient stroke + 1.5dp gap + 68dp avatar + 1.5dp gap + 2.5dp stroke
    Box(
        modifier = modifier
            .size(Mut2Dimens.StoryRingSize)
            .background(brush = ringBrush, shape = CircleShape)
            .padding(Mut2Dimens.StoryRingStroke)
            .background(color = Mut2Background, shape = CircleShape)
            .padding(Mut2Dimens.StoryRingGap),
        contentAlignment = Alignment.Center,
    ) {
        Mut2Avatar(size = Mut2Dimens.StoryAvatarSize, content = avatar)
    }
}

@Composable
fun Mut2StoriesTray(
    stories: List<Mut2StoryUi>,
    modifier: Modifier = Modifier,
    selfAvatarUrl: String? = null,
    onAddStoryClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val selfAvatarRequest = remember(selfAvatarUrl) {
        selfAvatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(180, 180)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .height(Mut2Dimens.StoriesTrayHeight),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(Mut2Dimens.StoriesItemSpacing),
    ) {
        items(items = stories, key = { it.id }) { story ->
            val isSelf = story.username == "Your story"
            Column(
                modifier = Modifier
                    .width(Mut2Dimens.StoryRingSize)
                    .clickable(enabled = isSelf, onClick = onAddStoryClick),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.size(Mut2Dimens.StoryRingSize)) {
                    Mut2StoryRing(
                        avatar = {
                            if (isSelf && selfAvatarRequest != null) {
                                AsyncImage(
                                    model = selfAvatarRequest,
                                    contentDescription = story.username,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    )
                    if (isSelf) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .background(Mut2Background, CircleShape)
                                .padding(2.dp)
                                .background(Color(0xFF0095F6), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_mut2_plus),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = story.username,
                    style = Mut2TextStyles.StoryUsername,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
