package com.mut2.app.messages.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.mut2.app.messages.data.InboxRow
import com.mut2.app.messages.data.UserSuggestion
import com.mut2.core.ui.R as CoreR
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PillBg = Color(0xFF262626)
private val MutedGray = Color(0xFFA8A8A8)
private val IgBlue = Color(0xFF0095F6)

@Composable
fun AvatarCircle(url: String?, size: Dp, fallbackLetter: String = "M") {
    val resolved = remember(url) { com.mut2.core.network.MediaUrls.publicUrl(url, "avatars") }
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

    var actionFor by remember { mutableStateOf<InboxRow?>(null) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }

    val visibleRows = remember(rows, unreadOnly) {
        if (unreadOnly) rows.filter { it.unread } else rows
    }
    val peerNotes = remember(rows) { rows.filter { !it.noteText.isNullOrBlank() } }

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
        // Instagram Top Bar: Back + @username v + Compose icon
        Row(
            Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(CoreR.drawable.ic_mut2_back), null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = me?.peerUsername?.takeIf { it.isNotBlank() } ?: stringResource(R.string.messages_title),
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
                Icon(painterResource(CoreR.drawable.ic_mut2_plus), null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }

        // Pill Search Bar ("Search")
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
            // Horizontal Notes Tray
            item(key = "notes_tray") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "me_note") {
                        NoteBubble(
                            label = stringResource(R.string.your_note),
                            avatar = me?.peerAvatarUrl,
                            fallback = me?.peerUsername?.firstOrNull()?.toString() ?: "Y",
                            note = myNote?.body,
                            location = myNote?.locationName,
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
                            isSelf = false,
                            onClick = { onOpen(p.peerId) },
                        )
                    }
                }
            }

            // Instagram Pill Filter Chips: Filters | Primary | Requests | General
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

            // Bottom "Accounts to follow" section matching screenshot 1 & 11
            if (suggestions.isNotEmpty()) {
                item(key = "suggestions_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Accounts to follow", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("See all", color = IgBlue, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { searching = true })
                    }
                }
                items(suggestions.take(5), key = { "sug_${it.id}" }) { user ->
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
        ModalBottomSheet(onDismissRequest = { actionFor = null }, containerColor = Color(0xFF1C1C1E)) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                if (row.status == "request" && row.requestedBy != vm.meId) {
                    ActionRow(stringResource(R.string.action_accept)) { vm.accept(row); actionFor = null }
                }
                ActionRow(stringResource(if (row.pinned) R.string.action_unpin else R.string.action_pin)) {
                    vm.setFlags(row, pinned = !row.pinned); actionFor = null
                }
                ActionRow(stringResource(if (row.muted) R.string.action_unmute else R.string.action_mute)) {
                    vm.setFlags(row, muted = !row.muted); actionFor = null
                }
                ActionRow(stringResource(R.string.action_unread)) {
                    vm.setFlags(row, unread = true); actionFor = null
                }
                ActionRow(stringResource(R.string.action_delete), danger = true) {
                    vm.setFlags(row, hidden = true); actionFor = null
                }
            }
        }
    }

    if (editingNote) {
        NoteEditorSheet(
            vm = vm,
            initialText = myNote?.body.orEmpty(),
            initialLocation = myNote?.locationName,
            onDismiss = { editingNote = false },
            onSave = { body, location ->
                vm.saveNote(body, location)
                editingNote = false
            },
        )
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
        Text(
            text = text,
            color = if (selected) Color.Black else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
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
                row.lastMessage?.takeIf { it.isNotBlank() } ?: "Sent",
                color = if (row.unread) Color.White else MutedGray,
                fontWeight = if (row.unread) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.unread) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(IgBlue))
        }
    }
}

@Composable
private fun NoteBubble(
    label: String,
    avatar: String?,
    fallback: String,
    note: String?,
    location: String?,
    isSelf: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier.width(84.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(84.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            AvatarCircle(avatar, 66.dp, fallback)
            val bubbleText = note?.takeIf { it.isNotBlank() } ?: if (isSelf) "Note..." else null
            if (bubbleText != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PillBg,
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    Text(
                        text = bubbleText,
                        color = if (note.isNullOrBlank()) MutedGray else Color.White,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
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
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search", color = MutedGray, fontSize = 15.sp)
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorSheet(
    vm: MessagesViewModel,
    initialText: String,
    initialLocation: String?,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var body by rememberSaveable { mutableStateOf(initialText) }
    var location by rememberSaveable { mutableStateOf(initialLocation) }
    var nearby by remember { mutableStateOf<List<Barangay>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun loadNearby() {
        busy = true; error = null
        val loc = currentLocation(context)
        if (loc == null) error = context.getString(R.string.location_unavailable)
        else runCatching { vm.nearbyBarangays(loc.latitude, loc.longitude) }.onSuccess { nearby = it }.onFailure { error = context.getString(R.string.location_unavailable) }
        busy = false
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { loadNearby() } else error = context.getString(R.string.location_denied)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF121212)) {
        Column(Modifier.fillMaxWidth().padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.note_title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Button(
                    onClick = { onSave(body.trim(), location) },
                    enabled = body.isNotBlank() || location != null,
                    colors = ButtonDefaults.buttonColors(containerColor = IgBlue),
                ) { Text(stringResource(R.string.share), color = Color.White, fontWeight = FontWeight.Bold) }
            }
            OutlinedTextField(
                value = body,
                onValueChange = { if (it.length <= 60) body = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.note_placeholder)) },
                supportingText = { Text("${body.length}/60", color = MutedGray) },
                modifier = Modifier.fillMaxWidth(),
            )
            val chosen = location
            if (chosen != null) {
                AssistChip(onClick = { location = null }, label = { Text("📍 $chosen ✕", color = IgBlue) })
            } else {
                TextButton(onClick = {
                    if (hasLocationPermission()) scope.launch { loadNearby() }
                    else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }) { Text(stringResource(R.string.add_location), color = IgBlue) }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = IgBlue)
            error?.let { Text(it, color = Color(0xFFFF453A), fontSize = 12.sp) }
            if (chosen == null && nearby.isNotEmpty()) {
                Text("Choose a location to tag", color = Color.White, fontWeight = FontWeight.SemiBold)
                nearby.forEach { b ->
                    Column(
                        Modifier.fillMaxWidth().clickable { location = "${b.name}, ${b.city}" }.padding(vertical = 8.dp)
                    ) {
                        Text("${b.name}, ${b.city}", color = Color.White, fontWeight = FontWeight.Medium)
                        Text("${"%.1f".format(b.km)} mi", color = MutedGray, fontSize = 12.sp)
                    }
                }
            }
            Text(stringResource(R.string.note_visible), color = MutedGray, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
        }
    }
}
