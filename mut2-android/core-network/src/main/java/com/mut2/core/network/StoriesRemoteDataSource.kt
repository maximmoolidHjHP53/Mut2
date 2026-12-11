package com.mut2.core.network

import android.content.Context
import com.mut2.core.sys.RustCoreBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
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
private data class NewStoryInsert(
    @SerialName("user_id") val userId: String,
    @SerialName("media_url") val mediaUrl: String,
    @SerialName("expires_at") val expiresAt: String,
)

@Singleton
class StoriesRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
    @ApplicationContext private val context: Context,
) {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences("mut2_stories_local_cache", Context.MODE_PRIVATE)
    }
    private val json = Json { ignoreUnknownKeys = true }

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    fun getCachedStories(): List<ActiveStoryDto> {
        val raw = prefs.getString("cached_active_stories", null) ?: return emptyList()
        return runCatching {
            val nowMs = System.currentTimeMillis()
            json.decodeFromString<List<ActiveStoryDto>>(raw).filter { dto ->
                runCatching { OffsetDateTime.parse(dto.expiresAt).toInstant().toEpochMilli() > nowMs }.getOrDefault(true)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun activeStories(): List<ActiveStoryDto> {
        val now = Instant.now().toString()
        val rows = supabase.from("stories").select(
            Columns.list("id", "user_id", "media_url", "created_at", "expires_at")
        ) {
            filter { gt("expires_at", now) }
            order("created_at", Order.ASCENDING)
        }.decodeList<ActiveStoryDto>()

        // Run through RustCoreBridge deduplicator & cache locally
        val authorIds = rows.map { it.userId }
        val expiryList = rows.map {
            runCatching { OffsetDateTime.parse(it.expiresAt).toInstant().toEpochMilli() }
                .getOrDefault(System.currentTimeMillis() + 86_400_000L)
        }
        RustCoreBridge.filterActiveStoryAuthors(authorIds, expiryList, System.currentTimeMillis())

        runCatching {
            prefs.edit().putString("cached_active_stories", json.encodeToString(rows)).apply()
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
}
