package com.mut2.feature.feed.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.feature.feed.R
import com.mut2.feature.feed.model.CommentUiModel
import com.mut2.feature.feed.model.FakeCommentsData
import java.text.NumberFormat

private val SheetBackground = Color(0xFF1C1C1E)
private val DividerColor = Color(0xFF2C2C2E)
private val SecondaryText = Color(0xFFA8A8A8)
private val InputBorder = Color(0xFF3A3A3C)
private val DragHandleColor = Color(0xFF636366)
private val LikedColor = Color(0xFFFF3040)
private val EmojiReactions = listOf("❤️", "🙌", "🔥", "👏", "😢", "😍", "😮", "😂")

/**
 * Instagram-style comments sheet. New comments are local state only for Phase 1.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Mut2CommentsBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initialComments: List<CommentUiModel> = FakeCommentsData.comments,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val comments = remember { mutableStateListOf<CommentUiModel>().apply { addAll(initialComments) } }
    var draft by remember { mutableStateOf("") }
    val justNow = stringResource(R.string.time_just_now)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBackground,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { DragHandle() },
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.cm_title),
                    color = Mut2TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = DividerColor)

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                items(items = comments, key = { it.id }) { comment ->
                    CommentRow(
                        comment = comment,
                        onLikeClick = {
                            val index = comments.indexOfFirst { it.id == comment.id }
                            if (index >= 0) {
                                val current = comments[index]
                                comments[index] = current.copy(
                                    isLiked = !current.isLiked,
                                    likeCount = current.likeCount + (if (current.isLiked) -1L else 1L),
                                )
                            }
                        },
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = DividerColor)

            // Sticky composer: stays above the keyboard and the gesture bar.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(top = 8.dp, bottom = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    EmojiReactions.forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 22.sp,
                            modifier = Modifier.clickable { draft += emoji },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarCircle(
                        username = FakeCommentsData.currentUsername,
                        color = FakeCommentsData.currentUserAvatarColor,
                        size = 34.dp,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(CircleShape)
                            .border(1.dp, InputBorder, CircleShape)
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.cm_placeholder),
                                    fontSize = 13.5.sp,
                                    color = SecondaryText,
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                textStyle = TextStyle(fontSize = 13.5.sp, color = Mut2TextPrimary),
                                cursorBrush = SolidColor(Mut2TextPrimary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (draft.isBlank()) {
                            GifBadge()
                        } else {
                            SendButton(
                                onClick = {
                                    val text = draft.trim()
                                    comments.add(
                                        CommentUiModel(
                                            id = "c_${System.nanoTime()}",
                                            username = FakeCommentsData.currentUsername,
                                            avatarColor = FakeCommentsData.currentUserAvatarColor,
                                            text = text,
                                            age = justNow,
                                            likeCount = 0L,
                                        ),
                                    )
                                    draft = ""
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DragHandle() {
    Box(
        modifier = Modifier
            .padding(top = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(DragHandleColor),
    )
}

@Composable
private fun CommentRow(
    comment: CommentUiModel,
    onLikeClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AvatarCircle(
            username = comment.username,
            color = comment.avatarColor,
            size = 34.dp,
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = comment.username,
                    color = Mut2TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = comment.age, color = SecondaryText, fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = comment.text, color = Mut2TextPrimary, fontSize = 13.5.sp)

            comment.imageStart?.let { start ->
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(start, comment.imageEnd ?: start))),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.cm_reply),
                color = SecondaryText,
                fontSize = 12.sp,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(
                    if (comment.isLiked) CoreR.drawable.ic_mut2_heart_filled else CoreR.drawable.ic_mut2_heart_outline,
                ),
                contentDescription = stringResource(CoreR.string.action_like),
                tint = if (comment.isLiked) LikedColor else SecondaryText,
                modifier = Modifier.size(16.dp).clickable(onClick = onLikeClick),
            )
            if (comment.likeCount > 0L) {
                Text(
                    text = NumberFormat.getIntegerInstance().format(comment.likeCount),
                    color = SecondaryText,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun GifBadge() {
    Box(
        modifier = Modifier
            .padding(start = 6.dp)
            .border(1.5.dp, Mut2TextPrimary, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = stringResource(R.string.cm_gif),
            color = Mut2TextPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SendButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(CoreR.drawable.ic_send),
            contentDescription = stringResource(CoreR.string.action_send),
            tint = Mut2TextPrimary,
            modifier = Modifier.size(18.dp),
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
            .border(1.dp, Color(0xFF262626), CircleShape),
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
