package com.mut2.core.network

import android.content.Context
import com.mut2.core.sys.RustCoreBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ActiveStoryDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("media_url") val mediaUrl: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("expires_at") val expiresAt: String = "",
)

@Serializable
data class StoryProfileDto(
    val id: String,
    val username: String? = null,
    @SerialName("profile_image_url") val avatarPath: String? = null,
)

@Serializable
private data class FollowEdgeRow(
    @SerialName("follower_id") val followerId: String,
    @SerialName("following_id") val followingId: String,
)

@Serializable
private data class NewStoryInsert(
    @SerialName("user_id") val userId: String,
    @SerialName("media_url") val mediaUrl: String,
    @SerialName("expires_at") val expiresAt: String,
)

@Serializable
data class StoryViewRow(
    @SerialName("story_id") val storyId: String,
    @SerialName("viewer_id") val viewerId: String,
    @SerialName("viewed_at") val viewedAt: String = "",
)

@Serializable
data class StoryLikeRow(
    @SerialName("story_id") val storyId: String,
    @SerialName("user_id") val userId: String,
)

@Serializable
data class StoryReplyRow(
    val id: String = "",
    @SerialName("story_id") val storyId: String,
    @SerialName("sender_id") val senderId: String,
    @SerialName("owner_id") val ownerId: String,
    @SerialName("reply_text") val replyText: String = "",
    @SerialName("created_at") val createdAt: String = "",
)

data class StoryViewerDetail(
    val userId: String,
    val username: String,
    val avatarPath: String?,
    val liked: Boolean,
    val replyText: String?,
)

@Singleton
class StoriesRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    fun realtimePostsFlow(): Flow<Unit> = flow {
        val ch = supabase.channel("mut2-posts-rt-${System.nanoTime()}")
        try {
            ch.subscribe()
            ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "posts"
            }.collect { emit(Unit) }
        } finally {
            runCatching { ch.unsubscribe() }
        }
    }

    fun realtimeStoriesFlow(): Flow<Unit> = flow {
        val ch = supabase.channel("mut2-stories-rt-${System.nanoTime()}")
        try {
            ch.subscribe()
            ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = "stories"
            }.collect { emit(Unit) }
        } finally {
            runCatching { ch.unsubscribe() }
        }
    }


    private fun userPrefs() = context.applicationContext.getSharedPreferences(
        "mut2_stories_cache_${currentUserId() ?: "anon"}",
        Context.MODE_PRIVATE,
    )

    fun getCachedStories(): List<ActiveStoryDto> {
        val raw = userPrefs().getString("cached_active_stories", null) ?: return emptyList()
        return runCatching {
            val nowMs = System.currentTimeMillis()
            json.decodeFromString<List<ActiveStoryDto>>(raw).filter { dto ->
                runCatching { OffsetDateTime.parse(dto.expiresAt).toInstant().toEpochMilli() > nowMs }.getOrDefault(true)
            }
        }.getOrDefault(emptyList())
    }

    /** Loads active stories from self + followers/following network, filtered via RustCoreBridge. */
    suspend fun activeStories(): List<ActiveStoryDto> {
        val uid = currentUserId() ?: return emptyList()
        val now = Instant.now().toString()

        // Find all connected users (people I follow + people who follow me)
        val edges = runCatching {
            supabase.from("followers").select(Columns.list("follower_id", "following_id")) {
                filter {
                    or {
                        eq("follower_id", uid)
                        eq("following_id", uid)
                    }
                }
            }.decodeList<FollowEdgeRow>()
        }.getOrDefault(emptyList())

        val allowedAuthors = HashSet<String>().apply {
            add(uid)
            edges.forEach { edge ->
                add(edge.followerId)
                add(edge.followingId)
            }
        }

        val rows = supabase.from("stories").select(
            Columns.list("id", "user_id", "media_url", "created_at", "expires_at")
        ) {
            filter { gt("expires_at", now) }
            order("created_at", Order.ASCENDING)
        }.decodeList<ActiveStoryDto>()
            .filter { it.userId in allowedAuthors }

        val authorIds = rows.map { it.userId }
        val expiryList = rows.map {
            runCatching { OffsetDateTime.parse(it.expiresAt).toInstant().toEpochMilli() }
                .getOrDefault(System.currentTimeMillis() + 86_400_000L)
        }
        RustCoreBridge.filterActiveStoryAuthors(authorIds, expiryList, System.currentTimeMillis())

        runCatching {
            userPrefs().edit().putString("cached_active_stories", json.encodeToString(rows)).apply()
        }
        return rows
    }

    suspend fun profilesByIds(userIds: List<String>): Map<String, StoryProfileDto> {
        val unique = RustCoreBridge.dedupeIds(userIds)
        if (unique.isEmpty()) return emptyMap()
        return supabase.from("profiles").select(
            Columns.list("id", "username", "profile_image_url")
        ) {
            filter { isIn("id", unique) }
        }.decodeList<StoryProfileDto>()
            .associateBy { it.id }
    }

    suspend fun publishStory(bytes: ByteArray, isVideo: Boolean): ActiveStoryDto {
        val uid = currentUserId() ?: error("Not signed in")
        val ext = if (isVideo) "mp4" else "jpg"
        val path = StoragePaths.story(uid, "story_${System.currentTimeMillis()}.$ext")
        supabase.storage.from("stories").upload(path, bytes) { upsert = true }
        val expiresAt = Instant.now().plus(24, ChronoUnit.HOURS).toString()

        return supabase.from("stories")
            .insert(NewStoryInsert(userId = uid, mediaUrl = path, expiresAt = expiresAt)) {
                select(Columns.list("id", "user_id", "media_url", "created_at", "expires_at"))
            }
            .decodeSingle<ActiveStoryDto>()
    }

    suspend fun recordView(storyId: String) {
        val uid = currentUserId() ?: return
        if (storyId.startsWith("local_")) return
        runCatching {
            supabase.from("story_views").upsert(
                StoryViewRow(storyId = storyId, viewerId = uid),
                onConflict = "story_id,viewer_id",
            )
        }
    }

    suspend fun isStoryLikedByMe(storyId: String): Boolean {
        val uid = currentUserId() ?: return false
        if (storyId.startsWith("local_")) return false
        return runCatching {
            supabase.from("story_likes").select(Columns.list("story_id", "user_id")) {
                filter {
                    eq("story_id", storyId)
                    eq("user_id", uid)
                }
            }.decodeList<StoryLikeRow>().isNotEmpty()
        }.getOrDefault(false)
    }

    suspend fun setStoryLiked(storyId: String, liked: Boolean) {
        val uid = currentUserId() ?: return
        if (storyId.startsWith("local_")) return
        runCatching {
            if (liked) {
                supabase.from("story_likes").upsert(
                    StoryLikeRow(storyId = storyId, userId = uid),
                    onConflict = "story_id,user_id",
                )
            } else {
                supabase.from("story_likes").delete {
                    filter {
                        eq("story_id", storyId)
                        eq("user_id", uid)
                    }
                }
            }
        }
    }

    suspend fun sendStoryReply(storyId: String, ownerId: String, replyText: String) {
        val uid = currentUserId() ?: return
        val clean = replyText.trim()
        if (clean.isEmpty() || storyId.startsWith("local_")) return
        runCatching {
            supabase.from("story_replies").insert(
                StoryReplyRow(
                    storyId = storyId,
                    senderId = uid,
                    ownerId = ownerId,
                    replyText = clean,
                )
            )
        }
    }

    suspend fun fetchStoryInsights(storyId: String): List<StoryViewerDetail> {
        if (storyId.startsWith("local_")) return emptyList()
        val views = runCatching {
            supabase.from("story_views").select(Columns.list("story_id", "viewer_id", "viewed_at")) {
                filter { eq("story_id", storyId) }
                order("viewed_at", Order.DESCENDING)
            }.decodeList<StoryViewRow>()
        }.getOrDefault(emptyList())

        val likes = runCatching {
            supabase.from("story_likes").select(Columns.list("story_id", "user_id")) {
                filter { eq("story_id", storyId) }
            }.decodeList<StoryLikeRow>()
        }.getOrDefault(emptyList())

        val replies = runCatching {
            supabase.from("story_replies").select(Columns.list("id", "story_id", "sender_id", "owner_id", "reply_text", "created_at")) {
                filter { eq("story_id", storyId) }
                order("created_at", Order.DESCENDING)
            }.decodeList<StoryReplyRow>()
        }.getOrDefault(emptyList())

        val likerIds = likes.map { it.userId }.toSet()
        val replyBySender = replies.groupBy { it.senderId }.mapValues { it.value.firstOrNull()?.replyText }
        val allUserIds = RustCoreBridge.dedupeIds(
            views.map { it.viewerId } + likes.map { it.userId } + replies.map { it.senderId }
        )
        val profiles = profilesByIds(allUserIds)

        return allUserIds.map { id ->
            val p = profiles[id]
            StoryViewerDetail(
                userId = id,
                username = p?.username?.takeIf { it.isNotBlank() } ?: "user",
                avatarPath = p?.avatarPath,
                liked = id in likerIds,
                replyText = replyBySender[id],
            )
        }
    }
}
