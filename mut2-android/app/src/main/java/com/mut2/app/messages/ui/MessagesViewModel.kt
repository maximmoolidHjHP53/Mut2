package com.mut2.app.messages.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mut2.app.messages.data.Barangay
import com.mut2.app.messages.data.InboxRow
import com.mut2.app.messages.data.MessagesRepository
import com.mut2.app.messages.data.NoteRow
import com.mut2.app.messages.data.PeerHeader
import com.mut2.app.messages.data.UserSuggestion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val TABS = listOf("primary", "general", "requests")
private const val STALE_MS = 30_000L

@HiltViewModel
class MessagesViewModel @Inject constructor(
    private val repo: MessagesRepository,
) : ViewModel() {

    val meId: String get() = repo.meId

    private val cache = mutableMapOf<String, List<InboxRow>>()
    private val loadedAt = mutableMapOf<String, Long>()

    private val _tab = MutableStateFlow(0)
    val tab: StateFlow<Int> = _tab.asStateFlow()
    private val _items = MutableStateFlow<List<InboxRow>>(emptyList())
    val items: StateFlow<List<InboxRow>> = _items.asStateFlow()
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val _me = MutableStateFlow<PeerHeader?>(null)
    val me: StateFlow<PeerHeader?> = _me.asStateFlow()
    private val _myNote = MutableStateFlow<NoteRow?>(null)
    val myNote: StateFlow<NoteRow?> = _myNote.asStateFlow()

    private val _suggestions = MutableStateFlow<List<UserSuggestion>>(emptyList())
    val suggestions: StateFlow<List<UserSuggestion>> = _suggestions.asStateFlow()
    private val _searchResults = MutableStateFlow<List<UserSuggestion>>(emptyList())
    val searchResults: StateFlow<List<UserSuggestion>> = _searchResults.asStateFlow()
    private val _followedIds = MutableStateFlow<Set<String>>(emptySet())
    val followedIds: StateFlow<Set<String>> = _followedIds.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { repo.peerHeader(repo.meId) }.onSuccess { _me.value = it }
            runCatching { repo.myNote() }.onSuccess { _myNote.value = it }
            runCatching { repo.searchUsers("") }.onSuccess { _suggestions.value = it; _searchResults.value = it }
        }
        refresh(force = true)
        // Any new message you can see refreshes the list, debounced so bursts cost one request.
        viewModelScope.launch {
            repo.observeMessages(null).debounce(800).collect { refresh(force = true) }
        }
    }

    /** Shows the cached list instantly, then refreshes only if it is stale. */
    fun selectTab(i: Int) {
        _tab.value = i
        _items.value = cache[TABS[i]].orEmpty()
        refresh(force = false)
    }

    fun refresh(force: Boolean) {
        val status = TABS[_tab.value]
        val now = System.currentTimeMillis()
        if (!force && now - (loadedAt[status] ?: 0L) < STALE_MS) return
        viewModelScope.launch {
            _loading.value = true
            runCatching { repo.inbox(status) }.onSuccess { list ->
                cache[status] = list
                loadedAt[status] = now
                if (TABS[_tab.value] == status) _items.value = list
            }
            _loading.value = false
        }
    }

    /** Rows for mutual follows with no chat yet get a conversation created on first action. */
    private suspend fun convIdFor(row: InboxRow): String =
        if (row.id.startsWith("peer-")) repo.ensureConversation(row.peerId) else row.id

    fun accept(row: InboxRow) {
        viewModelScope.launch {
            runCatching { repo.acceptRequest(convIdFor(row)) }
            cache.clear()
            loadedAt.clear()
            refresh(force = true)
        }
    }

    fun setFlags(
        row: InboxRow,
        pinned: Boolean? = null,
        muted: Boolean? = null,
        unread: Boolean? = null,
        hidden: Boolean? = null,
    ) {
        _items.update { list ->
            list.filterNot { hidden == true && it.id == row.id }
                .map {
                    if (it.id == row.id) it.copy(
                        pinned = pinned ?: it.pinned,
                        muted = muted ?: it.muted,
                        unread = unread ?: it.unread,
                    ) else it
                }
                .sortedWith(compareByDescending<InboxRow> { it.pinned }.thenByDescending { it.lastAt.orEmpty() })
        }
        viewModelScope.launch {
            runCatching { repo.setFlags(convIdFor(row), pinned, muted, unread, hidden) }
        }
    }

    fun saveNote(body: String, location: String?, gifUrl: String? = null, audience: String = "friends") {
        viewModelScope.launch {
            runCatching {
                repo.setNote(body, location, gifUrl, audience)
                repo.myNote()
            }.onSuccess { _myNote.value = it }
        }
    }

    fun searchPeople(q: String) {
        viewModelScope.launch {
            runCatching { repo.searchUsers(q) }.onSuccess { _searchResults.value = it }
        }
    }

    fun follow(userId: String) {
        _followedIds.update { it + userId }
        viewModelScope.launch {
            runCatching { repo.followUser(userId) }
                .onFailure { _followedIds.update { s -> s - userId } }
        }
    }

    suspend fun nearbyBarangays(lat: Double, lng: Double): List<Barangay> =
        repo.nearbyBarangays(lat, lng)
}
