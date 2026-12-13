package com.mut2.app.messages.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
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
import com.mut2.app.messages.data.PeerHeader
import com.mut2.core.ui.R as CoreR
import kotlinx.coroutines.delay

private val PillSurface = Color(0xFF262626)
private val IgBlue = Color(0xFF0095F6)
private val OutgoingPurple = Brush.verticalGradient(listOf(Color(0xFF6C5CE7), Color(0xFF4B3FBF)))
private val QuickReactions = listOf("❤️", "😂", "😮", "😢", "😡", "👍")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit = {},
    vm: ConversationViewModel = hiltViewModel(),
) {
    val messages by vm.messages.collectAsState()
    val header by vm.header.collectAsState()
    val error by vm.error.collectAsState()
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var showGif by rememberSaveable { mutableStateOf(false) }
    var selectedMsg by remember { mutableStateOf<MessageRow?>(null) }
    var replyingTo by remember { mutableStateOf<MessageRow?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.sendMedia(context.contentResolver, uri)
    }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        ChatHeader(
            header = header,
            onBack = onBack,
            onProfileClick = { header?.peerId?.let(onOpenProfile) },
        )

        if (messages.isEmpty()) {
            SayHiEmpty(
                avatar = header?.peerAvatarUrl,
                name = header?.peerUsername.orEmpty(),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            items(messages.asReversed(), key = { it.clientId }) { m ->
                val mine = m.senderId == vm.meId
                MessageBubble(
                    m = m,
                    mine = mine,
                    peerAvatar = header?.peerAvatarUrl,
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = { selectedMsg = m },
                    ),
                )
            }
            item(key = "peer_hero") {
                header?.let { h ->
                    PeerHeroCard(header = h, onViewProfile = { onOpenProfile(h.peerId) })
                }
            }
        }

        error?.let {
            Text(it, color = Color(0xFFFF453A), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
        }

        replyingTo?.let { target ->
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF1C1C1E)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Replying to: ${target.body?.take(42) ?: target.kind}",
                    color = Color(0xFFA8A8A8),
                    fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f),
                )
                Text("✕", color = Color(0xFFA8A8A8), modifier = Modifier.clickable { replyingTo = null }.padding(4.dp))
            }
        }

        InstagramComposer(
            value = input,
            onValueChange = { input = it },
            onSend = {
                val prefix = replyingTo?.body?.take(20)?.let { "↩ $it | " }.orEmpty()
                vm.sendText(prefix + input)
                input = ""
                replyingTo = null
            },
            onMedia = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
            onGif = { showGif = true },
        )
    }

    selectedMsg?.let { msg ->
        ModalBottomSheet(
            onDismissRequest = { selectedMsg = null },
            containerColor = Color(0xFF1C1C1E),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 28.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF2C2C2E)).padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QuickReactions.forEach { emoji ->
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).clickable {
                                vm.sendReaction(emoji, msg)
                                selectedMsg = null
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 26.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF2C2C2E))) {
                    MsgSheetRow("Reply", CoreR.drawable.ic_mut2_reply) { replyingTo = msg; selectedMsg = null }
                    if (!msg.body.isNullOrBlank()) {
                        MsgSheetDivider()
                        MsgSheetRow("Copy", CoreR.drawable.ic_mut2_copy) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("msg", msg.body.orEmpty()))
                            selectedMsg = null
                        }
                    }
                    if (msg.senderId == vm.meId) {
                        MsgSheetDivider()
                        MsgSheetRow("Unsend", CoreR.drawable.ic_mut2_trash, danger = true) {
                            vm.deleteMessage(msg)
                            selectedMsg = null
                        }
                    }
                }
            }
        }
    }

    if (showGif) {
        GifSheet(
            onPick = { url -> vm.sendGif(url); showGif = false },
            onDismiss = { showGif = false },
        )
    }
}

@Composable
private fun SheetAction(label: String, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        color = if (danger) Color(0xFFFF453A) else Color.White,
        fontSize = 16.sp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 8.dp),
    )
}

@Composable
private fun ChatHeader(header: PeerHeader?, onBack: () -> Unit, onProfileClick: () -> Unit) {
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(CoreR.drawable.ic_mut2_back), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Row(Modifier.weight(1f).clickable(onClick = onProfileClick), verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(header?.peerAvatarUrl, 32.dp, header?.peerUsername?.firstOrNull()?.toString() ?: "U")
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    header?.peerUsername.orEmpty(),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "@${header?.peerUsername.orEmpty()}",
                    color = Color(0xFF8E8E8E),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = { Toast.makeText(ctx, "Calls are not available yet", Toast.LENGTH_SHORT).show() }) {
            Icon(painterResource(CoreR.drawable.ic_mut2_phone), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = { Toast.makeText(ctx, "Video calls are not available yet", Toast.LENGTH_SHORT).show() }) {
            Icon(painterResource(CoreR.drawable.ic_mut2_video), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = onProfileClick) {
            Icon(painterResource(CoreR.drawable.ic_mut2_info), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun PeerHeroCard(header: PeerHeader, onViewProfile: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AvatarCircle(header.peerAvatarUrl, 88.dp, header.peerUsername.firstOrNull()?.toString() ?: "U")
        Spacer(Modifier.height(10.dp))
        Text(header.peerUsername, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("@${header.peerUsername} · Mut2", color = Color(0xFFA8A8A8), fontSize = 13.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(R.string.followers_following, header.peerFollowers, header.peerFollowing),
            color = Color(0xFFA8A8A8),
            fontSize = 12.5.sp,
        )
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(PillSurface).clickable(onClick = onViewProfile).padding(horizontal = 16.dp, vertical = 7.dp)
        ) {
            Text("View profile", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun MessageBubble(m: MessageRow, mine: Boolean, peerAvatar: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val fade by animateFloatAsState(if (m.pending) 0.55f else 1f, label = "fade")
    val isText = m.kind == "text" || m.kind == "story_reply"

    Row(
        modifier.fillMaxWidth().alpha(fade),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) {
            AvatarCircle(peerAvatar, 28.dp)
            Spacer(Modifier.width(8.dp))
        }
        Box(
            Modifier
                .widthIn(max = 270.dp)
                .clip(RoundedCornerShape(20.dp))
                .then(
                    when {
                        !isText -> Modifier
                        mine -> Modifier.background(OutgoingPurple)
                        else -> Modifier.background(PillSurface)
                    }
                )
                .padding(if (isText) PaddingValues(horizontal = 14.dp, vertical = 9.dp) else PaddingValues(0.dp)),
        ) {
            when (m.kind) {
                "image", "gif" -> AsyncImage(
                    model = m.mediaUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(210.dp, 250.dp).clip(RoundedCornerShape(18.dp)),
                )
                "video" -> Box(
                    Modifier.size(200.dp, 250.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1C1C1C))
                        .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.mediaUrl.orEmpty()))) },
                    contentAlignment = Alignment.Center,
                ) { Text("▶", color = Color.White, fontSize = 40.sp) }
                "story_reply" -> Column {
                    AsyncImage(
                        model = m.storyThumbUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(120.dp, 160.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    if (!m.body.isNullOrBlank()) Text(m.body, color = Color.White, modifier = Modifier.padding(top = 6.dp))
                }
                else -> Text(m.body.orEmpty(), color = Color.White, fontSize = 14.5.sp, lineHeight = 19.sp)
            }
        }
        if (m.failed) Text(" !", color = Color(0xFFFF453A), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InstagramComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onMedia: () -> Unit,
    onGif: () -> Unit,
) {
    val hasText = value.isNotBlank()
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!hasText) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(IgBlue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(CoreR.drawable.ic_mut2_camera), null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, Color(0xFF3A3A3C), RoundedCornerShape(20.dp))
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                maxLines = 4,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.weight(1f).padding(vertical = 9.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text("Message...", color = Color(0xFF8E8E8E), fontSize = 15.sp)
                        inner()
                    }
                },
            )
            if (!hasText) {
                IconButton(onClick = onMedia, modifier = Modifier.size(36.dp)) {
                    Icon(painterResource(CoreR.drawable.ic_mut2_media), null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                IconButton(onClick = onGif, modifier = Modifier.size(36.dp)) {
                    Icon(painterResource(CoreR.drawable.ic_mut2_sticker), null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            } else {
                Text(
                    "Send",
                    color = IgBlue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onSend).padding(horizontal = 10.dp, vertical = 8.dp),
                )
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
        delay(400)
        loading = true; error = null
        runCatching { GiphyRepository.search(query.trim()) }.onSuccess { gifs = it }.onFailure { error = it.message ?: "error" }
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
                loading -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = IgBlue)
                error != null -> Column(Modifier.fillMaxWidth().height(300.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(stringResource(R.string.gif_error), color = Color.White)
                    Button(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
                }
                gifs.isEmpty() -> Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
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
                            modifier = Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable { onPick(g.full) },
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun SayHiEmpty(avatar: String?, name: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AvatarCircle(url = avatar, size = 88.dp)
        Spacer(Modifier.height(12.dp))
        Text(name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.height(16.dp))
        Text("Say hi 🖐️", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text("You follow each other. Send the first message.", color = Color(0xFF8E8E8E), fontSize = 13.sp)
    }
}

@Composable
private fun MsgSheetRow(label: String, iconRes: Int, danger: Boolean = false, onClick: () -> Unit) {
    val tint = if (danger) Color(0xFFFF453A) else Color.White
    Row(
        Modifier.fillMaxWidth().height(52.dp).clickable(onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(iconRes), null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = tint, fontSize = 16.sp)
    }
}

@Composable
private fun MsgSheetDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF3A3A3C))
}
