package com.mut2.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .height(Mut2Dimens.StoriesTrayHeight),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(Mut2Dimens.StoriesItemSpacing),
    ) {
        items(items = stories, key = { it.id }) { story ->
            Column(
                modifier = Modifier.width(Mut2Dimens.StoryRingSize),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Mut2StoryRing()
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
