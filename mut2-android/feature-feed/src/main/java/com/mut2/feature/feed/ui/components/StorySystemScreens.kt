package com.mut2.feature.feed.ui.components

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class StorySlideUi(
    val id: String,
    val mediaUrl: String,
    val isVideo: Boolean,
    val ageLabel: String = "",
)

data class StoryAuthorGroupUi(
    val userId: String,
    val username: String,
    val avatarUrl: String?,
    val isSelf: Boolean = false,
    val slides: List<StorySlideUi> = emptyList(),
)

data class PickedStoryMedia(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val durationMs: Long,
)

data class StoryViewerItemUi(
    val userId: String,
    val username: String,
    val avatarUrl: String?,
    val liked: Boolean,
    val replyText: String?,
)

private fun storyPerms(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun loadStoryGallery(context: Context): List<PickedStoryMedia> {
    val list = ArrayList<PickedStoryMedia>()
    val col = MediaStore.Files.getContentUri("external")
    val proj = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Video.VideoColumns.DURATION,
    )
    val sel = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
    val args = arrayOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
    )
    context.contentResolver.query(col, proj, sel, args, "${MediaStore.Files.FileColumns.DATE_ADDED} DESC")?.use { c ->
        val idC = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
        val typeC = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
        val durC = c.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        while (c.moveToNext() && list.size < 350) {
            val id = c.getLong(idC)
            val isVid = c.getInt(typeC) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            val uri = ContentUris.withAppendedId(
                if (isVid) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                id,
            )
            val dur = if (isVid && durC >= 0) c.getLong(durC) else 0L
            if (!isVid || dur <= 60_000L) {
                list.add(PickedStoryMedia(id = id, uri = uri, isVideo = isVid, durationMs = dur))
            }
        }
    }
    return list
}

/** 1. Custom Story Media Picker */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryCustomMediaPickerSheet(
    onDismiss: () -> Unit,
    onMediaSelected: (PickedStoryMedia) -> Unit,
) {
    val context = LocalContext.current
    val perms = remember { storyPerms() }
    var granted by remember {
        mutableStateOf(perms.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED })
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = it.values.all { v -> v }
    }
    val items by produceState(emptyList<PickedStoryMedia>(), granted) {
        value = if (granted) withContext(Dispatchers.IO) { loadStoryGallery(context) } else emptyList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF121215),
        contentColor = Color.White,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Add to story",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "✕",
                    color = Color(0xFFA8A8A8),
                    fontSize = 18.sp,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp),
                )
            }
            Spacer(Modifier.height(10.dp))

            if (!granted) {
                Button(
                    onClick = { launcher.launch(perms) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0095F6)),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(stringResource(CoreR.string.cr_grant_access), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(24.dp))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth().height(480.dp),
                ) {
                    items(items, key = { "${it.isVideo}_${it.id}" }) { media ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(9f / 14f)
                                .background(Color(0xFF1D1D24))
                                .clickable { onMediaSelected(media) },
                        ) {
                            if (media.isVideo) {
                                val thumb by produceState<ImageBitmap?>(null, media.id) {
                                    value = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val b: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                context.contentResolver.loadThumbnail(media.uri, Size(260, 400), null)
                                            } else {
                                                @Suppress("DEPRECATION")
                                                MediaStore.Video.Thumbnails.getThumbnail(
                                                    context.contentResolver, media.id, MediaStore.Video.Thumbnails.MINI_KIND, null
                                                )
                                            }
                                            b?.asImageBitmap()
                                        }.getOrNull()
                                    }
                                }
                                thumb?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xAA000000))
                                        .padding(horizontal = 5.dp, vertical = 2.dp),
                                ) {
                                    val sec = (media.durationMs / 1000L).coerceAtLeast(1L)
                                    Text(String.format(Locale.US, "0:%02d", sec), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                AsyncImage(
                                    model = remember(media.uri) {
                                        ImageRequest.Builder(context).data(media.uri).size(260, 400).allowHardware(true).crossfade(false).build()
                                    },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 2. Full-Screen Story Editor */
@Composable
fun StoryEditorScreen(
    media: PickedStoryMedia,
    publishing: Boolean,
    selfUsername: String,
    selfAvatarUrl: String?,
    onClose: () -> Unit,
    onPublishStory: (PickedStoryMedia, String) -> Unit,
) {
    val context = LocalContext.current
    var overlayText by remember { mutableStateOf("") }
    var showTextField by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Mut2Black).statusBarsPadding().navigationBarsPadding()) {
        // Story Full-Screen Media Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 68.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF141418)),
            contentAlignment = Alignment.Center,
        ) {
            if (media.isVideo) {
                StoryVideoSurface(
                    source = media.uri,
                    paused = false,
                    onProgress = { _, _ -> },
                    onCompleted = {},
                    looping = true,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                AsyncImage(
                    model = remember(media.uri) {
                        ImageRequest.Builder(context).data(media.uri).size(1080, 1920).allowHardware(true).crossfade(false).build()
                    },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Top editor toolbar: Close + Aa text button
            Row(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0x88000000)).clickable(enabled = !publishing, onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = Color.White, fontSize = 18.sp)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color(0x88000000)).clickable { showTextField = !showTextField },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Aa", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Text sticker / caption editor
            if (showTextField || overlayText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    if (overlayText.isEmpty()) {
                        Text("Type story text...", color = Color(0xFFCCCCCC), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    BasicTextField(
                        value = overlayText,
                        onValueChange = { if (it.length <= 140) overlayText = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Bottom "Your story" publish bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                enabled = !publishing,
                onClick = { onPublishStory(media, overlayText.trim()) },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF262629), contentColor = Color.White),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                if (publishing) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Posting story...", fontWeight = FontWeight.Bold)
                } else {
                    if (!selfAvatarUrl.isNullOrBlank()) {
                        val model: Any = if (selfAvatarUrl.startsWith("/")) File(selfAvatarUrl) else selfAvatarUrl
                        AsyncImage(
                            model = model,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(24.dp).clip(CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "Your story (${selfUsername.ifBlank { "Share" }})",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** 3. Full-Screen Instagram Story Viewer (Top progress segments, Long-Press Pause, Tap Left/Right) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramStoryViewerScreen(
    groups: List<StoryAuthorGroupUi>,
    initialAuthorIndex: Int,
    likedStoryIds: Set<String> = emptySet(),
    viewersList: List<StoryViewerItemUi> = emptyList(),
    viewersLoading: Boolean = false,
    onStoryViewed: (storyId: String, isSelf: Boolean) -> Unit = { _, _ -> },
    onToggleStoryLike: (storyId: String, liked: Boolean) -> Unit = { _, _ -> },
    onSendStoryReply: (storyId: String, ownerId: String, text: String) -> Unit = { _, _, _ -> },
    onOpenViewers: (storyId: String) -> Unit = {},
    onAddMoreStory: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var groupIndex by remember(initialAuthorIndex) { mutableIntStateOf(initialAuthorIndex.coerceIn(0, (groups.size - 1).coerceAtLeast(0))) }
    var slideIndex by remember(groupIndex) { mutableIntStateOf(0) }
    var isPaused by remember { mutableStateOf(false) }
    var slideProgress by remember(groupIndex, slideIndex) { mutableFloatStateOf(0f) }
    var replyDraft by remember(groupIndex, slideIndex) { mutableStateOf("") }
    var viewersSheetOpen by remember { mutableStateOf(false) }

    val currentGroup = groups.getOrNull(groupIndex) ?: run { onClose(); return }
    val slides = currentGroup.slides
    val currentSlide = slides.getOrNull(slideIndex) ?: run { onClose(); return }
    val effectivePaused = isPaused || viewersSheetOpen || replyDraft.isNotEmpty()

    LaunchedEffect(currentSlide.id, currentGroup.isSelf) {
        onStoryViewed(currentSlide.id, currentGroup.isSelf)
    }

    fun goNext() {
        if (slideIndex + 1 < slides.size) {
            slideIndex++
            slideProgress = 0f
        } else if (groupIndex + 1 < groups.size) {
            groupIndex++
            slideIndex = 0
            slideProgress = 0f
        } else {
            onClose()
        }
    }

    fun goPrev() {
        if (slideIndex > 0) {
            slideIndex--
            slideProgress = 0f
        } else if (groupIndex > 0) {
            groupIndex--
            slideIndex = 0
            slideProgress = 0f
        } else {
            slideProgress = 0f
        }
    }

    // Smooth 60fps photo timer (5000ms); videos drive progress from MediaPlayer
    LaunchedEffect(groupIndex, slideIndex, currentSlide.id, currentSlide.isVideo) {
        if (currentSlide.isVideo) return@LaunchedEffect
        val totalMs = 5000L
        val tickMs = 16L
        var elapsed = 0L
        while (elapsed < totalMs) {
            delay(tickMs)
            if (!effectivePaused) {
                elapsed += tickMs
                slideProgress = (elapsed.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            }
        }
        goNext()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Mut2Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(groupIndex, slideIndex, slides.size) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.33f) goPrev() else goNext()
                    },
                )
            },
    ) {
        // Full-screen Story Media
        val mediaSource: Any = if (currentSlide.mediaUrl.startsWith("/")) File(currentSlide.mediaUrl) else currentSlide.mediaUrl
        if (currentSlide.isVideo) {
            StoryVideoSurface(
                source = mediaSource,
                paused = effectivePaused,
                looping = false,
                onProgress = { posMs, durMs ->
                    if (durMs > 0) {
                        slideProgress = (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
                    }
                },
                onCompleted = { goNext() },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = remember(mediaSource) {
                    ImageRequest.Builder(context).data(mediaSource).size(1080, 1920).allowHardware(true).crossfade(false).build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top Progress Lines + Author Header (hidden while long-press paused, just like Instagram)
        if (!effectivePaused) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent)))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                // Straight segmented progress bars matching exact number of slides & video length
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    slides.forEachIndexed { idx, _ ->
                        val fill = when {
                            idx < slideIndex -> 1f
                            idx == slideIndex -> slideProgress
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0x55FFFFFF)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fill)
                                    .background(Color.White),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val av = currentGroup.avatarUrl
                    val displayHandle = if (currentGroup.username.startsWith("@")) currentGroup.username else "@${currentGroup.username}"
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF262629))
                            .border(1.dp, Color(0x55FFFFFF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!av.isNullOrBlank()) {
                            val avModel: Any = if (av.startsWith("/")) File(av) else av
                            AsyncImage(
                                model = avModel,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text(
                                text = currentGroup.username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = displayHandle,
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (currentSlide.ageLabel.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(text = currentSlide.ageLabel, color = Color(0xFFCCCCCC), fontSize = 12.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    if (currentGroup.isSelf) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x66000000))
                                .clickable { onAddMoreStory() }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text("+ Add", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "✕",
                        color = Color.White,
                        fontSize = 18.sp,
                        modifier = Modifier.clickable(onClick = onClose).padding(6.dp),
                    )
                }
            }
        }

        // Bottom Instagram Story Bar (always visible unless long-press paused)
        if (!isPaused) {
            if (currentGroup.isSelf) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB000000))))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0x77000000))
                            .clickable {
                                viewersSheetOpen = true
                                onOpenViewers(currentSlide.id)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(text = "👁", fontSize = 15.sp)
                        Text(
                            text = if (viewersList.isNotEmpty()) "${viewersList.size} Viewers" else "Activity",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                val isLiked = currentSlide.id in likedStoryIds
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB000000))))
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, Color(0x99FFFFFF), RoundedCornerShape(22.dp))
                            .background(Color(0x55000000))
                            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = replyDraft,
                            onValueChange = { replyDraft = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.weight(1f),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (replyDraft.isEmpty()) {
                                        Text(
                                            text = "Send message",
                                            color = Color(0xFFE5E5EA),
                                            fontSize = 14.sp,
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                        )
                        if (replyDraft.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0095F6))
                                    .clickable {
                                        val msg = replyDraft.trim()
                                        if (msg.isNotEmpty()) {
                                            onSendStoryReply(currentSlide.id, currentGroup.userId, msg)
                                            replyDraft = ""
                                            Toast.makeText(context, "Reply sent", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(CoreR.drawable.ic_send),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Icon(
                        painter = painterResource(
                            if (isLiked) CoreR.drawable.ic_mut2_heart_filled else CoreR.drawable.ic_mut2_heart_outline
                        ),
                        contentDescription = null,
                        tint = if (isLiked) Color(0xFFFF3040) else Color.White,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable { onToggleStoryLike(currentSlide.id, !isLiked) },
                    )
                }
            }
        }

        if (viewersSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { viewersSheetOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color(0xFF1C1C1E),
                contentColor = Color.White,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 260.dp, max = 460.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "👁", fontSize = 16.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Viewers (${viewersList.size})",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF2C2C2E))
                    Spacer(Modifier.height(8.dp))

                    when {
                        viewersLoading -> {
                            Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                            }
                        }
                        viewersList.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                                Text(text = "No viewers yet", color = Color(0xFFA8A8A8), fontSize = 14.sp)
                            }
                        }
                        else -> {
                            viewersList.forEach { viewer ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF2C2C2E)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val av = viewer.avatarUrl
                                        if (!av.isNullOrBlank()) {
                                            val model: Any = if (av.startsWith("/")) File(av) else av
                                            AsyncImage(
                                                model = model,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(
                                                text = viewer.username.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@${viewer.username}",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (!viewer.replyText.isNullOrBlank()) {
                                            Text(
                                                text = "Replied: ${viewer.replyText}",
                                                color = Color(0xFFD1D1D6),
                                                fontSize = 12.5.sp,
                                            )
                                        }
                                    }
                                    if (viewer.liked) {
                                        Icon(
                                            painter = painterResource(CoreR.drawable.ic_mut2_heart_filled),
                                            contentDescription = null,
                                            tint = Color(0xFFFF3040),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryVideoSurface(
    source: Any,
    paused: Boolean,
    looping: Boolean,
    onProgress: (posMs: Int, durMs: Int) -> Unit,
    onCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var appActive by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                appActive = false
                runCatching { if (player?.isPlaying == true) player?.pause() }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                appActive = true
                if (!paused) runCatching { player?.start() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val effectivePaused = paused || !appActive

    LaunchedEffect(effectivePaused, player) {
        val mp = player ?: return@LaunchedEffect
        runCatching {
            if (effectivePaused && mp.isPlaying) mp.pause()
            else if (!effectivePaused && !mp.isPlaying) mp.start()
        }
    }

    LaunchedEffect(source, paused, player) {
        while (true) {
            delay(35L)
            val mp = player ?: continue
            if (!paused) {
                runCatching {
                    if (mp.isPlaying && mp.duration > 0) {
                        onProgress(mp.currentPosition, mp.duration)
                    }
                }
            }
        }
    }

    DisposableEffect(source) {
        onDispose {
            runCatching { player?.stop(); player?.release() }
            player = null
        }
    }

    key(source) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            val mp = MediaPlayer().also { player = it }
                            var prepared = false
                            runCatching {
                                when (source) {
                                    is Uri -> mp.setDataSource(ctx, source)
                                    is File -> mp.setDataSource(source.absolutePath)
                                    else -> {
                                        val s = source.toString()
                                        if (s.startsWith("http://") || s.startsWith("https://")) {
                                            mp.setDataSource(ctx, Uri.parse(s))
                                        } else {
                                            mp.setDataSource(s)
                                        }
                                    }
                                }
                                mp.setSurface(Surface(st))
                                mp.isLooping = looping
                                mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                    if (w > 0 && h > 0 && vw > 0 && vh > 0) {
                                        val vr = w.toFloat() / h.toFloat()
                                        val vidR = vw.toFloat() / vh.toFloat()
                                        val sx = if (vidR > vr) vidR / vr else 1f
                                        val sy = if (vidR > vr) 1f else vr / vidR
                                        setTransform(Matrix().apply { setScale(sx, sy, w / 2f, h / 2f) })
                                    }
                                }
                                mp.setOnPreparedListener { ready ->
                                    prepared = true
                                    ready.isLooping = looping
                                    if (!paused) ready.start()
                                }
                                mp.setOnErrorListener { _, _, _ -> true }
                                mp.setOnCompletionListener {
                                    if (prepared && !looping) onCompleted()
                                }
                                mp.prepareAsync()
                            }
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            runCatching { player?.stop(); player?.release() }
                            player = null
                            return true
                        }
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = modifier,
        )
    }
}
