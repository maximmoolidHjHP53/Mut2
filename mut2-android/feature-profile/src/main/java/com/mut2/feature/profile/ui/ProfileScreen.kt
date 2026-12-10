package com.mut2.feature.profile.ui

import android.app.LocaleManager
import android.content.Intent
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import java.text.NumberFormat

private val PillSurface = Color(0xFF262626)
private val MutedText = Color(0xFFA8A8A8)
private val HairlineColor = Color(0xFF262626)
private val AccentBlue = Color(0xFF0095F6)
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

    if (settingsOpen) {
        SettingsScreen(
            username = state.username,
            onBack = { settingsOpen = false },
            onEditProfile = {
                settingsOpen = false
                editOpen = true
            },
            onSignOut = {
                settingsOpen = false
                viewModel.signOut()
            },
            modifier = modifier,
        )
    } else {
        InstagramProfileScreen(
            state = state,
            onCreateClick = onCreateClick,
            onOpenSettings = { settingsOpen = true },
            onEditProfileClick = { editOpen = true },
            modifier = modifier,
        )
    }

    if (editOpen) {
        EditProfileDialog(
            initialName = state.fullName,
            initialBio = state.bio,
            initialWebsite = state.website,
            onDismiss = { editOpen = false },
            onSave = { name, bio, website ->
                viewModel.updateProfile(name, bio, website)
                editOpen = false
            },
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

    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = false,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Username + Chevron on left; Create (+) & Settings Menu on top-right corner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.username.ifBlank { "mut2" },
                    color = Mut2TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    painter = painterResource(CoreR.drawable.ic_mut2_chevron_down),
                    contentDescription = null,
                    tint = Mut2TextPrimary,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(16.dp),
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onCreateClick) {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_mut2_plus),
                        contentDescription = stringResource(CoreR.string.tab_create),
                        tint = Mut2TextPrimary,
                        modifier = Modifier.size(25.dp),
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_mut2_more),
                        contentDescription = stringResource(CoreR.string.settings_title),
                        tint = Mut2TextPrimary,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                verticalArrangement = Arrangement.spacedBy(1.5.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                // Profile Header Block (Avatar + Posts / Followers / Following + Name + Bio + Buttons + Highlights + Tabs)
                item(span = { GridItemSpan(3) }) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileIdentityRow(state = state, onAddStoryClick = onCreateClick)
                        ProfileBioBlock(state = state)
                        ProfileActionButtonsRow(
                            onEditClick = onEditProfileClick,
                            onShareClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "@${state.username} on Mut2")
                                }
                                context.startActivity(Intent.createChooser(share, null))
                            },
                        )
                        HighlightsCircleRow(
                            highlights = state.highlights,
                            onNewHighlightClick = onCreateClick,
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)
                        ProfileGridTabRow(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                        )
                    }
                }

                val displayedPosts = if (selectedTab == 0) state.posts else emptyList()
                if (displayedPosts.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 56.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(CoreR.string.feed_empty),
                                color = MutedText,
                                fontSize = 14.sp,
                            )
                        }
                    }
                } else {
                    items(items = displayedPosts, key = { it.id }) { post ->
                        ProfileGridTile(post = post)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileIdentityRow(
    state: ProfileUiState,
    onAddStoryClick: () -> Unit,
) {
    val context = LocalContext.current
    val avatarRequest = remember(state.avatarUrl) {
        state.avatarUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(240, 240)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(88.dp)) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF22222B))
                    .border(1.dp, HairlineColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarRequest != null) {
                    AsyncImage(
                        model = avatarRequest,
                        contentDescription = stringResource(CoreR.string.tab_profile),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = (state.fullName.ifBlank { state.username })
                            .firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                        color = Mut2TextPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Blue "+" badge at bottom-end of profile circle
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Mut2Black)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(AccentBlue)
                    .clickable(onClick = onAddStoryClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_mut2_plus),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(20.dp))

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatColumn(count = state.postsCount, label = "Posts")
            StatColumn(count = state.followersCount, label = "Followers")
            StatColumn(count = state.followingCount, label = "Following")
        }
    }
}

@Composable
private fun StatColumn(count: Int, label: String) {
    val formatted = remember(count) { NumberFormat.getIntegerInstance().format(count) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = formatted,
            color = Mut2TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = Mut2TextPrimary,
            fontSize = 13.sp,
        )
    }
}


@Composable
private fun ProfileBioBlock(state: ProfileUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        if (state.fullName.isNotBlank()) {
            Text(
                text = state.fullName,
                color = Mut2TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (state.bio.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = state.bio,
                color = Mut2TextPrimary,
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
            )
        }
        if (state.website.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = state.website,
                color = Color(0xFFE0F1FF),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProfileActionButtonsRow(
    onEditClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProfilePillAction(
            label = "Edit profile",
            onClick = onEditClick,
            modifier = Modifier.weight(1f),
        )
        ProfilePillAction(
            label = "Share profile",
            onClick = onShareClick,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProfilePillAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(PillSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Mut2TextPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun HighlightsCircleRow(
    highlights: List<ProfileHighlightUi>,
    onNewHighlightClick: () -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(items = highlights, key = { it.id }) { item ->
            HighlightCircleItem(item = item)
        }
        item(key = "new_highlight") {
            Column(
                modifier = Modifier.width(68.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color(0xFF3A3A3C), CircleShape)
                        .clickable(onClick = onNewHighlightClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_mut2_plus),
                        contentDescription = null,
                        tint = Mut2TextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "New",
                    color = Mut2TextPrimary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun HighlightCircleItem(item: ProfileHighlightUi) {
    val context = LocalContext.current
    val ringBrush = remember {
        Brush.linearGradient(listOf(Mut2StoryRingStart, Mut2StoryRingMid, Mut2StoryRingEnd))
    }
    val coverRequest = remember(item.coverUrl) {
        item.coverUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(180, 180)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }

    Column(
        modifier = Modifier.width(68.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .border(1.5.dp, ringBrush, CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .background(Color(0xFF1C1C1E)),
            contentAlignment = Alignment.Center,
        ) {
            if (coverRequest != null) {
                AsyncImage(
                    model = coverRequest,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = item.title,
            color = Mut2TextPrimary,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ProfileGridTabRow(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
    ) {
        ProfileTabItem(
            iconRes = CoreR.drawable.ic_explore,
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            modifier = Modifier.weight(1f),
        )
        ProfileTabItem(
            iconRes = CoreR.drawable.ic_profile,
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProfileTabItem(
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (selected) Mut2TextPrimary else MutedText,
            modifier = Modifier
                .align(Alignment.Center)
                .size(22.dp),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(Mut2TextPrimary),
            )
        }
    }
}

@Composable
private fun ProfileGridTile(post: ProfileGridPostUi) {
    val context = LocalContext.current
    val request = remember(post.imageUrl) {
        post.imageUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(360, 360)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(Color(0xFF17171E)),
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    username: String,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var languageSheetOpen by remember { mutableStateOf(false) }

    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = false,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) {
                    Text(text = "←", color = Mut2TextPrimary, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(CoreR.string.settings_title),
                    color = Mut2TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "@$username",
                    color = MutedText,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )

                SettingsRowItem(
                    title = "Edit profile",
                    subtitle = "Name, bio, website",
                    onClick = onEditProfile,
                )
                SettingsRowItem(
                    title = stringResource(CoreR.string.language_title),
                    subtitle = "English, Español, العربية, Français, 日本語, Tagalog",
                    onClick = { languageSheetOpen = true },
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSignOut)
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                ) {
                    Text(
                        text = stringResource(CoreR.string.action_logout),
                        color = DangerRed,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (languageSheetOpen) {
        val locales = listOf(
            "en" to "English",
            "es" to "Español",
            "ar" to "العربية",
            "fr" to "Français",
            "ja" to "日本語",
            "tl" to "Tagalog",
        )
        ModalBottomSheet(
            onDismissRequest = { languageSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF1C1C1E),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                locales.forEach { (tag, label) ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    context.getSystemService(LocaleManager::class.java)
                                        ?.applicationLocales = LocaleList.forLanguageTags(tag)
                                }
                                languageSheetOpen = false
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) {
                        Text(text = label, color = Mut2TextPrimary, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
    ) {
        Text(
            text = title,
            color = Mut2TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = MutedText,
            fontSize = 12.5.sp,
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialBio: String,
    initialWebsite: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var bio by remember { mutableStateOf(initialBio) }
    var website by remember { mutableStateOf(initialWebsite) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = { Text("Edit profile", color = Mut2TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 150) bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                )
                OutlinedTextField(
                    value = website,
                    onValueChange = { website = it },
                    label = { Text("Website") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, bio, website) }) {
                Text("Save", color = AccentBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedText)
            }
        },
    )
}
