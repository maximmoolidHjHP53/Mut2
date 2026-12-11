package com.mut2.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    hasActiveStory: Boolean = true,
    avatar: @Composable () -> Unit = {},
) {
    val ringBrush = if (hasActiveStory) {
        Brush.linearGradient(colors = listOf(Mut2StoryRingStart, Mut2StoryRingMid, Mut2StoryRingEnd))
    } else {
        Brush.linearGradient(colors = listOf(Color(0xFF2C2C2E), Color(0xFF2C2C2E)))
    }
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
    selfHasStory: Boolean = false,
    selfAvatar: @Composable () -> Unit = {},
    otherAvatar: @Composable (Mut2StoryUi) -> Unit = {},
    onStoryClick: (index: Int, story: Mut2StoryUi) -> Unit = { _, _ -> },
    onAddStoryClick: () -> Unit = {},
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .height(Mut2Dimens.StoriesTrayHeight),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(Mut2Dimens.StoriesItemSpacing),
    ) {
        itemsIndexed(items = stories, key = { _, item -> item.id }) { index, story ->
            val isSelf = index == 0 && story.username == "Your story"
            Column(
                modifier = Modifier
                    .width(Mut2Dimens.StoryRingSize)
                    .clickable {
                        if (isSelf && !selfHasStory) onAddStoryClick()
                        else onStoryClick(index, story)
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.size(Mut2Dimens.StoryRingSize)) {
                    Mut2StoryRing(
                        hasActiveStory = if (isSelf) selfHasStory else true,
                        avatar = {
                            if (isSelf) selfAvatar() else otherAvatar(story)
                        }
                    )
                    if (isSelf) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .background(Mut2Background, CircleShape)
                                .padding(2.dp)
                                .background(Color(0xFF0095F6), CircleShape)
                                .clickable(onClick = onAddStoryClick),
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
