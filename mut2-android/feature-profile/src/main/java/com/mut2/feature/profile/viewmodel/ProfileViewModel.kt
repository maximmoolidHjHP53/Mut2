package com.mut2.feature.profile.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.core.network.MediaUrls
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable
private data class UserProfileRow(
    val id: String,
    val username: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val bio: String? = null,
    val website: String? = null,
    @SerialName("profile_image_url") val profileImageUrl: String? = null,
    @SerialName("followers_count") val followersCount: Int? = 0,
    @SerialName("following_count") val followingCount: Int? = 0,
    @SerialName("posts_count") val postsCount: Int? = 0,
)

@Serializable
private data class UserPostGridRow(
    val id: String,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
)

@Serializable
private data class HighlightRow(
    val id: String,
    val title: String? = null,
    @SerialName("cover_image_url") val coverImageUrl: String? = null,
)

@Immutable
data class ProfileHighlightUi(
    val id: String,
    val title: String,
    val coverUrl: String?,
)

@Immutable
data class ProfileGridPostUi(
    val id: String,
    val imageUrl: String?,
    val isVideo: Boolean,
)

@Immutable
data class ProfileUiState(
    val loading: Boolean = true,
    val username: String = "",
    val fullName: String = "",
    val bio: String = "",
    val website: String = "",
    val avatarUrl: String? = null,
    val postsCount: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val highlights: List<ProfileHighlightUi> = emptyList(),
    val posts: List<ProfileGridPostUi> = emptyList(),
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val supabase: SupabaseClient,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        val uid = supabase.auth.currentUserOrNull()?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            try {
                val (profile, posts, highlights) = withContext(Dispatchers.IO) {
                    val p = supabase.from("profiles")
                        .select { filter { eq("id", uid) } }
                        .decodeSingleOrNull<UserProfileRow>()

                    val userPosts = supabase.from("posts")
                        .select {
                            filter { eq("user_id", uid) }
                            order("created_at", Order.DESCENDING)
                        }
                        .decodeList<UserPostGridRow>()

                    val userHighlights = runCatching {
                        supabase.from("highlights")
                            .select { filter { eq("user_id", uid) } }
                            .decodeList<HighlightRow>()
                    }.getOrDefault(emptyList())

                    Triple(p, userPosts, userHighlights)
                }

                _state.update {
                    it.copy(
                        loading = false,
                        username = profile?.username.orEmpty(),
                        fullName = profile?.fullName.orEmpty(),
                        bio = profile?.bio.orEmpty(),
                        website = profile?.website.orEmpty(),
                        avatarUrl = MediaUrls.publicUrl(profile?.profileImageUrl, "avatars"),
                        postsCount = maxOf(profile?.postsCount ?: 0, posts.size),
                        followersCount = profile?.followersCount ?: 0,
                        followingCount = profile?.followingCount ?: 0,
                        highlights = highlights.map { h ->
                            ProfileHighlightUi(
                                id = h.id,
                                title = h.title?.takeIf { t -> t.isNotBlank() } ?: "Highlight",
                                coverUrl = MediaUrls.publicUrl(h.coverImageUrl, "stories"),
                            )
                        },
                        posts = posts.map { row ->
                            ProfileGridPostUi(
                                id = row.id,
                                imageUrl = MediaUrls.publicUrl(row.imageUrl, "posts"),
                                isVideo = row.mediaType == "video",
                            )
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    fun updateProfile(fullName: String, bio: String, website: String) {
        val uid = supabase.auth.currentUserOrNull()?.id ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    supabase.from("profiles").update({
                        set("full_name", fullName.trim())
                        set("bio", bio.trim())
                        set("website", website.trim())
                    }) {
                        filter { eq("id", uid) }
                    }
                }
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            runCatching { supabase.auth.signOut() }
        }
    }
}
