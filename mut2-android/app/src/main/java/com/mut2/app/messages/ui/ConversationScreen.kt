package com.mut2.app.messages.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.animateItem
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.mut2.app.R
import com.mut2.app.messages.data.GifItem
import com.mut2.app.messages.data.GiphyRepository
import com.mut2.app.messages.data.MessageRow
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(
    onBack: () -> Unit,
    vm: ConversationViewModel = hiltViewModel(),
) {
    val messages by vm.messages.collectAsState()
    val header by vm.header.collectAsState()
    val error by vm.error.collectAsState()
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var showGif by rememberSaveable { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.sendMedia(context.contentResolver, uri)
    }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        ChatHeader(
            avatar = header?.peerAvatarUrl,
            name = header?.peerUsername.orEmpty(),
            followers = header?.peerFollowers ?: 0,
            following = header?.peerFollowing ?: 0,
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = true,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(messages.asReversed(), key = { it.clientId }) { m ->
                MessageBubble(m, mine = m.senderId == vm.meId, modifier = Modifier.animateItem())
            }
        }

        error?.let {
            Text(it, color = Color(0xFFFF6B6B), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp))
        }

        Composer(
            value = input,
            onValueChange = { input = it },
            onSend = {
                vm.sendText(input)
                input = ""
            },
            onMedia = {
                mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onGif = { showGif = true },
        )
    }

    if (showGif) {
        GifSheet(
            onPick = { url ->
                vm.sendGif(url)
                showGif = false
            },
            onDismiss = { showGif = false },
        )
    }
}

@Composable
private fun ChatHeader(avatar: String?, name: String, followers: Int, following: Int, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) { Text("←", color = Color.White, fontSize = 20.sp) }
        AvatarCircle(avatar, 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.followers_following, followers, following),
                color = Color(0xFF8E8E8E),
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
fun MessageBubble(m: MessageRow, mine: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val fade by animateFloatAsState(if (m.pending) 0.55f else 1f, label = "fade")
    val isText = m.kind == "text" || m.kind == "story_reply"
    val bubbleColor = when {
        !isText -> Color.Transparent
        mine -> Color(0xFF3797F0)
        else -> Color(0xFF262626)
    }

    Row(
        modifier.fillMaxWidth().alpha(fade),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(bubbleColor)
                .padding(if (isText) PaddingValues(horizontal = 12.dp, vertical = 8.dp) else PaddingValues(0.dp)),
        ) {
            when (m.kind) {
                "image", "gif" -> AsyncImage(
                    model = m.mediaUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(220.dp, 260.dp).clip(RoundedCornerShape(16.dp)),
                )
                "video" -> Box(
                    Modifier
                        .size(200.dp, 260.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1C1C1C))
                        .clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.mediaUrl.orEmpty())))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("▶", color = Color.White, fontSize = 40.sp)
                }
                "story_reply" -> Column {
                    AsyncImage(
                        model = m.storyThumbUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(120.dp, 160.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    if (!m.body.isNullOrBlank()) {
                        Text(m.body, color = Color.White, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                else -> Text(m.body.orEmpty(), color = Color.White)
            }
        }
        if (m.failed) Text(" !", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onMedia: () -> Unit,
    onGif: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onMedia) { Text("🖼", fontSize = 20.sp) }
        TextButton(onClick = onGif) { Text("GIF", color = Color.White, fontWeight = FontWeight.Bold) }
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(stringResource(R.string.message_placeholder), color = Color(0xFF8E8E8E)) },
            shape = RoundedCornerShape(24.dp),
            maxLines = 4,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF262626),
                unfocusedContainerColor = Color(0xFF262626),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f),
        )
        AnimatedVisibility(
            visible = value.isNotBlank(),
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            TextButton(onClick = onSend) {
                Text(stringResource(R.string.send), color = Color(0xFF3797F0), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GifSheet(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var gifs by remember { mutableStateOf<List<GifItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(query, retry) {
        delay(400) // debounce: typing cancels the previous request
        loading = true
        error = null
        runCatching { GiphyRepository.search(query.trim()) }
            .onSuccess { gifs = it }
            .onFailure { error = it.message ?: "error" }
        loading = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF121212)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.gif_search_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            when {
                loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                error != null -> Column(
                    Modifier.fillMaxWidth().height(300.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(stringResource(R.string.gif_error), color = Color.White)
                    Button(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
                }
                gifs.isEmpty() -> Box(
                    Modifier.fillMaxWidth().height(300.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.no_gifs), color = Color(0xFF8E8E8E))
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().height(420.dp),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(gifs, key = { it.id }) { g ->
                        AsyncImage(
                            model = g.preview,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPick(g.full) },
                        )
                    }
                }
            }
        }
    }
}
