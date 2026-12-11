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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.animateItem
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.mut2.app.messages.data.NoteRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AvatarCircle(url: String?, size: Dp) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape).background(Color(0xFF262626)),
    )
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
    var actionFor by remember { mutableStateOf<InboxRow?>(null) }
    var editingNote by rememberSaveable { mutableStateOf(false) }
    val tabLabels = listOf(R.string.msg_tab_primary, R.string.msg_tab_general, R.string.msg_tab_requests)
    val peerNotes = rows.filter { !it.noteText.isNullOrBlank() }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("←", color = Color.White, fontSize = 20.sp) }
            Text(
                stringResource(R.string.messages_title),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "me") {
                NoteBubble(
                    label = stringResource(R.string.your_note),
                    avatar = me?.peerAvatarUrl,
                    note = myNote?.body,
                    location = myNote?.locationName,
                    onClick = { editingNote = true },
                )
            }
            items(peerNotes, key = { it.id }) { p ->
                NoteBubble(
                    label = p.peerUsername,
                    avatar = p.peerAvatarUrl,
                    note = p.noteText,
                    location = p.noteLocation,
                    onClick = { onOpen(p.peerId) },
                )
            }
        }

        TabRow(selectedTabIndex = tab, containerColor = Color.Black, contentColor = Color.White) {
            tabLabels.forEachIndexed { i, label ->
                Tab(
                    selected = tab == i,
                    onClick = { vm.selectTab(i) },
                    text = { Text(stringResource(label)) },
                )
            }
        }

        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())

        if (rows.isEmpty() && !loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_conversations), color = Color(0xFF8E8E8E))
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(rows, key = { it.id }) { row ->
                    InboxItem(
                        row = row,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .combinedClickable(
                                onClick = { onOpen(row.peerId) },
                                onLongClick = { actionFor = row },
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }

    actionFor?.let { row ->
        ModalBottomSheet(onDismissRequest = { actionFor = null }, containerColor = Color(0xFF1C1C1C)) {
            Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                if (row.status == "request" && row.requestedBy != vm.meId) {
                    ActionRow(stringResource(R.string.action_accept)) {
                        vm.accept(row)
                        actionFor = null
                    }
                }
                ActionRow(stringResource(if (row.pinned) R.string.action_unpin else R.string.action_pin)) {
                    vm.setFlags(row, pinned = !row.pinned)
                    actionFor = null
                }
                ActionRow(stringResource(if (row.muted) R.string.action_unmute else R.string.action_mute)) {
                    vm.setFlags(row, muted = !row.muted)
                    actionFor = null
                }
                ActionRow(stringResource(R.string.action_unread)) {
                    vm.setFlags(row, unread = true)
                    actionFor = null
                }
                ActionRow(stringResource(R.string.action_delete), danger = true) {
                    vm.setFlags(row, hidden = true)
                    actionFor = null
                }
            }
        }
    }

    if (editingNote) {
        NoteEditorSheet(
            vm = vm,
            onDismiss = { editingNote = false },
            onSave = { body, location ->
                vm.saveNote(body, location)
                editingNote = false
            },
        )
    }
}

@Composable
private fun InboxItem(row: InboxRow, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        AvatarCircle(row.peerAvatarUrl, 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.peerUsername,
                color = Color.White,
                fontWeight = if (row.unread) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                row.lastMessage.orEmpty(),
                color = if (row.unread) Color.White else Color(0xFF8E8E8E),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.unread) Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF3797F0)))
    }
}

@Composable
private fun NoteBubble(label: String, avatar: String?, note: String?, location: String?, onClick: () -> Unit) {
    Column(
        Modifier.width(84.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(40.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            if (!note.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFF262626)) {
                    Text(
                        note,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
        AvatarCircle(avatar, 64.dp)
        Text(label, color = Color(0xFFA8A8A8), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!location.isNullOrBlank()) {
            Text("📍 $location", color = Color(0xFF3797F0), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ActionRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        color = if (danger) Color(0xFFFF6B6B) else Color.White,
        fontSize = 16.sp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
    )
}

@SuppressLint("MissingPermission")
private suspend fun currentLocation(context: Context): Location? = withContext(Dispatchers.IO) {
    runCatching {
        Tasks.await(LocationServices.getFusedLocationProviderClient(context).lastLocation)
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorSheet(
    vm: MessagesViewModel,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var body by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf<String?>(null) }
    var nearby by remember { mutableStateOf<List<Barangay>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun loadNearby() {
        busy = true
        error = null
        val loc = currentLocation(context)
        if (loc == null) {
            error = context.getString(R.string.location_unavailable)
        } else {
            runCatching { vm.nearbyBarangays(loc.latitude, loc.longitude) }
                .onSuccess { nearby = it }
                .onFailure { error = context.getString(R.string.location_unavailable) }
        }
        busy = false
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { loadNearby() } else error = context.getString(R.string.location_denied)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF121212)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp).animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.note_title), color = Color.White, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = body,
                onValueChange = { if (it.length <= 60) body = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.note_placeholder)) },
                supportingText = { Text("${body.length}/60") },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.location_rationale), color = Color(0xFF8E8E8E), fontSize = 12.sp)

            val chosen = location
            if (chosen != null) {
                AssistChip(onClick = { location = null }, label = { Text("📍 $chosen") })
            } else {
                TextButton(onClick = {
                    if (hasLocationPermission()) scope.launch { loadNearby() }
                    else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }) {
                    Text(stringResource(R.string.add_location))
                }
            }

            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = Color(0xFFFF6B6B), fontSize = 12.sp) }

            if (chosen == null && nearby.isNotEmpty()) {
                Text(stringResource(R.string.nearby_places), color = Color.White, fontWeight = FontWeight.SemiBold)
                nearby.forEach { b ->
                    Text(
                        "${b.name}, ${b.city}",
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth()
                            .clickable { location = "${b.name}, ${b.city}" }
                            .padding(vertical = 10.dp),
                    )
                }
            }

            Text(stringResource(R.string.note_visible), color = Color(0xFF8E8E8E), fontSize = 12.sp)
            Button(
                onClick = { onSave(body.trim(), location) },
                enabled = body.isNotBlank() || location != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.share))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
