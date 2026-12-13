package com.mut2.feature.profile.ui

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import android.app.LocaleManager
import android.content.Intent
import android.os.Build
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.LocaleList
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2StoryRingEnd
import com.mut2.core.ui.theme.Mut2StoryRingMid
import com.mut2.core.ui.theme.Mut2StoryRingStart
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.feature.profile.viewmodel.ProfileGridPostUi
import com.mut2.feature.profile.viewmodel.ProfileHighlightUi
import com.mut2.feature.profile.viewmodel.ProfileUiState
import com.mut2.feature.profile.viewmodel.ProfileViewModel
import java.io.File
import java.text.NumberFormat

private val PillSurface = Color(0xFF262626)
private val MutedText = Color(0xFFA8A8A8)
private val HairlineColor = Color(0xFF262626)
private val DangerRed = Color(0xFFFF453A)

@Composable
fun ProfileRoute(
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var settingsOpen by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }

    when {
        editOpen -> EditProfileScreen(
            state = state,
            onBack = { editOpen = false },
            onSave = { name, user, bio, website, pronouns, avatarUri, bgUri, bgIsVideo ->
                viewModel.saveFullProfile(name, user, bio, website, pronouns, avatarUri, bgUri, bgIsVideo) {
                    editOpen = false
                }
            },
            modifier = modifier,
        )
        settingsOpen -> SettingsScreen(
            username = state.username,
            loggingOut = state.loggingOut,
            onBack = { settingsOpen = false },
            onEditProfile = { settingsOpen = false; editOpen = true },
            onSignOut = {
                viewModel.signOut {
                    settingsOpen = false
                }
            },
            modifier = modifier,
        )
        else -> InstagramProfileScreen(
            state = state,
            onCreateClick = onCreateClick,
            onOpenSettings = { settingsOpen = true },
            onEditProfileClick = { editOpen = true },
            modifier = modifier,
        )
    }
}

@Composable
fun InstagramProfileScreen(
    state: ProfileUiState,
    onCreateClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Mut2ScreenScaffold(modifier = modifier, background = Mut2Black, applyInnerPadding = false) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(state.username, color = Mut2TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(painterResource(CoreR.drawable.ic_mut2_chevron_down), null, tint = Mut2TextPrimary, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onCreateClick) { Icon(painterResource(CoreR.drawable.ic_mut2_plus), stringResource(CoreR.string.tab_create), tint = Mut2TextPrimary, modifier = Modifier.size(25.dp)) }
                IconButton(onClick = onOpenSettings) { Icon(painterResource(CoreR.drawable.ic_mut2_more), stringResource(CoreR.string.settings_title), tint = Mut2TextPrimary, modifier = Modifier.size(25.dp)) }
            }

            LazyVerticalGrid(columns = GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(1.5.dp), verticalArrangement = Arrangement.spacedBy(1.5.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
                item(span = { GridItemSpan(3) }) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        val bgModel: Any? = state.backgroundUrl?.let { if (it.startsWith("/")) File(it) else it }
                        if (bgModel != null) {
                            Box(modifier = Modifier.matchParentSize().clipToBounds()) {
                                if (state.backgroundType == "video") LoopingProfileBackgroundVideo(bgModel, Modifier.fillMaxSize())
                                else AsyncImage(
                                    model = remember(bgModel) { ImageRequest.Builder(context).data(bgModel).size(1080, 720).allowHardware(true).crossfade(false).build() },
                                    contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier.fillMaxSize().background(
                                        Brush.verticalGradient(
                                            0.0f to Color(0x44000000),
                                            0.55f to Color(0x77000000),
                                            0.88f to Color(0xDD000000),
                                            1.0f to Mut2Black,
                                        )
                                    )
                                )
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            ProfileIdentityRow(state = state)
                            ProfileBioBlock(state = state)
                            HighlightsCircleRow(highlights = state.highlights, onNewHighlightClick = onCreateClick)
                            ProfileActionButtonsRow(
                                onEditClick = onEditProfileClick,
                                onShareClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "@${state.username} on Mut2") }
                                    context.startActivity(Intent.createChooser(share, null))
                                },
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)
                            ProfileGridTabRow(selectedTab = selectedTab, onSelectTab = { selectedTab = it })
                        }
                    }
                }

                val displayedPosts = if (selectedTab == 0) state.posts else emptyList()
                if (displayedPosts.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(CoreR.string.feed_empty), color = MutedText, fontSize = 14.sp)
                        }
                    }
                } else {
                    items(displayedPosts, key = { it.id }) { post -> ProfileGridTile(post = post) }
                }
            }
        }
    }
}

@Composable
private fun ProfileIdentityRow(state: ProfileUiState) {
    val context = LocalContext.current
    val avatarModel: Any? = state.avatarUrl?.let { if (it.startsWith("/")) File(it) else it }
    val avatarRequest = remember(avatarModel) {
        avatarModel?.let { ImageRequest.Builder(context).data(it).size(240, 240).allowHardware(true).crossfade(false).build() }
    }

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(88.dp)) {
            Box(
                modifier = Modifier.size(86.dp).clip(CircleShape).background(Color(0xFF22222B)).border(1.5.dp, Color(0x55FFFFFF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarRequest != null) {
                    AsyncImage(model = avatarRequest, contentDescription = stringResource(CoreR.string.tab_profile), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text((state.fullName.ifBlank { state.username }).firstOrNull()?.uppercaseChar()?.toString() ?: "M", color = Mut2TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Mut2Black)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(if (state.isOnline) Color(0xFF30D158) else Color(0xFF8E8E93)),
            )
        }
        Spacer(Modifier.width(20.dp))
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            StatColumn(state.postsCount, "Posts")
            StatColumn(state.followersCount, "Followers")
            StatColumn(state.followingCount, "Following")
        }
    }
}

@Composable
private fun StatColumn(count: Int, label: String) {
    val formatted = remember(count) { NumberFormat.getIntegerInstance().format(count) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatted, color = Mut2TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Mut2TextPrimary, fontSize = 13.sp)
    }
}

@Composable
private fun ProfileBioBlock(state: ProfileUiState) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        if (state.fullName.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(state.fullName, color = Mut2TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (state.pronouns.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(state.pronouns, color = MutedText, fontSize = 12.5.sp)
                }
            }
        }
        if (state.bio.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(state.bio, color = Mut2TextPrimary, fontSize = 13.5.sp, lineHeight = 18.sp)
        }
        if (state.website.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(state.website, color = Color(0xFFE0F1FF), fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ProfileActionButtonsRow(onEditClick: () -> Unit, onShareClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProfilePillAction("Edit profile", onEditClick, Modifier.weight(1f))
        ProfilePillAction("Share profile", onShareClick, Modifier.weight(1f))
    }
}

@Composable
private fun ProfilePillAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.height(34.dp).clip(RoundedCornerShape(8.dp)).background(PillSurface).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = Mut2TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun HighlightsCircleRow(highlights: List<ProfileHighlightUi>, onNewHighlightClick: () -> Unit) {
    LazyRow(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp), contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(highlights, key = { it.id }) { HighlightCircleItem(it) }
        item(key = "new_highlight") {
            Column(modifier = Modifier.width(68.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(64.dp).clip(CircleShape).border(1.dp, Color(0xFF3A3A3C), CircleShape).clickable(onClick = onNewHighlightClick), contentAlignment = Alignment.Center) {
                    Icon(painterResource(CoreR.drawable.ic_mut2_plus), null, tint = Mut2TextPrimary, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.height(5.dp))
                Text("New", color = Mut2TextPrimary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HighlightCircleItem(item: ProfileHighlightUi) {
    val context = LocalContext.current
    val ringBrush = remember { Brush.linearGradient(listOf(Mut2StoryRingStart, Mut2StoryRingMid, Mut2StoryRingEnd)) }
    val coverRequest = remember(item.coverUrl) {
        item.coverUrl?.let { ImageRequest.Builder(context).data(it).size(180, 180).allowHardware(true).crossfade(false).build() }
    }
    Column(modifier = Modifier.width(68.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(64.dp).border(1.5.dp, ringBrush, CircleShape).padding(3.dp).clip(CircleShape).background(Color(0xFF1C1C1E)), contentAlignment = Alignment.Center) {
            if (coverRequest != null) AsyncImage(coverRequest, item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(5.dp))
        Text(item.title, color = Mut2TextPrimary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ProfileGridTabRow(selectedTab: Int, onSelectTab: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().height(44.dp)) {
        ProfileTabItem(CoreR.drawable.ic_explore, selectedTab == 0, { onSelectTab(0) }, Modifier.weight(1f))
        ProfileTabItem(CoreR.drawable.ic_profile, selectedTab == 1, { onSelectTab(1) }, Modifier.weight(1f))
    }
}

@Composable
private fun ProfileTabItem(iconRes: Int, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().clickable(onClick = onClick)) {
        Icon(painterResource(iconRes), null, tint = if (selected) Mut2TextPrimary else MutedText, modifier = Modifier.align(Alignment.Center).size(22.dp))
        if (selected) Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.5.dp).background(Mut2TextPrimary))
    }
}

@Composable
private fun ProfileGridTile(post: ProfileGridPostUi) {
    val context = LocalContext.current
    val url = post.imageUrl
    var loaded by remember(url) { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFF17171E))) {
        if (url != null && post.isVideo) {
            val thumb by produceState<ImageBitmap?>(null, url) {
                value = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "profile_grid_thumbs").apply { mkdirs() }
                    val diskFile = File(dir, "${url.hashCode()}.jpg")
                    if (diskFile.exists() && diskFile.length() > 0L) {
                        return@withContext BitmapFactory.decodeFile(diskFile.absolutePath)?.asImageBitmap()
                    }
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(url, HashMap())
                        val raw = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: retriever.frameAtTime ?: return@withContext null
                        val scaled = Bitmap.createScaledBitmap(raw, 360, 360, true)
                        runCatching { FileOutputStream(diskFile).use { scaled.compress(Bitmap.CompressFormat.JPEG, 80, it) } }
                        scaled.asImageBitmap()
                    } catch (_: Exception) {
                        null
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
            }
            if (thumb != null) {
                Image(bitmap = thumb!!, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(modifier = Modifier.fillMaxSize().blur(14.dp).background(Color(0xFF22222B)))
            }
        } else if (url != null) {
            val request = remember(url) {
                ImageRequest.Builder(context).data(url).size(360, 360).allowHardware(true).crossfade(160).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize().then(if (!loaded) Modifier.blur(14.dp) else Modifier),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    username: String,
    loggingOut: Boolean = false,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var languageSheetOpen by remember { mutableStateOf(false) }
    var confirmLogoutOpen by remember { mutableStateOf(false) }

    Mut2ScreenScaffold(modifier = modifier, background = Mut2Black, applyInnerPadding = false) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack, enabled = !loggingOut) { Text("←", color = Mut2TextPrimary, fontSize = 20.sp) }
                Spacer(Modifier.width(4.dp))
                Text(stringResource(CoreR.string.settings_title), color = Mut2TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("@$username", color = MutedText, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 8.dp))
                AccountSwitcherRows(onDone = onBack)
                SettingsRowItem("Edit profile", "Name, username, bio, background", onEditProfile)
                SettingsRowItem(stringResource(CoreR.string.language_title), "English, Español, العربية, Français, 日本語, Tagalog") { languageSheetOpen = true }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !loggingOut) { confirmLogoutOpen = true }
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                ) {
                    Text(stringResource(CoreR.string.action_logout), color = DangerRed, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (confirmLogoutOpen) {
        AlertDialog(
            onDismissRequest = { if (!loggingOut) confirmLogoutOpen = false },
            containerColor = Color(0xFF1C1C1E),
            shape = RoundedCornerShape(18.dp),
            title = {
                Text(
                    text = "Log out of @$username?",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to log out of your account?",
                    color = Color(0xFFD1D1D6),
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                Button(
                    enabled = !loggingOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DangerRed,
                        contentColor = Color.White,
                        disabledContainerColor = DangerRed.copy(alpha = 0.6f),
                    ),
                    onClick = { onSignOut() },
                ) {
                    if (loggingOut) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(stringResource(CoreR.string.action_logout), fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                if (!loggingOut) {
                    TextButton(onClick = { confirmLogoutOpen = false }) {
                        Text("Cancel", color = MutedText)
                    }
                }
            },
        )
    }

    if (languageSheetOpen) {
        val locales = listOf("en" to "English", "es" to "Español", "ar" to "العربية", "fr" to "Français", "ja" to "日本語", "tl" to "Tagalog")
        ModalBottomSheet(onDismissRequest = { languageSheetOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color(0xFF1C1C1E)) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                locales.forEach { (tag, label) ->
                    Box(modifier = Modifier.fillMaxWidth().clickable {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) context.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(tag)
                        languageSheetOpen = false
                    }.padding(horizontal = 20.dp, vertical = 14.dp)) { Text(label, color = Mut2TextPrimary, fontSize = 15.sp) }
                }
            }
        }
    }
}

@Composable
private fun SettingsRowItem(title: String, subtitle: String, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp)) {
        Text(title, color = Mut2TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = MutedText, fontSize = 12.5.sp)
    }
}


@Composable
private fun AccountSwitcherRows(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val active = com.mut2.core.network.SessionStore.activeId()
    val others = com.mut2.core.network.SessionStore.accounts().filter { it.uid != active }
    if (others.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text("Switch account", color = MutedText, fontSize = 12.5.sp)
    }
    others.forEach { acc ->
        SettingsRowItem("Switch to ${acc.label}", "Stays signed in on this phone") {
            scope.launch {
                if (com.mut2.core.network.AccountSession.switchTo(acc.uid)) onDone()
            }
        }
    }
    SettingsRowItem("Add account", "Sign in with another account") {
        scope.launch { com.mut2.core.network.AccountSession.addAccount() }
    }
}
