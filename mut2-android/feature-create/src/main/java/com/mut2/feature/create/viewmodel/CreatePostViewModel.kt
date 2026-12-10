package com.mut2.feature.create.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.core.network.StoragePaths
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.storage.storage
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@Immutable
data class PickedMediaItem(
    val id: Long,
    val uri: Uri,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
)

@Immutable
data class CreatePostUiState(
    val publishing: Boolean = false,
    val error: String? = null,
    val published: Boolean = false,
)

@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val supabase: SupabaseClient,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(CreatePostUiState())
    val state: StateFlow<CreatePostUiState> = _state.asStateFlow()

    fun publishPost(
        selectedItems: List<PickedMediaItem>,
        caption: String,
        onSuccess: () -> Unit,
    ) {
        if (selectedItems.isEmpty() || _state.value.publishing) return
        val uid = supabase.auth.currentUserOrNull()?.id ?: return

        viewModelScope.launch {
            _state.update { it.copy(publishing = true, error = null) }
            try {
                val primary = selectedItems.first()
                val isVideo = primary.isVideo
                val isPortrait = primary.height > primary.width

                val uploadedPaths = withContext(Dispatchers.IO) {
                    selectedItems.mapIndexed { index, item ->
                        val ext = if (item.isVideo) "mp4" else "jpg"
                        val fileName = "post_${System.currentTimeMillis()}_$index.$ext"
                        val storagePath = StoragePaths.post(uid, fileName)
                        val bytes = if (item.isVideo) {
                            context.contentResolver.openInputStream(item.uri)?.use { it.readBytes() }
                                ?: error("Unable to read video")
                        } else {
                            compressPhoto(item.uri)
                        }
                        supabase.storage.from("posts").upload(storagePath, bytes) { upsert = true }
                        storagePath
                    }
                }

                supabase.functions.invoke(
                    function = "create-post",
                    body = buildJsonObject {
                        put("caption", caption.trim())
                        put("image_url", uploadedPaths.first())
                        put("media_type", if (isVideo) "video" else "image")
                        put("is_portrait", isPortrait)
                    },
                    headers = Headers.build {
                        append(HttpHeaders.ContentType, "application/json")
                    }
                )

                _state.update { it.copy(publishing = false, published = true) }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(publishing = false, error = e.message ?: "Failed to share post") }
            }
        }
    }

    private fun compressPhoto(uri: Uri): ByteArray {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight, 1)
        var sample = 1
        while (maxDim / (sample * 2) >= 1080) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("Unable to decode photo")
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
        return out.toByteArray()
    }
}
