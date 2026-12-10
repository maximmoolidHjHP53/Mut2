@file:OptIn(ExperimentalMaterial3Api::class)

package com.mut2.feature.auth.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.mut2.feature.auth.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_PHOTOS = 500
private const val THUMBNAIL_PX = 240

private enum class MediaAlbum(val labelRes: Int, val bucketName: String?) {
    Recents(R.string.album_recents, null),
    Screenshots(R.string.album_screenshots, "Screenshots"),
    Camera(R.string.album_camera, "Camera"),
    Pictures(R.string.album_pictures, "Pictures"),
}

private data class MediaPhoto(val uri: Uri)

private fun mediaPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun hasMediaPermission(context: Context): Boolean =
    context.checkSelfPermission(mediaPermission()) == PackageManager.PERMISSION_GRANTED

/**
 * Reads MediaStore.Images on Dispatchers.IO, newest first, optionally limited to one
 * album bucket. Returns content URIs only, so no file paths are read.
 */
private fun queryPhotos(context: Context, album: MediaAlbum): List<MediaPhoto> {
    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val bucket = album.bucketName
    val selection = bucket?.let { "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = ?" }
    val args = bucket?.let { arrayOf(it) }
    val projection = arrayOf(MediaStore.Images.Media._ID)
    val sort = "${MediaStore.Images.Media.DATE_ADDED} DESC"

    val photos = ArrayList<MediaPhoto>()
    context.contentResolver.query(collection, projection, selection, args, sort)?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        while (cursor.moveToNext() && photos.size < MAX_PHOTOS) {
            photos += MediaPhoto(ContentUris.withAppendedId(collection, cursor.getLong(idColumn)))
        }
    }
    return photos
}

/**
 * Gallery picker for the profile photo. Album chips filter the grid, and thumbnails
 * are decoded at 240px by Coil so scrolling stays smooth.
 */
@Composable
fun Mut2MediaPickerSheet(
    onDismiss: () -> Unit,
    onPicked: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var granted by remember { mutableStateOf(hasMediaPermission(context)) }
    var album by remember { mutableStateOf(MediaAlbum.Recents) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { result -> granted = result }

    val photos by produceState(initialValue = emptyList<MediaPhoto>(), granted, album) {
        value = if (granted) {
            withContext(Dispatchers.IO) { queryPhotos(context, album) }
        } else {
            emptyList()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OnboardingBlack,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.media_title),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
            Spacer(Modifier.height(12.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MediaAlbum.values().toList()) { option ->
                    FilterChip(
                        selected = option == album,
                        onClick = { album = option },
                        label = { Text(stringResource(option.labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = OnboardingPill,
                            labelColor = Color.White,
                            selectedContainerColor = Color.White,
                            selectedLabelColor = Color.Black,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            when {
                !granted -> {
                    Text(
                        text = stringResource(R.string.media_permission_needed),
                        color = OnboardingMuted,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { permissionLauncher.launch(mediaPermission()) },
                        shape = OnboardingRadius,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black,
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text(stringResource(R.string.media_grant), fontWeight = FontWeight.SemiBold)
                    }
                }
                photos.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.media_empty),
                        color = OnboardingMuted,
                        fontSize = 14.sp,
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth().height(440.dp),
                    ) {
                        items(photos, key = { it.uri.toString() }) { photo ->
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(photo.uri)
                                    .size(THUMBNAIL_PX)
                                    .crossfade(false)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clickable { onPicked(photo.uri) },
                            )
                        }
                    }
                }
            }
        }
    }
}
