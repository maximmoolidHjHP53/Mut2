package com.mut2.app.messages.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.result.decodeList
import io.github.jan.supabase.postgrest.result.decodeSingle
import io.github.jan.supabase.realtime.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class InboxRow(
    val id: String,
    @SerialName("peer_id") val peerId: String,
    @SerialName("peer_username") val peerUsername: String,
    @SerialName("peer_avatar_url") val peerAvatarUrl: String? = null,
    @SerialName("peer_followers") val peerFollowers: Int = 0,
    @SerialName("peer_following") val peerFollowing: Int = 0,
    @SerialName("last_message") val lastMessage: String? = null,
    @SerialName("last_at") val lastAt: String? = null,
    val status: String = "accepted",
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val unread: Boolean = false,
    @SerialName("note_text") val noteText: String? = null,
    @SerialName("note_location") val noteLocation: String? = null,
    @SerialName("requested_by") val requestedBy: String? = null,
)

@Serializable
data class PeerHeader(
    @SerialName("peer_id") val peerId: String = "",
    @SerialName("peer_username") val peerUsername: String = "",
    @SerialName("peer_avatar_url") val peerAvatarUrl: String? = null,
    @SerialName("peer_followers") val peerFollowers: Int = 0,
    @SerialName("peer_following") val peerFollowing: Int = 0,
)

@Serializable
data class MessageRow(
    val id: String = "",
    @SerialName("client_id") val clientId: String = "",
    @SerialName("conversation_id") val conversationId: String = "",
    @SerialName("sender_id") val senderId: String = "",
    val kind: String = "text",
    val body: String? = null,
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("story_thumb_url") val storyThumbUrl: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    val pending: Boolean = false,
    val failed: Boolean = false,
)

@Serializable
data class NoteRow(
    val body: String? = null,
    @SerialName("location_name") val locationName: String? = null,
)

@Serializable
data class Barangay(val name: String, val city: String, val km: Double = 0.0)

@Singleton
class MessagesRepository @Inject constructor(private val supabase: SupabaseClient) {

    val meId: String get() = supabase.auth.currentUserOrNull()?.id.orEmpty()

    private suspend fun rpc(fn: String, params: JsonObject) = supabase.postgrest.rpc(fn, params)

    suspend fun inbox(status: String): List<InboxRow> =
        rpc("get_inbox", buildJsonObject { put("p_status", status) }).decodeList()

    suspend fun peerHeader(peer: String): PeerHeader =
        rpc("peer_header", buildJsonObject { put("p_peer", peer) }).decodeList<PeerHeader>().first()

    suspend fun ensureConversation(peer: String): String =
        rpc("ensure_conversation", buildJsonObject { put("p_peer", peer) }).data.trim('"')

    suspend fun messages(peer: String): List<MessageRow> =
        rpc("get_messages", buildJsonObject {
            put("p_peer", peer)
            put("p_limit", 40)
        }).decodeList()

    suspend fun send(
        peer: String, clientId: String, kind: String,
        body: String?, mediaUrl: String?, storyThumb: String?,
    ): MessageRow = rpc("send_message", buildJsonObject {
        put("p_peer", peer)
        put("p_client_id", clientId)
        put("p_kind", kind)
        body?.let { put("p_body", it) }
        mediaUrl?.let { put("p_media_url", it) }
        storyThumb?.let { put("p_story_thumb", it) }
    }).decodeSingle()

    suspend fun acceptRequest(conv: String) {
        rpc("accept_request", buildJsonObject { put("p_conv", conv) })
    }

    suspend fun setFlags(
        conv: String,
        pinned: Boolean? = null,
        muted: Boolean? = null,
        unread: Boolean? = null,
        hidden: Boolean? = null,
    ) {
        rpc("set_conversation_flags", buildJsonObject {
            put("p_conv", conv)
            pinned?.let { put("p_pinned", it) }
            muted?.let { put("p_muted", it) }
            unread?.let { put("p_unread", it) }
            hidden?.let { put("p_hidden", it) }
        })
    }

    suspend fun myNote(): NoteRow? =
        rpc("get_my_note", buildJsonObject { }).decodeList<NoteRow>().firstOrNull()

    suspend fun setNote(body: String, location: String?) {
        rpc("set_note", buildJsonObject {
            put("p_body", body)
            location?.let { put("p_location", it) }
        })
    }

    suspend fun nearbyBarangays(lat: Double, lng: Double): List<Barangay> =
        rpc("nearby_barangays", buildJsonObject {
            put("p_lat", lat)
            put("p_lng", lng)
            put("p_limit", 10)
        }).decodeList()

    suspend fun uploadMedia(bytes: ByteArray, mime: String): String {
        val ext = mime.substringAfter('/').substringBefore(';')
        val path = "$meId/${UUID.randomUUID()}.$ext"
        val bucket = supabase.storage.from("dm-media")
        bucket.upload(path, bytes) {
            upsert = false
            contentType = ContentType.parse(mime)
        }
        return bucket.publicUrl(path)
    }

    /** convId == null listens to every new message you can see; otherwise one chat. */
    fun observeMessages(convId: String?): Flow<MessageRow> = flow {
        val name = if (convId == null) "inbox-${UUID.randomUUID()}" else "chat-$convId"
        val channel = supabase.realtime.channel(name)
        val inserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "conversation_messages"
            if (convId != null) filter("conversation_id", FilterOperator.EQ, convId)
        }
        channel.subscribe()
        try {
            inserts.collect { emit(it.decodeRecord<MessageRow>()) }
        } finally {
            withContext(NonCancellable) { supabase.realtime.removeChannel(channel) }
        }
    }
}
