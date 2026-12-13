package com.mut2.app.messages.ui

import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.LaunchedEffect
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Tasks
import com.mut2.app.R
import com.mut2.app.messages.data.Barangay
import com.mut2.app.messages.data.GifItem
import com.mut2.app.messages.data.GiphyRepository
import com.mut2.app.messages.data.InboxRow
import com.mut2.app.messages.data.UserSuggestion
import com.mut2.core.ui.R as CoreR
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val PillBg = Color(0xFF262626)
private val ComposerBg = Color(0xFF0E0E12)
private val MutedGray = Color(0xFFA8A8A8)
private val IgBlue = Color(0xFF0095F6)

@Composable
fun AvatarCircle(url: String?, size: Dp, fallbackLetter: String = "M") {
    val resolved = remember(url) {
        when {
            url.isNullOrBlank() -> null
            url.startsWith("/") -> File(url)
            else -> com.mut2.core.network.MediaUrls.publicUrl(url, "avatars")
        }
    }
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(PillBg),
        contentAlignment = Alignment.Center,
    ) {
        if (resolved != null) {
            AsyncImage(
                model = resolved,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(fallbackLetter.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    selfUsername: String = "",
    selfAvatarUrl: String? = null,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    vm: MessagesViewModel = hiltViewModel(),
) {
    val tab by vm.tab.collectAsState()
    val rows by vm.items.collectAsState()
    val loading by vm.loading.collectAsState()
    val me by vm.me.collectAsState()
    val myNote by vm.myNote.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val followedIds by vm.followedIds.collectAsState()
    LaunchedEffect(Unit) { vm.refresh(force = true) }

    var actionFor by remember { mutableStateOf<InboxRow?>(null) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }

    val effectiveName = selfUsername.ifBlank { me?.peerUsername.orEmpty() }
    val effectiveAvatar = selfAvatarUrl?.takeIf { it.isNotBlank() } ?: me?.peerAvatarUrl

    val visibleRows = remember(rows, unreadOnly) {
        if (unreadOnly) rows.filter { it.unread } else rows
    }
    val peerNotes = remember(rows) { rows.filter { !it.noteText.isNullOrBlank() } }

    if (editingNote) {
        FullScreenNoteComposer(
            vm = vm,
            avatarUrl = effectiveAvatar,
            fallbackLetter = effectiveName.firstOrNull()?.toString() ?: "M",
            initialText = myNote?.body.orEmpty(),
            initialLocation = myNote?.locationName,
            initialGif = myNote?.gifUrl,
            initialAudience = myNote?.audience ?: "friends",
            onClose = { editingNote = false },
            onShare = { body, location, gifUrl, audience ->
                vm.saveNote(body, location, gifUrl, audience)
                editingNote = false
            },
        )
        return
    }

    if (searching) {
        SearchPeopleOverlay(
            query = searchQuery,
            results = searchResults,
            onQueryChange = {
                searchQuery = it
                vm.searchPeople(it)
            },
            onClose = { searching = false; searchQuery = "" },
            onOpenChat = { peerId -> searching = false; onOpen(peerId) },
        )
        return
    }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(CoreR.drawable.ic_mut2_back), null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = effectiveName.ifBlank { stringResource(R.string.messages_title) },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                painterResource(CoreR.drawable.ic_mut2_chevron_down),
                null,
                tint = Color.White,
                modifier = Modifier.padding(start = 4.dp).size(16.dp),
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { searching = true; vm.searchPeople("") }) {
                Icon(painterResource(CoreR.drawable.ic_mut2_compose), null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(PillBg)
                .clickable { searching = true; vm.searchPeople("") }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(CoreR.drawable.ic_mut2_search), null, tint = MutedGray, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text("Search", color = MutedGray, fontSize = 15.sp)
        }

        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = IgBlue, trackColor = Color.Black)

        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "notes_tray") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "me_note") {
                        NoteBubble(
                            label = stringResource(R.string.your_note),
                            avatar = effectiveAvatar,
                            fallback = effectiveName.firstOrNull()?.toString() ?: "M",
                            note = myNote?.body,
                            location = myNote?.locationName,
                            gifUrl = myNote?.gifUrl,
                            isSelf = true,
                            onClick = { editingNote = true },
                        )
                    }
                    items(peerNotes, key = { "note_${it.id}" }) { p ->
                        NoteBubble(
                            label = p.peerUsername,
                            avatar = p.peerAvatarUrl,
                            fallback = p.peerUsername.firstOrNull()?.toString() ?: "U",
                            note = p.noteText,
                            location = p.noteLocation,
                            gifUrl = null,
                            isSelf = false,
                            onClick = { onOpen(p.peerId) },
                        )
                    }
                }
            }

            item(key = "filter_chips") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterPill(
                        text = if (unreadOnly) "Unread ✕" else "Filters ⌄",
                        selected = unreadOnly,
                        onClick = { unreadOnly = !unreadOnly },
                    )
                    FilterPill(text = stringResource(R.string.msg_tab_primary), selected = tab == 0) { vm.selectTab(0) }
                    FilterPill(text = stringResource(R.string.msg_tab_requests), selected = tab == 2) { vm.selectTab(2) }
                    FilterPill(text = stringResource(R.string.msg_tab_general), selected = tab == 1) { vm.selectTab(1) }
                }
            }

            if (visibleRows.isEmpty() && !loading) {
                item(key = "empty_chats") {
                    Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.no_conversations), color = MutedGray, fontSize = 14.sp)
                    }
                }
            } else {
                items(visibleRows, key = { it.id }) { row ->
                    InboxItem(
                        row = row,
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onOpen(row.peerId) },
                                onLongClick = { actionFor = row },
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            if (suggestions.isNotEmpty()) {
                item(key = "suggestions_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Accounts to follow", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("See all", color = IgBlue, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { searching = true; vm.searchPeople("") })
                    }
                }
                items(suggestions.take(6), key = { "sug_${it.id}" }) { user ->
                    val isFollowed = user.id in followedIds
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(user.id) }.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AvatarCircle(user.avatarUrl, 50.dp, user.username.firstOrNull()?.toString() ?: "U")
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(user.fullName.ifBlank { user.username }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@${user.username}", color = MutedGray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isFollowed) PillBg else IgBlue)
                                .clickable { if (!isFollowed) vm.follow(user.id) }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                        ) {
                            Text(if (isFollowed) "Following" else "Follow", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    actionFor?.let { row ->
        ModalBottomSheet(
            onDismissRequest = { actionFor = null },
            containerColor = Color(0xFF1C1C1E),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                if (row.status == "request" && row.requestedBy != vm.meId) {
                    IgSheetRow(stringResource(R.string.action_accept), null) { vm.accept(row); actionFor = null }
                    IgSheetDivider()
                }
                IgSheetRow(
                    stringResource(if (row.pinned) R.string.action_unpin else R.string.action_pin),
                    CoreR.drawable.ic_mut2_pin,
                ) { vm.setFlags(row, pinned = !row.pinned); actionFor = null }
                IgSheetDivider()
                IgSheetRow(
                    stringResource(if (row.muted) R.string.action_unmute else R.string.action_mute),
                    CoreR.drawable.ic_mut2_mute,
                ) { vm.setFlags(row, muted = !row.muted); actionFor = null }
                IgSheetDivider()
                IgSheetRow(stringResource(R.string.action_unread), CoreR.drawable.ic_mut2_unread) {
                    vm.setFlags(row, unread = true); actionFor = null
                }
                IgSheetDivider()
                IgSheetRow(stringResource(R.string.action_delete), CoreR.drawable.ic_mut2_trash, danger = true) {
                    vm.setFlags(row, hidden = true); actionFor = null
                }
            }
        }
    }
}

@Composable
private fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color.White else PillBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(text = text, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InboxItem(row: InboxRow, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AvatarCircle(row.peerAvatarUrl, 56.dp, row.peerUsername.firstOrNull()?.toString() ?: "U")
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.peerUsername,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = if (row.unread) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (row.pinned) Text(" 📌", fontSize = 12.sp)
                if (row.muted) Text(" 🔇", fontSize = 12.sp)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                row.lastMessage?.takeIf { it.isNotBlank() } ?: "Say hi 🖐️",
                color = if (row.unread) Color.White else MutedGray,
                fontWeight = if (row.unread) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.unread) Box(Modifier.size(8.dp).clip(CircleShape).background(IgBlue))
    }
}

@Composable
private fun NoteBubble(
    label: String,
    avatar: String?,
    fallback: String,
    note: String?,
    location: String?,
    gifUrl: String?,
    isSelf: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier.width(86.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(86.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            AvatarCircle(avatar, 68.dp, fallback)
            val bubbleText = note?.takeIf { it.isNotBlank() } ?: if (isSelf && gifUrl == null) "Note..." else null
            if (bubbleText != null || gifUrl != null) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = PillBg,
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (gifUrl != null) {
                            AsyncImage(
                                model = gifUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                            )
                        }
                        if (bubbleText != null) {
                            Text(
                                text = bubbleText,
                                color = if (note.isNullOrBlank()) MutedGray else Color.White,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (isSelf) MutedGray else Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!location.isNullOrBlank()) {
            Text("📍 $location", color = IgBlue, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullScreenNoteComposer(
    vm: MessagesViewModel,
    avatarUrl: String?,
    fallbackLetter: String,
    initialText: String,
    initialLocation: String?,
    initialGif: String?,
    initialAudience: String,
    onClose: () -> Unit,
    onShare: (String, String?, String?, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var body by rememberSaveable { mutableStateOf(initialText) }
    var location by rememberSaveable { mutableStateOf(initialLocation) }
    var gifUrl by rememberSaveable { mutableStateOf(initialGif) }
    var audience by rememberSaveable { mutableStateOf(initialAudience) }

    var showLocationSheet by rememberSaveable { mutableStateOf(false) }
    var showGifSheet by rememberSaveable { mutableStateOf(false) }
    var showAudienceSheet by rememberSaveable { mutableStateOf(false) }

    var nearby by remember { mutableStateOf<List<Barangay>>(emptyList()) }
    var locBusy by remember { mutableStateOf(false) }
    var locError by remember { mutableStateOf<String?>(null) }

    fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun loadNearby() {
        locBusy = true; locError = null
        val loc = currentLocation(context)
        if (loc == null) locError = context.getString(R.string.location_unavailable)
        else runCatching { vm.nearbyBarangays(loc.latitude, loc.longitude) }.onSuccess { nearby = it }.onFailure { locError = context.getString(R.string.location_unavailable) }
        locBusy = false
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { loadNearby() } else locError = context.getString(R.string.location_denied)
    }

    val canShare = body.isNotBlank() || location != null || gifUrl != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposerBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Top-left X close button
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
            IconButton(onClick = onClose) {
                Text("✕", color = Color.White, fontSize = 22.sp)
            }
        }

        // Center Avatar + Overlapping Note Bubble + Location & GIF Icons
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.BottomCenter) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF232329),
                        modifier = Modifier.widthIn(min = 120.dp, max = 230.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (gifUrl != null) {
                                Box {
                                    AsyncImage(
                                        model = gifUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)),
                                    )
                                    Text(
                                        "✕",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xAA000000))
                                            .clickable { gifUrl = null }
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            BasicTextField(
                                value = body,
                                onValueChange = { if (it.length <= 60) body = it },
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                ),
                                cursorBrush = SolidColor(Color.White),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.Center) {
                                        if (body.isEmpty()) {
                                            Text("Note...", color = MutedGray, fontSize = 18.sp, textAlign = TextAlign.Center)
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(84.dp))
                }
                AvatarCircle(avatarUrl, 96.dp, fallbackLetter)
            }

            Spacer(Modifier.height(16.dp))

            // Two Instagram Circular Action Buttons: Location Pin & GIF (No Music)
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1D1D24))
                        .border(1.dp, Color(0xFF3A3A44), CircleShape)
                        .clickable { showGifSheet = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("GIF", color = Color(0xFF30D158), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            if (!location.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1D1D24))
                        .clickable { location = null }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("📍 $location", color = IgBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(6.dp))
                    Text("✕", color = MutedGray, fontSize = 12.sp)
                }
            }
        }

        // Bottom Audience Picker ("Share with friends >") & Share Pill Button
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.clickable { showAudienceSheet = true }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (audience == "close_friends") "⭐" else "👥", fontSize = 14.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (audience == "close_friends") "Share with Close Friends >" else "Share with friends >",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { onShare(body.trim(), location, gifUrl, audience) },
                enabled = canShare,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (canShare) IgBlue else Color(0xFF23253A),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF23253A),
                    disabledContentColor = MutedGray,
                ),
            ) {
                Text("Share", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }

    // Audience Bottom Sheet (screenshot 6 & 18)
    if (showAudienceSheet) {
        ModalBottomSheet(onDismissRequest = { showAudienceSheet = false }, containerColor = Color(0xFF1C1C1E)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Cancel", color = Color.White, modifier = Modifier.clickable { showAudienceSheet = false })
                    Text("Share with", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Text("Done", color = IgBlue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { showAudienceSheet = false })
                }
                Row(
                    Modifier.fillMaxWidth().clickable { audience = "friends" }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(PillBg), contentAlignment = Alignment.Center) { Text("👥", fontSize = 18.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Friends", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Followers you follow back", color = MutedGray, fontSize = 12.5.sp)
                    }
                    RadioButton(selected = audience == "friends", onClick = { audience = "friends" })
                }
                Row(
                    Modifier.fillMaxWidth().clickable { audience = "close_friends" }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF30D158)), contentAlignment = Alignment.Center) { Text("★", color = Color.White, fontSize = 18.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Close Friends", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Selected close friends", color = MutedGray, fontSize = 12.5.sp)
                    }
                    RadioButton(selected = audience == "close_friends", onClick = { audience = "close_friends" })
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Location Picker Bottom Sheet (screenshot 7 & 9)
    if (showLocationSheet) {
        ModalBottomSheet(onDismissRequest = { showLocationSheet = false }, containerColor = Color(0xFF141418)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Choose a location to tag", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (locBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = IgBlue)
                locError?.let { Text(it, color = Color(0xFFFF453A), fontSize = 12.5.sp) }
                nearby.forEach { b ->
                    Column(
                        Modifier.fillMaxWidth().clickable {
                            location = "${b.name}, ${b.city}"
                            showLocationSheet = false
                        }.padding(vertical = 8.dp)
                    ) {
                        Text("${b.name}, ${b.city}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                        Text("${"%.1f".format(b.km)} mi", color = MutedGray, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // GIF Picker Bottom Sheet for Note
    if (showGifSheet) {
        NoteGifSheet(
            onPick = { url -> gifUrl = url; showGifSheet = false },
            onDismiss = { showGifSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteGifSheet(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var gifs by remember { mutableStateOf<List<GifItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(query) {
        delay(350)
        loading = true
        runCatching { GiphyRepository.search(query.trim()) }.onSuccess { gifs = it }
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
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = IgBlue)
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().height(380.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(gifs, key = { it.id }) { g ->
                    AsyncImage(
                        model = g.preview,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.aspectRatio(1f).clip(RoundedCornerShape(8.dp)).clickable { onPick(g.full) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchPeopleOverlay(
    query: String,
    results: List<UserSuggestion>,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onOpenChat: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(painterResource(CoreR.drawable.ic_mut2_back), null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Row(
                modifier = Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp)).background(PillBg).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(CoreR.drawable.ic_mut2_search), null, tint = MutedGray, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("Search", color = MutedGray, fontSize = 15.sp)
                            inner()
                        }
                    },
                )
            }
        }
        Text("More suggestions", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(results, key = { it.id }) { u ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenChat(u.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarCircle(u.avatarUrl, 50.dp, u.username.firstOrNull()?.toString() ?: "U")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(u.fullName.ifBlank { u.username }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                        Text(u.username, color = MutedGray, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        color = if (danger) Color(0xFFFF453A) else Color.White,
        fontSize = 16.sp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
    )
}

@SuppressLint("MissingPermission")
private suspend fun currentLocation(context: Context): Location? = withContext(Dispatchers.IO) {
    runCatching { Tasks.await(LocationServices.getFusedLocationProviderClient(context).lastLocation) }.getOrNull()
}

@Composable
private fun IgSheetRow(label: String, iconRes: Int?, danger: Boolean = false, onClick: () -> Unit) {
    val tint = if (danger) Color(0xFFFF453A) else Color.White
    Row(
        Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Icon(painterResource(iconRes), null, tint = tint, modifier = Modifier.size(22.dp))
        } else {
            Spacer(Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(label, color = tint, fontSize = 16.sp)
    }
}

@Composable
private fun IgSheetDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF38383A))
}
