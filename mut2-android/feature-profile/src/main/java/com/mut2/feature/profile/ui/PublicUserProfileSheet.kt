package com.mut2.feature.profile.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.core.network.MediaUrls
import com.mut2.core.ui.R as CoreR
import com.mut2.core.ui.cache.Mut2StartupCache
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.feature.profile.viewmodel.ProfileGridPostUi
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat

@Serializable
private data class PublicProfileRow(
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
private data class PublicPostGridRow(
    val id: String,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
)

@Composable
fun PublicUserProfileScreen(
    targetUserId: String,
    supabase: SupabaseClient,
    isFollowing: Boolean,
    isFollowerOfMe: Boolean,
    onToggleFollow: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var loading by remember(targetUserId) { mutableStateOf(true) }
    var profile by remember(targetUserId) { mutableStateOf<PublicProfileRow?>(null) }
    var posts by remember(targetUserId) { mutableStateOf<List<ProfileGridPostUi>>(emptyList()) }
    var localFollowersCount by remember(targetUserId) { mutableIntStateOf(0) }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(targetUserId) {
        loading = true
        withContext(Dispatchers.IO) {
            val p = runCatching {
                supabase.from("profiles").select(
                    Columns.list("id", "username", "full_name", "bio", "website", "pronouns", "profile_image_url", "background_url", "background_type", "followers_count", "following_count", "posts_count")
                ) { filter { eq("id", targetUserId) } }.decodeSingleOrNull<PublicProfileRow>()
            }.getOrNull()

            val userPosts = runCatching {
                supabase.from("posts").select(Columns.list("id", "image_url", "media_type")) {
                    filter { eq("user_id", targetUserId) }
                    order("created_at", Order.DESCENDING)
                }.decodeList<PublicPostGridRow>()
            }.getOrElse {
                runCatching {
                    supabase.from("posts").select(Columns.list("id", "image_url", "media_type")) {
                        filter { eq("user_id", targetUserId) }
                    }.decodeList<PublicPostGridRow>()
                }.getOrDefault(emptyList())
            }

            profile = p
            localFollowersCount = p?.followersCount ?: 0
            posts = userPosts.map { row ->
                ProfileGridPostUi(
                    id = row.id,
                    imageUrl = MediaUrls.publicUrl(row.imageUrl, "posts"),
                    isVideo = row.mediaType == "video",
                )
            }
        }
        loading = false
    }

    val username = profile?.username?.takeIf { it.isNotBlank() } ?: "user"
    val fullName = profile?.fullName.orEmpty()
    val bio = profile?.bio.orEmpty()
    val website = profile?.website.orEmpty()
    val pronouns = profile?.pronouns.orEmpty()
    val avatarUrl = profile?.profileImageUrl?.takeUnless { Mut2StartupCache.isGooglePhoto(it) }?.let { MediaUrls.publicUrl(it, "avatars") }
    val bgUrl = MediaUrls.publicUrl(profile?.backgroundUrl, "posts")
    val bgType = profile?.backgroundType
    val postsCount = maxOf(profile?.postsCount ?: 0, posts.size)
    val followingCount = profile?.followingCount ?: 0

    Mut2ScreenScaffold(modifier = modifier, background = Mut2Black, applyInnerPadding = false) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(CoreR.drawable.ic_mut2_back), null, tint = Mut2TextPrimary, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = username,
                    color = Mut2TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (loading && profile == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Mut2TextPrimary, strokeWidth = 2.dp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    item(span = { GridItemSpan(3) }) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (bgUrl != null) {
                                Box(modifier = Modifier.matchParentSize().clipToBounds()) {
                                    if (bgType == "video") {
                                        LoopingProfileBackgroundVideo(bgUrl, Modifier.fillMaxSize())
                                    } else {
                                        AsyncImage(
                                            model = remember(bgUrl) { ImageRequest.Builder(context).data(bgUrl).size(1080, 720).allowHardware(true).crossfade(false).build() },
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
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
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier.size(86.dp).clip(CircleShape).background(Color(0xFF22222B)).border(1.5.dp, Color(0x55FFFFFF), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (avatarUrl != null) {
                                            AsyncImage(
                                                model = remember(avatarUrl) { ImageRequest.Builder(context).data(avatarUrl).size(240, 240).allowHardware(true).crossfade(false).build() },
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(
                                                text = (fullName.ifBlank { username }).firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                                color = Mut2TextPrimary,
                                                fontSize = 30.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(20.dp))
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PublicStatCol(postsCount, "Posts")
                                        PublicStatCol(localFollowersCount, "Followers")
                                        PublicStatCol(followingCount, "Following")
                                    }
                                }

                                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    if (fullName.isNotBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(fullName, color = Mut2TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            if (pronouns.isNotBlank()) {
                                                Spacer(Modifier.width(6.dp))
                                                Text(pronouns, color = Color(0xFFA8A8A8), fontSize = 12.5.sp)
                                            }
                                        }
                                    }
                                    if (bio.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(bio, color = Mut2TextPrimary, fontSize = 13.5.sp, lineHeight = 18.sp)
                                    }
                                    if (website.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(website, color = Color(0xFFE0F1FF), fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                // Follow / Follow back / Following button synced with Supabase followers & triggers
                                val btnLabel = when {
                                    isFollowing -> "Following"
                                    isFollowerOfMe -> "Follow back"
                                    else -> "Follow"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isFollowing) Color(0xFF262626) else Color(0xFF0095F6))
                                            .clickable {
                                                val next = !isFollowing
                                                localFollowersCount = (localFollowersCount + if (next) 1 else -1).coerceAtLeast(0)
                                                onToggleFollow(next)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(btnLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF262626))
                                Row(modifier = Modifier.fillMaxWidth().height(44.dp)) {
                                    Box(modifier = Modifier.weight(1f).fillMaxSize().clickable { selectedTab = 0 }) {
                                        Icon(painterResource(CoreR.drawable.ic_explore), null, tint = if (selectedTab == 0) Mut2TextPrimary else Color(0xFFA8A8A8), modifier = Modifier.align(Alignment.Center).size(22.dp))
                                        if (selectedTab == 0) Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.5.dp).background(Mut2TextPrimary))
                                    }
                                    Box(modifier = Modifier.weight(1f).fillMaxSize().clickable { selectedTab = 1 }) {
                                        Icon(painterResource(CoreR.drawable.ic_profile), null, tint = if (selectedTab == 1) Mut2TextPrimary else Color(0xFFA8A8A8), modifier = Modifier.align(Alignment.Center).size(22.dp))
                                        if (selectedTab == 1) Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.5.dp).background(Mut2TextPrimary))
                                    }
                                }
                            }
                        }
                    }

                    val displayed = if (selectedTab == 0) posts else emptyList()
                    if (displayed.isEmpty()) {
                        item(span = { GridItemSpan(3) }) {
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(CoreR.string.feed_empty), color = Color(0xFFA8A8A8), fontSize = 14.sp)
                            }
                        }
                    } else {
                        items(displayed, key = { it.id }) { post ->
                            PublicGridTile(post = post)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicStatCol(count: Int, label: String) {
    val formatted = remember(count) { NumberFormat.getIntegerInstance().format(count) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatted, color = Mut2TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Mut2TextPrimary, fontSize = 13.sp)
    }
}

@Composable
private fun PublicGridTile(post: ProfileGridPostUi) {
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
