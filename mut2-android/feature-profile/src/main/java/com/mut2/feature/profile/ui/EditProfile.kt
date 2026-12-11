package com.mut2.feature.profile.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.feature.profile.viewmodel.ProfileUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val CardBg = Color(0xFF161618)
private val LineColor = Color(0xFF262629)
private val Muted = Color(0xFF8E8E93)
private val Teal = Color(0xFF25F4EE)
private val BluePlus = Color(0xFF0095F6)

private enum class PickerMode { Avatar, Background }
private data class GalleryItem(val id: Long, val uri: Uri, val isVideo: Boolean, val durationMs: Long)

private fun galleryPerms(video: Boolean): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (video) arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        else arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    } else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun loadGallery(context: Context, includeVideo: Boolean): List<GalleryItem> {
    val out = ArrayList<GalleryItem>()
    val col = MediaStore.Files.getContentUri("external")
    val proj = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE, MediaStore.Video.VideoColumns.DURATION)
    val sel = if (includeVideo) "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
              else "${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
    val args = if (includeVideo) arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(), MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString())
               else arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString())
    context.contentResolver.query(col, proj, sel, args, "${MediaStore.Files.FileColumns.DATE_ADDED} DESC")?.use { c ->
        val idC = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
        val tC = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
        val dC = c.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        while (c.moveToNext() && out.size < 300) {
            val id = c.getLong(idC)
            val isVid = c.getInt(tC) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            val uri = ContentUris.withAppendedId(if (isVid) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            val dur = if (isVid && dC >= 0) c.getLong(dC) else 0L
            if (!isVid || dur <= 30_000L) out.add(GalleryItem(id, uri, isVid, dur))
        }
    }
    return out
}

@Composable
fun LoopingProfileBackgroundVideo(source: Any, modifier: Modifier = Modifier) {
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(source) { onDispose { runCatching { player?.stop(); player?.release() }; player = null } }
    key(source) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            val mp = MediaPlayer().also { player = it }
                            runCatching {
                                if (source is Uri) mp.setDataSource(ctx, source) else mp.setDataSource(source.toString())
                                mp.setSurface(Surface(st))
                                mp.isLooping = true
                                mp.setVolume(0f, 0f)
                                mp.setOnVideoSizeChangedListener { _, vw, vh -> applyCover(this@apply, w, h, vw, vh) }
                                mp.setOnPreparedListener { it.isLooping = true; it.setVolume(0f, 0f); it.start() }
                                mp.prepareAsync()
                            }
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                            val mp = player ?: return
                            if (mp.videoWidth > 0 && mp.videoHeight > 0) applyCover(this@apply, w, h, mp.videoWidth, mp.videoHeight)
                        }
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            runCatching { player?.stop(); player?.release() }; player = null; return true
                        }
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = modifier,
        )
    }
}

private fun applyCover(v: TextureView, vw: Int, vh: Int, vidW: Int, vidH: Int) {
    if (vw <= 0 || vh <= 0 || vidW <= 0 || vidH <= 0) return
    val vr = vw.toFloat() / vh.toFloat()
    val vidR = vidW.toFloat() / vidH.toFloat()
    val sx = if (vidR > vr) vidR / vr else 1f
    val sy = if (vidR > vr) 1f else vr / vidR
    v.setTransform(Matrix().apply { setScale(sx, sy, vw / 2f, vh / 2f) })
}

@Composable
fun EditProfileScreen(
    state: ProfileUiState,
    onBack: () -> Unit,
    onSave: (String, String, String, String, String, Uri?, Uri?, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var fullName by remember(state.fullName) { mutableStateOf(state.fullName) }
    var username by remember(state.username) { mutableStateOf(state.username) }
    var bio by remember(state.bio) { mutableStateOf(state.bio) }
    var website by remember(state.website) { mutableStateOf(state.website) }
    var pronouns by remember(state.pronouns) { mutableStateOf(state.pronouns) }
    var pickedAvatar by remember { mutableStateOf<Uri?>(null) }
    var pickedBg by remember { mutableStateOf<Uri?>(null) }
    var pickedBgVideo by remember { mutableStateOf(state.backgroundType == "video") }
    var pickerMode by remember { mutableStateOf<PickerMode?>(null) }

    val avatarModel: Any? = pickedAvatar ?: state.avatarUrl?.let { if (it.startsWith("/")) File(it) else it }
    val bgModel: Any? = pickedBg ?: state.backgroundUrl?.let { if (it.startsWith("/")) File(it) else it }
    val bgIsVideo = if (pickedBg != null) pickedBgVideo else (state.backgroundType == "video")

    Mut2ScreenScaffold(modifier = modifier, background = Mut2Black, applyInnerPadding = false) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val coverHeight = (maxWidth * 0.50f).coerceIn(185.dp, 260.dp)
        Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
            Box(modifier = Modifier.fillMaxWidth().height(coverHeight).background(Color(0xFF15151C))) {
                if (bgModel != null) {
                    if (bgIsVideo) LoopingProfileBackgroundVideo(bgModel, Modifier.fillMaxSize())
                    else AsyncImage(
                        model = remember(bgModel) { ImageRequest.Builder(context).data(bgModel).size(900, 450).allowHardware(true).crossfade(false).build() },
                        contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0x33000000), Color(0xEE000000)))))
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0x88000000)).clickable(enabled = !state.saving, onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(CoreR.drawable.ic_mut2_back), null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x88000000))
                            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(18.dp))
                            .clickable(enabled = !state.saving) { pickerMode = PickerMode.Background }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) { Text("Change background", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(enabled = !state.saving, onClick = { onSave(fullName, username, bio, website, pronouns, pickedAvatar, pickedBg, pickedBgVideo) }) {
                        if (state.saving) CircularProgressIndicator(color = Teal, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        else Text("Save", color = Teal, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(96.dp).clickable(enabled = !state.saving) { pickerMode = PickerMode.Avatar }) {
                    Box(modifier = Modifier.size(94.dp).clip(CircleShape).background(Color(0xFF22222B)).border(2.dp, Mut2Black, CircleShape), contentAlignment = Alignment.Center) {
                        if (avatarModel != null) {
                            AsyncImage(
                                model = remember(avatarModel) { ImageRequest.Builder(context).data(avatarModel).size(260, 260).allowHardware(true).crossfade(false).build() },
                                contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Text((fullName.ifBlank { username }).firstOrNull()?.uppercaseChar()?.toString() ?: "M", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        modifier = Modifier.align(Alignment.BottomEnd).size(28.dp).clip(CircleShape).background(Mut2Black).padding(2.dp).clip(CircleShape).background(BluePlus),
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(CoreR.drawable.ic_mut2_plus), null, tint = Color.White, modifier = Modifier.size(15.dp)) }
                }
                Spacer(Modifier.height(10.dp))
                Text("Change photo", color = Teal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(enabled = !state.saving) { pickerMode = PickerMode.Avatar })
            }

            Spacer(Modifier.height(18.dp))
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(14.dp)).background(CardBg)) {
                FieldRow("Name", fullName, "Add your name") { fullName = it }
                HorizontalDivider(thickness = 0.5.dp, color = LineColor, modifier = Modifier.padding(horizontal = 14.dp))
                FieldRow("Username", username, "username") { username = it }
                HorizontalDivider(thickness = 0.5.dp, color = LineColor, modifier = Modifier.padding(horizontal = 14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("link", "mut2.app/@${username.trim()}"))
                        Toast.makeText(context, "Profile link copied!", Toast.LENGTH_SHORT).show()
                    }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.width(96.dp))
                    Text("mut2.app/@${username.ifBlank { "user" }}", color = Muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("Copy", color = Teal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Basic info", color = Muted, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(14.dp)).background(CardBg)) {
                FieldRow("Bio", bio, "Add a bio", singleLine = false) { if (it.length <= 150) bio = it }
                HorizontalDivider(thickness = 0.5.dp, color = LineColor, modifier = Modifier.padding(horizontal = 14.dp))
                FieldRow("Website", website, "Add a link") { website = it }
                HorizontalDivider(thickness = 0.5.dp, color = LineColor, modifier = Modifier.padding(horizontal = 14.dp))
                FieldRow("Pronoun", pronouns, "Add pronouns") { pronouns = it }
            }
            Spacer(Modifier.height(32.dp))
        }
        }
    }

    pickerMode?.let { mode ->
        CustomMediaPickerSheet(
            includeVideo = mode == PickerMode.Background,
            title = if (mode == PickerMode.Avatar) "Select profile photo" else "Select photo or short video (≤30s)",
            onDismiss = { pickerMode = null },
            onPicked = { item ->
                if (mode == PickerMode.Avatar) pickedAvatar = item.uri
                else { pickedBg = item.uri; pickedBgVideo = item.isVideo }
                pickerMode = null
            },
        )
    }
}

@Composable
private fun FieldRow(label: String, value: String, placeholder: String, singleLine: Boolean = true, onValueChange: (String) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top) {
        Text(label, color = Mut2TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(96.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 14.5.sp)
            BasicTextField(
                value = value, onValueChange = onValueChange, singleLine = singleLine,
                textStyle = TextStyle(color = Mut2TextPrimary, fontSize = 14.5.sp, lineHeight = 20.sp),
                cursorBrush = SolidColor(Teal), modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomMediaPickerSheet(includeVideo: Boolean, title: String, onDismiss: () -> Unit, onPicked: (GalleryItem) -> Unit) {
    val context = LocalContext.current
    val perms = remember(includeVideo) { galleryPerms(includeVideo) }
    var granted by remember { mutableStateOf(perms.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted = it.values.all { v -> v } }
    val items by produceState(emptyList<GalleryItem>(), granted, includeVideo) {
        value = if (granted) withContext(Dispatchers.IO) { loadGallery(context, includeVideo) } else emptyList()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color(0xFF141416)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            if (!granted) {
                Button(onClick = { launcher.launch(perms) }, colors = ButtonDefaults.buttonColors(containerColor = BluePlus), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                    Text(stringResource(CoreR.string.cr_grant_access), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(20.dp))
            } else {
                LazyVerticalGrid(columns = GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth().height(430.dp)) {
                    items(items, key = { "${it.isVideo}_${it.id}" }) { media ->
                        Box(modifier = Modifier.aspectRatio(1f).background(Color(0xFF1E1E24)).clickable { onPicked(media) }) {
                            if (media.isVideo) {
                                val thumb by produceState<ImageBitmap?>(null, media.id) {
                                    value = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val b: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) context.contentResolver.loadThumbnail(media.uri, Size(240, 240), null)
                                            else @Suppress("DEPRECATION") MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, media.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                                            b?.asImageBitmap()
                                        }.getOrNull()
                                    }
                                }
                                thumb?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xAA000000)).padding(horizontal = 5.dp, vertical = 2.dp)) {
                                    Text(String.format(Locale.US, "0:%02d", (media.durationMs / 1000L).coerceAtLeast(1L)), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                AsyncImage(
                                    model = remember(media.uri) { ImageRequest.Builder(context).data(media.uri).size(240, 240).allowHardware(true).crossfade(false).build() },
                                    contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
