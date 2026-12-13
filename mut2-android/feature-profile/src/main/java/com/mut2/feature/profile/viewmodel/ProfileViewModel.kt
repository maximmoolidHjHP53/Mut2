package com.mut2.feature.profile.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.core.network.MediaUrls
import com.mut2.core.ui.cache.Mut2StartupCache
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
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
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

@Serializable
private data class UserProfileRow(
    val id: String,
    val username: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val bio: String? = null,
    val website: String? = null,
    val pronouns: String? = null,
    @SerialName("profile_image_url") val profileImageUrl: String? = null,
    @SerialName("background_url") val backgroundUrl: String? = null,
    @SerialName("background_type") val backgroundType: String? = null,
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
private data class FollowEdgeCountRow(
    @SerialName("follower_id") val followerId: String,
    @SerialName("following_id") val followingId: String,
)

@Serializable
private data class HighlightRow(
    val id: String,
    val title: String? = null,
)

@Immutable data class ProfileHighlightUi(val id: String, val title: String, val coverUrl: String?)
@Immutable data class ProfileGridPostUi(val id: String, val imageUrl: String?, val isVideo: Boolean)

@Immutable
data class PublicUserProfileUi(
    val loading: Boolean = true,
    val userId: String = "",
    val username: String = "user",
    val fullName: String = "",
    val bio: String = "",
    val website: String = "",
    val pronouns: String = "",
    val avatarUrl: String? = null,
    val backgroundUrl: String? = null,
    val backgroundType: String? = null,
    val postsCount: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val posts: List<ProfileGridPostUi> = emptyList(),
)

@Immutable
data class ProfileUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val loggingOut: Boolean = false,
    val isOnline: Boolean = true,
    val userId: String = "",
    val username: String = "",
    val fullName: String = "",
    val bio: String = "",
    val website: String = "",
    val pronouns: String = "",
    val avatarUrl: String? = null,
    val backgroundUrl: String? = null,
    val backgroundType: String? = null,
    val postsCount: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val highlights: List<ProfileHighlightUi> = emptyList(),
    val posts: List<ProfileGridPostUi> = emptyList(),
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val supabase: SupabaseClient,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(
        ProfileUiState(
            userId = supabase.auth.currentUserOrNull()?.id.orEmpty(),
            username = Mut2StartupCache.getCachedUsername(context),
            avatarUrl = Mut2StartupCache.getCachedAvatarUrl(context),
            backgroundUrl = Mut2StartupCache.getCachedBackgroundUrl(context),
            backgroundType = Mut2StartupCache.getCachedBackgroundType(context),
        )
    )
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    private val _publicUser = MutableStateFlow(PublicUserProfileUi())
    val publicUser: StateFlow<PublicUserProfileUi> = _publicUser.asStateFlow()

    fun loadPublicUser(targetUserId: String) {
        viewModelScope.launch {
            _publicUser.value = PublicUserProfileUi(loading = true, userId = targetUserId)
            val profile = withContext(Dispatchers.IO) {
                runCatching {
                    supabase.from("profiles").select(
                        Columns.list("id", "username", "full_name", "bio", "website", "pronouns", "profile_image_url", "background_url", "background_type", "followers_count", "following_count", "posts_count")
                    ) { filter { eq("id", targetUserId) } }.decodeSingleOrNull<UserProfileRow>()
                }.getOrNull()
            }
            val userPosts = withContext(Dispatchers.IO) {
                runCatching {
                    supabase.from("posts").select(Columns.list("id", "image_url", "media_type")) {
                        filter { eq("user_id", targetUserId) }
                    }.decodeList<UserPostGridRow>()
                }.getOrDefault(emptyList())
            }
            val pubEdges = withContext(Dispatchers.IO) {
                runCatching {
                    supabase.from("followers").select(Columns.list("follower_id", "following_id")) {
                        filter {
                            or {
                                eq("follower_id", targetUserId)
                                eq("following_id", targetUserId)
                            }
                        }
                    }.decodeList<FollowEdgeCountRow>()
                }.getOrDefault(emptyList())
            }
            val pubFollowers = pubEdges.count { it.followingId == targetUserId }
            val pubFollowing = pubEdges.count { it.followerId == targetUserId }
            val mappedPosts = userPosts.map { row ->
                ProfileGridPostUi(row.id, MediaUrls.publicUrl(row.imageUrl, "posts"), row.mediaType == "video")
            }
            _publicUser.value = PublicUserProfileUi(
                loading = false,
                userId = targetUserId,
                username = profile?.username?.takeIf { it.isNotBlank() } ?: "user",
                fullName = profile?.fullName.orEmpty(),
                bio = profile?.bio.orEmpty(),
                website = profile?.website.orEmpty(),
                pronouns = profile?.pronouns.orEmpty(),
                avatarUrl = profile?.profileImageUrl?.takeUnless { Mut2StartupCache.isGooglePhoto(it) }?.let { MediaUrls.publicUrl(it, "avatars") },
                backgroundUrl = MediaUrls.publicUrl(profile?.backgroundUrl, "posts"),
                backgroundType = profile?.backgroundType,
                postsCount = maxOf(profile?.postsCount ?: 0, mappedPosts.size),
                followersCount = maxOf(pubFollowers, profile?.followersCount ?: 0),
                followingCount = maxOf(pubFollowing, profile?.followingCount ?: 0),
                posts = mappedPosts,
            )
        }
    }

    fun adjustPublicFollowersCount(delta: Int) {
        _publicUser.update { it.copy(followersCount = (it.followersCount + delta).coerceAtLeast(0)) }
    }

    init {
        viewModelScope.launch {
            supabase.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        val uid = status.session.user?.id.orEmpty()
                        Mut2StartupCache.setActiveUser(context, uid)
                        if (_state.value.userId.isNotBlank() && _state.value.userId != uid) {
                            _state.value = ProfileUiState(userId = uid)
                        }
                        refresh()
                    }
                    is SessionStatus.NotAuthenticated -> {
                        Mut2StartupCache.clear(context)
                        _state.value = ProfileUiState(loading = false)
                    }
                    else -> Unit
                }
            }
        }
        refresh()
    }

    fun refresh() {
        val currentUser = supabase.auth.currentUserOrNull() ?: run {
            android.widget.Toast.makeText(context, "DBG no session", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        val uid = currentUser.id
        Mut2StartupCache.setActiveUser(context, uid)
        if (_state.value.userId.isNotBlank() && _state.value.userId != uid) {
            _state.value = ProfileUiState(userId = uid)
        }
        val emailPrefix = currentUser.email?.substringBefore('@').orEmpty()

        setOnlineStatus(true)
        viewModelScope.launch {
            _state.update { it.copy(loading = true, userId = uid, isOnline = true) }
            try {
                val profile = withContext(Dispatchers.IO) {
                    runCatching {
                        supabase.from("profiles").select(
                            Columns.list("id", "username", "full_name", "bio", "website", "pronouns", "profile_image_url", "background_url", "background_type", "followers_count", "following_count", "posts_count")
                        ) { filter { eq("id", uid) } }.decodeSingleOrNull<UserProfileRow>()
                    }.getOrElse {
                        runCatching {
                            supabase.from("profiles").select(
                                Columns.list("id", "username", "full_name", "bio", "website", "profile_image_url", "followers_count", "following_count", "posts_count")
                            ) { filter { eq("id", uid) } }.decodeSingleOrNull<UserProfileRow>()
                        }.getOrNull()
                    }
                }

                val userPosts = withContext(Dispatchers.IO) {
                    runCatching {
                        supabase.from("posts").select(Columns.list("id", "image_url", "media_type")) {
                            filter { eq("user_id", uid) }
                            order("created_at", Order.DESCENDING)
                        }.decodeList<UserPostGridRow>()
                    }.getOrDefault(emptyList())
                }

                val followEdges = withContext(Dispatchers.IO) {
                    runCatching {
                        supabase.from("followers").select(Columns.list("follower_id", "following_id")) {
                            filter {
                                or {
                                    eq("follower_id", uid)
                                    eq("following_id", uid)
                                }
                            }
                        }.decodeList<FollowEdgeCountRow>()
                    }.getOrDefault(emptyList())
                }
                val liveFollowers = followEdges.count { it.followingId == uid }
                val liveFollowing = followEdges.count { it.followerId == uid }

                val userHighlights = withContext(Dispatchers.IO) {
                    runCatching {
                        supabase.from("highlights").select(Columns.list("id", "title")) {
                            filter { eq("user_id", uid) }
                        }.decodeList<HighlightRow>()
                    }.getOrDefault(emptyList())
                }

                val resolvedUsername = profile?.username?.takeIf { it.isNotBlank() } ?: emailPrefix
                val resolvedFullName = profile?.fullName.orEmpty()

                // Permanent cloud URL from Supabase profiles row (survives app updates & reinstalls)
                val rawSupabaseAvatar = profile?.profileImageUrl?.takeUnless { Mut2StartupCache.isGooglePhoto(it) }
                val resolvedAvatarUrl = MediaUrls.publicUrl(rawSupabaseAvatar, "avatars")
                    ?: Mut2StartupCache.getCachedAvatarUrl(context, uid)

                val resolvedBgUrl = MediaUrls.publicUrl(profile?.backgroundUrl, "posts")
                    ?: Mut2StartupCache.getCachedBackgroundUrl(context, uid)
                val resolvedBgType = profile?.backgroundType?.takeIf { it.isNotBlank() }
                    ?: Mut2StartupCache.getCachedBackgroundType(context, uid)

                Mut2StartupCache.saveProfileSnapshot(context, resolvedUsername, resolvedAvatarUrl, resolvedBgUrl, resolvedBgType, uid)

                val rawDbg = profile?.profileImageUrl ?: "null"
                val cacheDbg = resolvedAvatarUrl ?: "null"
                android.widget.Toast.makeText(
                    context,
                    "DBG profile=${profile != null} raw=$rawDbg cache=$cacheDbg uid=${uid.take(6)}",
                    android.widget.Toast.LENGTH_LONG,
                ).show()
                _state.update {
                    it.copy(
                        loading = false,
                        userId = uid,
                        username = resolvedUsername,
                        fullName = resolvedFullName,
                        bio = profile?.bio.orEmpty(),
                        website = profile?.website.orEmpty(),
                        pronouns = profile?.pronouns.orEmpty(),
                        avatarUrl = resolvedAvatarUrl,
                        backgroundUrl = resolvedBgUrl,
                        backgroundType = resolvedBgType,
                        postsCount = maxOf(userPosts.size, profile?.postsCount ?: 0),
                        followersCount = maxOf(liveFollowers, profile?.followersCount ?: 0),
                        followingCount = maxOf(liveFollowing, profile?.followingCount ?: 0),
                        highlights = userHighlights.map { h ->
                            ProfileHighlightUi(h.id, h.title?.takeIf { t -> t.isNotBlank() } ?: "Highlight", null)
                        },
                        posts = userPosts.map { row ->
                            ProfileGridPostUi(row.id, MediaUrls.publicUrl(row.imageUrl, "posts"), row.mediaType == "video")
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "DBG error ${e.javaClass.simpleName}: ${e.message?.take(120)}", android.widget.Toast.LENGTH_LONG).show()
                _state.update { it.copy(loading = false) }
            }
        }
    }

    fun saveFullProfile(
        fullName: String, username: String, bio: String, website: String, pronouns: String,
        newAvatarUri: Uri?, newBackgroundUri: Uri?, newBackgroundIsVideo: Boolean, onDone: () -> Unit,
    ) {
        val currentUser = supabase.auth.currentUserOrNull() ?: return
        val uid = currentUser.id
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            try {
                var remoteAvatarUrl: String? = _state.value.avatarUrl?.takeIf { it.startsWith("http") }
                var remoteBgUrl: String? = _state.value.backgroundUrl?.takeIf { it.startsWith("http") }
                var finalBgType = _state.value.backgroundType
                val stamp = System.currentTimeMillis()

                withContext(Dispatchers.IO) {
                    val cacheDir = File(context.cacheDir, "profile_media").apply { mkdirs() }

                    // 1. Upload avatar to Supabase Storage ("avatars/{uid}/avatar_<ts>.jpg") & cache locally
                    if (newAvatarUri != null) {
                        val bytes = encodeJpeg(newAvatarUri, 512, square = true)
                        val localFile = File(cacheDir, "avatar_$stamp.jpg").apply { writeBytes(bytes) }
                        Mut2StartupCache.saveLocalCachedMedia(context, localAvatarPath = localFile.absolutePath, uid = uid)

                        val storagePath = "$uid/avatar_$stamp.jpg"
                        supabase.storage.from("avatars").upload(storagePath, bytes) { upsert = true }
                        val base = MediaUrls.publicUrl(storagePath, "avatars")
                            ?: error("Failed to build avatar public URL")
                        remoteAvatarUrl = "$base?v=$stamp"
                        Mut2StartupCache.saveProfileSnapshot(context, username, remoteAvatarUrl, uid = uid)
                    }

                    // 2. Upload cover photo/video to Supabase Storage ("posts/{uid}/bg_<ts>.ext") & cache locally
                    if (newBackgroundUri != null) {
                        val ext = if (newBackgroundIsVideo) "mp4" else "jpg"
                        val bgType = if (newBackgroundIsVideo) "video" else "image"
                        val bytes = if (newBackgroundIsVideo) {
                            context.contentResolver.openInputStream(newBackgroundUri)?.use { it.readBytes() } ?: error("Read video failed")
                        } else {
                            encodeJpeg(newBackgroundUri, 1080, square = false)
                        }
                        val localBg = File(cacheDir, "bg_$stamp.$ext").apply { writeBytes(bytes) }
                        Mut2StartupCache.saveLocalCachedMedia(context, localBgPath = localBg.absolutePath, bgType = bgType, uid = uid)

                        val storagePath = "$uid/bg_$stamp.$ext"
                        supabase.storage.from("posts").upload(storagePath, bytes) { upsert = true }
                        val base = MediaUrls.publicUrl(storagePath, "posts")
                            ?: error("Failed to build background public URL")
                        remoteBgUrl = "$base?v=$stamp"
                        finalBgType = bgType
                        Mut2StartupCache.saveProfileSnapshot(context, username, remoteAvatarUrl, remoteBgUrl, bgType, uid)
                    }

                    // 3. Persist permanent public URLs and profile fields into public.profiles
                    val cleanUser = username.trim()
                    supabase.from("profiles").update({
                        set("full_name", fullName.trim())
                        if (cleanUser.isNotBlank()) {
                            set("username", cleanUser)
                            set("username_lower", cleanUser.lowercase())
                        }
                        set("bio", bio.trim())
                        set("website", website.trim())
                        if (remoteAvatarUrl != null) {
                            set("profile_image_url", remoteAvatarUrl)
                        }
                    }) { filter { eq("id", uid) } }

                    runCatching {
                        supabase.from("profiles").update({
                            set("pronouns", pronouns.trim())
                            if (remoteBgUrl != null) {
                                set("background_url", remoteBgUrl)
                                set("background_type", finalBgType)
                            }
                        }) { filter { eq("id", uid) } }
                    }
                }

                _state.update {
                    it.copy(
                        saving = false,
                        fullName = fullName.trim(),
                        username = username.trim().ifBlank { it.username },
                        bio = bio.trim(),
                        website = website.trim(),
                        pronouns = pronouns.trim(),
                        avatarUrl = remoteAvatarUrl ?: it.avatarUrl,
                        backgroundUrl = remoteBgUrl ?: it.backgroundUrl,
                        backgroundType = finalBgType,
                    )
                }
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private fun encodeJpeg(uri: Uri, maxPx: Int, square: Boolean): ByteArray {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val largest = maxOf(bounds.outWidth, bounds.outHeight, 1)
        var sample = 1
        while (largest / (sample * 2) >= maxPx) sample *= 2
        val src = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Cannot decode image")
        val bmp = if (square) {
            val side = minOf(src.width, src.height)
            val crop = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            if (side > maxPx) Bitmap.createScaledBitmap(crop, maxPx, maxPx, true) else crop
        } else src
        return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 86, it) }.toByteArray()
    }

    fun setOnlineStatus(online: Boolean) {
        val uid = supabase.auth.currentUserOrNull()?.id ?: _state.value.userId
        if (uid.isBlank()) return
        _state.update { it.copy(isOnline = online) }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                supabase.from("profiles").update({
                    set("is_online", online)
                }) { filter { eq("id", uid) } }
            }
        }
    }

    fun signOut(onComplete: () -> Unit = {}) {
        if (_state.value.loggingOut) return
        viewModelScope.launch {
            _state.update { it.copy(loggingOut = true, isOnline = false) }
            val uid = supabase.auth.currentUserOrNull()?.id ?: _state.value.userId
            withContext(Dispatchers.IO) {
                if (uid.isNotBlank()) {
                    runCatching {
                        supabase.from("profiles").update({
                            set("is_online", false)
                        }) { filter { eq("id", uid) } }
                    }
                }
            }
            com.mut2.core.network.AccountSession.logoutCurrent(supabase)
            Mut2StartupCache.clear(context)
            _state.value = ProfileUiState(loading = false, loggingOut = false, isOnline = false)
            onComplete()
        }
    }
}
