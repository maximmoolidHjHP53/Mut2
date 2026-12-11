package com.mut2.feature.profile.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.core.network.MediaUrls
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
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
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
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
        viewModelScope.launch {
            supabase.auth.sessionStatus.collect { status ->
                if (status is SessionStatus.Authenticated) {
                    refresh()
                }
            }
        }
        refresh()
    }

    fun refresh() {
        val currentUser = supabase.auth.currentUserOrNull() ?: return
        val uid = currentUser.id
        val metaName = currentUser.userMetadata?.get("full_name")?.jsonPrimitive?.contentOrNull.orEmpty()
        val metaAvatar = currentUser.userMetadata?.get("avatar_url")?.jsonPrimitive?.contentOrNull
            ?: currentUser.userMetadata?.get("picture")?.jsonPrimitive?.contentOrNull
        val emailPrefix = currentUser.email?.substringBefore('@').orEmpty()

        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            try {
                val profile = withContext(Dispatchers.IO) {
                    runCatching {
                        supabase.from("profiles")
                            .select(
                                Columns.list(
                                    "id",
                                    "username",
                                    "full_name",
                                    "bio",
                                    "website",
                                    "profile_image_url",
                                    "followers_count",
                                    "following_count",
                                    "posts_count",
                                )
                            ) { filter { eq("id", uid) } }
                            .decodeSingleOrNull<UserProfileRow>()
                    }.getOrNull()
                }

                val userPosts = withContext(Dispatchers.IO) {
                    runCatching {
                        supabase.from("posts")
                            .select(Columns.list("id", "image_url", "media_type")) {
                                filter { eq("user_id", uid) }
                                order("created_at", Order.DESCENDING)
                            }
                            .decodeList<UserPostGridRow>()
                    }.getOrElse {
                        runCatching {
                            supabase.from("posts")
                                .select(Columns.list("id", "image_url", "media_type")) {
                                    filter { eq("user_id", uid) }
                                }
                                .decodeList<UserPostGridRow>()
                        }.getOrDefault(emptyList())
                    }
                }

                val userHighlights = withContext(Dispatchers.IO) {
                    runCatching {
                        supabase.from("highlights")
                            .select(Columns.list("id", "title", "cover_image_url")) {
                                filter { eq("user_id", uid) }
                            }
                            .decodeList<HighlightRow>()
                    }.getOrDefault(emptyList())
                }

                val resolvedUsername = profile?.username?.takeIf { it.isNotBlank() }
                    ?: emailPrefix
                val resolvedFullName = profile?.fullName?.takeIf { it.isNotBlank() }
                    ?: metaName
                val rawAvatar = profile?.profileImageUrl?.takeIf { it.isNotBlank() && !it.contains("googleusercontent.com") }
                    ?: profile?.profileImageUrl?.takeIf { it.isNotBlank() }
                    ?: metaAvatar
                val resolvedAvatarUrl = MediaUrls.publicUrl(rawAvatar, "avatars")

                _state.update {
                    it.copy(
                        loading = false,
                        username = resolvedUsername,
                        fullName = resolvedFullName,
                        bio = profile?.bio.orEmpty(),
                        website = profile?.website.orEmpty(),
                        avatarUrl = resolvedAvatarUrl,
                        postsCount = maxOf(profile?.postsCount ?: 0, userPosts.size),
                        followersCount = profile?.followersCount ?: 0,
                        followingCount = profile?.followingCount ?: 0,
                        highlights = userHighlights.map { h ->
                            ProfileHighlightUi(
                                id = h.id,
                                title = h.title?.takeIf { t -> t.isNotBlank() } ?: "Highlight",
                                coverUrl = MediaUrls.publicUrl(h.coverImageUrl, "stories"),
                            )
                        },
                        posts = userPosts.map { row ->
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
