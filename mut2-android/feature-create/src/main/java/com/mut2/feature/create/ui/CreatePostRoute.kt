package com.mut2.feature.create.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2Scrim
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.feature.create.viewmodel.CreatePostViewModel
import com.mut2.feature.create.viewmodel.PickedMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private val ComposerSurface = Color(0xFF1C1C1E)
private val PillSurface = Color(0xFF262626)
private val HairlineColor = Color(0xFF2C2C2E)
private val MutedText = Color(0xFFA8A8A8)
private val AccentBlue = Color(0xFF0095F6)
private val DangerRed = Color(0xFFFF453A)

private const val MAX_PHOTOS = 10
private const val MAX_VIDEOS = 1
private const val MAX_CAPTION_CHARS = 2200

private object VideoThumbnailCache {
    private val cache = object : LruCache<String, ImageBitmap>(120) {}

    fun get(key: String): ImageBitmap? = cache.get(key)

    suspend fun load(context: Context, item: PickedMediaItem, sizePx: Int): ImageBitmap? {
        val key = "${item.id}_$sizePx"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(item.uri, Size(sizePx, sizePx), null)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver,
                        item.id,
                        MediaStore.Video.Thumbnails.MINI_KIND,
                        null,
                    )
                }
                bmp?.asImageBitmap()?.also { cache.put(key, it) }
            }.getOrNull()
        }
    }
}

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun hasAllMediaPermissions(context: Context): Boolean =
    requiredPermissions().all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

private fun loadDeviceMedia(context: Context): List<PickedMediaItem> {
    val items = ArrayList<PickedMediaItem>()
    val collection = MediaStore.Files.getContentUri("external")
    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Files.FileColumns.DATE_ADDED,
        MediaStore.Files.FileColumns.WIDTH,
        MediaStore.Files.FileColumns.HEIGHT,
        MediaStore.Video.VideoColumns.DURATION,
    )
    val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
    val args = arrayOf(
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
    )
    val sort = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"

    context.contentResolver.query(collection, projection, selection, args, sort)?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
        val typeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
        val wCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.WIDTH)
        val hCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.HEIGHT)
        val durCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)

        while (cursor.moveToNext() && items.size < 400) {
            val id = cursor.getLong(idCol)
            val mediaType = cursor.getInt(typeCol)
            val isVideo = mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            val contentUri = if (isVideo) {
                ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
            } else {
                ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            }
            val duration = if (isVideo && durCol >= 0) cursor.getLong(durCol) else 0L
            items.add(
                PickedMediaItem(
                    id = id,
                    uri = contentUri,
                    isVideo = isVideo,
                    durationMs = duration,
                    width = cursor.getInt(wCol),
                    height = cursor.getInt(hCol),
                )
            )
        }
    }
    return items
}

@Composable
fun CreatePostRoute(
    onClose: () -> Unit,
    onPostPublished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreatePostViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    var step by remember { mutableIntStateOf(0) }
    val selectedItems = remember { mutableStateListOf<PickedMediaItem>() }
    var caption by remember { mutableStateOf("") }

    if (step == 0) {
        InstagramCustomMediaPicker(
            selectedItems = selectedItems,
            onClose = onClose,
            onNext = {
                if (selectedItems.isNotEmpty()) step = 1
            },
            modifier = modifier,
        )
    } else {
        PostComposerScreen(
            selectedItems = selectedItems.toList(),
            caption = caption,
            onCaptionChange = { if (it.length <= MAX_CAPTION_CHARS) caption = it },
            publishing = state.publishing,
            error = state.error,
            onBackToPicker = { step = 0 },
            onShare = {
                viewModel.publishPost(
                    selectedItems = selectedItems.toList(),
                    caption = caption,
                    onSuccess = onPostPublished,
                )
            },
            modifier = modifier,
        )
    }
}

@Composable
private fun MediaVisual(
    item: PickedMediaItem,
    sizePx: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    if (item.isVideo) {
        val videoThumb by produceState<ImageBitmap?>(
            initialValue = VideoThumbnailCache.get("${item.id}_$sizePx"),
            item.id,
            sizePx,
        ) {
            value = VideoThumbnailCache.load(context, item, sizePx)
        }
        val bmp = videoThumb
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
        } else {
            Box(modifier = modifier.background(Color(0xFF1C1C24)))
        }
    } else {
        val req = remember(item.uri, sizePx) {
            ImageRequest.Builder(context)
                .data(item.uri)
                .size(sizePx, sizePx)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = req,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

@Composable
private fun InstagramVideoPreviewPlayer(
    uri: Uri,
    muted: Boolean,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<android.media.MediaPlayer?>(null) }

    DisposableEffect(muted, mediaPlayerRef) {
        val vol = if (muted) 0f else 1f
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
        onDispose {}
    }

    DisposableEffect(uri) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
            mediaPlayerRef = null
        }
    }

    Box(modifier = modifier.clickable(onClick = onToggleMute)) {
        key(uri) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewRef = this
                        setVideoURI(uri)
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            mp.isLooping = true
                            val vol = if (muted) 0f else 1f
                            mp.setVolume(vol, vol)
                            start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .size(30.dp)
                .clip(CircleShape)
                .background(Mut2Scrim)
                .clickable(onClick = onToggleMute),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    if (muted) CoreR.drawable.ic_mut2_mute else CoreR.drawable.ic_mut2_volume,
                ),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun InstagramCustomMediaPicker(
    selectedItems: MutableList<PickedMediaItem>,
    onClose: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(hasAllMediaPermissions(context)) }
    var multiSelectEnabled by remember { mutableStateOf(false) }
    var previewMuted by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasPermission = grants.values.all { it }
    }

    val mediaList by produceState(initialValue = emptyList<PickedMediaItem>(), hasPermission) {
        value = if (hasPermission) {
            withContext(Dispatchers.IO) { loadDeviceMedia(context) }
        } else {
            emptyList()
        }
    }

    val lockedToVideo: Boolean? = selectedItems.firstOrNull()?.isVideo
    val previewItem = selectedItems.lastOrNull() ?: mediaList.firstOrNull()

    val photoLimitMsg = stringResource(CoreR.string.cr_photo_limit)
    val videoLimitMsg = stringResource(CoreR.string.cr_video_limit)

    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = false,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Text(text = "✕", color = Mut2TextPrimary, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(CoreR.string.cr_new_post),
                    color = Mut2TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onNext,
                    enabled = selectedItems.isNotEmpty(),
                ) {
                    Text(
                        text = stringResource(CoreR.string.cr_next),
                        color = if (selectedItems.isNotEmpty()) AccentBlue else MutedText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (!hasPermission) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(CoreR.string.cr_permission_msg),
                            color = MutedText,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { permissionLauncher.launch(requiredPermissions()) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentBlue,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = stringResource(CoreR.string.cr_grant_access),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            } else {
                // Top Live Preview: Plays video in a loop when video is selected, or displays image
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.1f)
                        .background(Color(0xFF121216)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (previewItem != null) {
                        if (previewItem.isVideo) {
                            InstagramVideoPreviewPlayer(
                                uri = previewItem.uri,
                                muted = previewMuted,
                                onToggleMute = { previewMuted = !previewMuted },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            MediaVisual(
                                item = previewItem,
                                sizePx = 720,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(CoreR.string.cr_recents),
                        color = Mut2TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_mut2_chevron_down),
                        contentDescription = null,
                        tint = Mut2TextPrimary,
                        modifier = Modifier.padding(start = 4.dp).size(16.dp),
                    )
                    Spacer(modifier = Modifier.weight(1f))

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (multiSelectEnabled) AccentBlue else PillSurface)
                            .clickable {
                                multiSelectEnabled = !multiSelectEnabled
                                if (!multiSelectEnabled && selectedItems.size > 1) {
                                    val first = selectedItems.first()
                                    selectedItems.clear()
                                    selectedItems.add(first)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(CoreR.string.cr_select),
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(items = mediaList, key = { it.id }) { item ->
                        val selectedIndex = selectedItems.indexOfFirst { it.id == item.id }
                        val isSelected = selectedIndex >= 0
                        val isDisabled = when (lockedToVideo) {
                            null -> false
                            false -> item.isVideo || (!isSelected && selectedItems.size >= MAX_PHOTOS)
                            true -> !item.isVideo || (!isSelected && selectedItems.size >= MAX_VIDEOS)
                        }

                        MediaThumbnailCell(
                            item = item,
                            selectedIndex = selectedIndex,
                            showCircleBadge = multiSelectEnabled || isSelected,
                            disabled = isDisabled,
                            onClick = {
                                if (isDisabled) {
                                    val msg = if (lockedToVideo == false && !item.isVideo) photoLimitMsg else videoLimitMsg
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    return@MediaThumbnailCell
                                }
                                if (isSelected) {
                                    selectedItems.removeAt(selectedIndex)
                                } else {
                                    if (!multiSelectEnabled) {
                                        selectedItems.clear()
                                    }
                                    if (item.isVideo) {
                                        if (selectedItems.none { it.isVideo }) {
                                            selectedItems.add(item)
                                        }
                                    } else if (selectedItems.size < MAX_PHOTOS) {
                                        selectedItems.add(item)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaThumbnailCell(
    item: PickedMediaItem,
    selectedIndex: Int,
    showCircleBadge: Boolean,
    disabled: Boolean,
    onClick: () -> Unit,
) {
    val isSelected = selectedIndex >= 0

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .background(Color(0xFF17171E))
            .alpha(if (disabled) 0.32f else 1f)
            .clickable(enabled = !disabled, onClick = onClick),
    ) {
        MediaVisual(
            item = item,
            sizePx = 240,
            modifier = Modifier.fillMaxSize(),
        )

        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x44000000)),
            )
        }

        if (showCircleBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) AccentBlue else Color(0x66000000))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Text(
                        text = (selectedIndex + 1).toString(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (item.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x99000000))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = formatDuration(item.durationMs),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun PostComposerScreen(
    selectedItems: List<PickedMediaItem>,
    caption: String,
    onCaptionChange: (String) -> Unit,
    publishing: Boolean,
    error: String?,
    onBackToPicker: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Mut2ScreenScaffold(
        modifier = modifier,
        background = Mut2Black,
        applyInnerPadding = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBackToPicker, enabled = !publishing) {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_mut2_back),
                        contentDescription = null,
                        tint = Mut2TextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(CoreR.string.cr_new_post),
                    color = Mut2TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(ComposerSurface)
                        .border(1.dp, HairlineColor, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                    ) {
                        if (caption.isEmpty()) {
                            Text(
                                text = stringResource(CoreR.string.cr_caption_hint),
                                color = MutedText,
                                fontSize = 15.sp,
                            )
                        }
                        BasicTextField(
                            value = caption,
                            onValueChange = onCaptionChange,
                            enabled = !publishing,
                            textStyle = TextStyle(
                                color = Mut2TextPrimary,
                                fontSize = 15.sp,
                                lineHeight = 21.sp,
                            ),
                            cursorBrush = SolidColor(Mut2TextPrimary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(items = selectedItems, key = { it.id }) { media ->
                            Box(
                                modifier = Modifier
                                    .size(width = 112.dp, height = 140.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF121216)),
                            ) {
                                MediaVisual(
                                    item = media,
                                    sizePx = 360,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (media.isVideo) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xAA000000))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = formatDuration(media.durationMs),
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (error != null) {
                    Text(
                        text = error,
                        color = DangerRed,
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Button(
                onClick = onShare,
                enabled = !publishing,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentBlue,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(48.dp),
            ) {
                if (publishing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(CoreR.string.cr_sharing),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text(
                        text = stringResource(CoreR.string.cr_share),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
