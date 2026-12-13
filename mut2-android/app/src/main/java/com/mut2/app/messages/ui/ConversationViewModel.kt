package com.mut2.app.messages.ui

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.app.messages.data.MessageRow
import com.mut2.app.messages.data.MessagesRepository
import com.mut2.app.messages.data.PeerHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class ConversationViewModel @Inject constructor(
    private val repo: MessagesRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val peerId: String = checkNotNull(savedState.get<String>("peerId"))
    val meId: String get() = repo.meId

    private var convId: String = ""
    private var liveJob: Job? = null

    private val _messages = MutableStateFlow<List<MessageRow>>(emptyList())
    val messages: StateFlow<List<MessageRow>> = _messages.asStateFlow()
    private val _header = MutableStateFlow<PeerHeader?>(null)
    val header: StateFlow<PeerHeader?> = _header.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repo.peerHeader(peerId) }.onSuccess { _header.value = it }
            runCatching {
                convId = repo.ensureConversation(peerId)
                repo.setFlags(convId, unread = false)
                repo.messages(peerId)
            }.onSuccess { history ->
                _messages.value = history.asReversed() // oldest first
                listenLive()
            }.onFailure { _error.value = it.message }
        }
    }

    private fun listenLive() {
        liveJob?.cancel()
        liveJob = viewModelScope.launch {
            repo.observeMessages(convId).collect { row ->
                _messages.update { list ->
                    when {
                        list.any { it.id == row.id } -> list
                        list.any { it.clientId == row.clientId } ->
                            list.map { if (it.clientId == row.clientId) row else it }
                        else -> list + row
                    }
                }
            }
        }
    }

    fun deleteMessage(msg: MessageRow) {
        _messages.update { list -> list.filterNot { it.id == msg.id } }
        viewModelScope.launch { runCatching { repo.deleteMessage(msg.id) } }
    }

    fun sendReaction(emoji: String, target: MessageRow) {
        sendText("$emoji (to: ${target.body?.take(24) ?: target.kind})")
    }

    fun sendText(text: String) = enqueue("text", text.trim(), null, null)
    fun sendGif(url: String) = enqueue("gif", null, url, null)
    fun sendStoryReply(text: String, thumbUrl: String) = enqueue("story_reply", text.trim(), null, thumbUrl)

    fun sendMedia(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val bytes = withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)?.use { it.readBytes() }
            }
            if (bytes == null) {
                _error.value = "Could not read the file"
                return@launch
            }
            runCatching { repo.uploadMedia(bytes, mime) }
                .onSuccess { url ->
                    enqueue(if (mime.startsWith("video")) "video" else "image", null, url, null)
                }
                .onFailure { _error.value = it.message }
        }
    }

    /** The bubble appears instantly. The server dedupes by clientId, so retries never double-send. */
    private fun enqueue(kind: String, body: String?, mediaUrl: String?, thumb: String?) {
        if (body.isNullOrBlank() && mediaUrl == null) return
        val clientId = UUID.randomUUID().toString()
        val local = MessageRow(
            id = "local-$clientId",
            clientId = clientId,
            conversationId = convId,
            senderId = meId,
            kind = kind,
            body = body,
            mediaUrl = mediaUrl,
            storyThumbUrl = thumb,
            createdAt = Instant.now().toString(),
            pending = true,
        )
        _messages.update { it + local }
        viewModelScope.launch {
            val sent = runCatching { repo.send(peerId, clientId, kind, body, mediaUrl, thumb) }
            sent.exceptionOrNull()?.let { _error.value = "Send failed: ${it.javaClass.simpleName}: ${it.message?.take(200)}" }
            _messages.update { list ->
                list.map { m ->
                    if (m.clientId != clientId) m
                    else sent.getOrNull() ?: m.copy(pending = false, failed = true)
                }.distinctBy { it.id }
            }
        }
    }
}
