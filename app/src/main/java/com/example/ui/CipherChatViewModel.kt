package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GlobalAiService
import com.example.ai.MessageVibe
import com.example.crypto.E2eeCryptoManager
import com.example.crypto.EncryptedPayload
import com.example.crypto.IdentityKeyStore
import com.example.data.AppLanguage
import com.example.data.CallSession
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.ChatListItem
import com.example.data.ChatRoom
import com.example.data.CipherChatRepository
import com.example.data.DecryptedMessage
import com.example.data.DisappearingDuration
import com.example.data.EncryptedMessageDoc
import com.example.data.IceCandidateDoc
import com.example.data.MessageDeliveryStatus
import com.example.data.MessageType
import com.example.data.PrivacyOption
import com.example.data.PublicProfile
import com.example.data.StatusPrivacyMode
import com.example.data.StatusUpdate
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.UserPrivateProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.KeyPair
import java.util.UUID

private data class IdentityKeyState(
    val keyPair: KeyPair,
    val publicKeyBase64: String,
    val fingerprint: String
)

enum class ChatFilter(val label: String) {
    ALL("All"),
    DIRECT("Direct"),
    GROUPS("Groups"),
    PINNED("Pinned")
}

sealed interface MessageTranslationState {
    data class Loading(val targetLanguage: String) : MessageTranslationState
    data class Ready(val text: String, val targetLanguage: String) : MessageTranslationState
    data class Error(val message: String, val targetLanguage: String) : MessageTranslationState
}

sealed interface AiTextUiState {
    data object Idle : AiTextUiState
    data object Loading : AiTextUiState
    data class Streaming(val text: String) : AiTextUiState
    data class Success(val text: String) : AiTextUiState
    data class Error(val message: String) : AiTextUiState
}

data class ActiveCallUiState(
    val callId: String,
    val peerId: String,
    val peerName: String,
    val memberUids: List<String>,
    val callType: CallType,
    val outgoing: Boolean,
    val initialOfferSdp: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class CipherChatViewModel(
    private val repository: CipherChatRepository,
    private val identityKeyStore: IdentityKeyStore,
    private val themePreferences: ThemePreferences,
    private val aiService: GlobalAiService = GlobalAiService(),
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String?,
    private val initialPhotoUrl: String?
) : ViewModel() {

    private val _identityKeyState = MutableStateFlow<IdentityKeyState?>(null)
    val myFingerprint: StateFlow<String> = _identityKeyState
        .map { it?.fingerprint ?: "Generating key..." }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "Generating key...")

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _activeCall = MutableStateFlow<ActiveCallUiState?>(null)
    val activeCall: StateFlow<ActiveCallUiState?> = _activeCall.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _replyTarget = MutableStateFlow<DecryptedMessage?>(null)
    val replyTarget: StateFlow<DecryptedMessage?> = _replyTarget.asStateFlow()

    private val _editingMessage = MutableStateFlow<DecryptedMessage?>(null)
    val editingMessage: StateFlow<DecryptedMessage?> = _editingMessage.asStateFlow()

    private val _isSyncingProfile = MutableStateFlow(false)
    val isSyncingProfile: StateFlow<Boolean> = _isSyncingProfile.asStateFlow()

    // AI States
    private val _translations = MutableStateFlow<Map<String, MessageTranslationState>>(emptyMap())
    val translations: StateFlow<Map<String, MessageTranslationState>> = _translations.asStateFlow()

    private val _aiSummaryState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val aiSummaryState: StateFlow<AiTextUiState> = _aiSummaryState.asStateFlow()

    private val _smartReplies = MutableStateFlow<List<String>>(emptyList())
    val smartReplies: StateFlow<List<String>> = _smartReplies.asStateFlow()

    private val _isGeneratingReplies = MutableStateFlow(false)
    val isGeneratingReplies: StateFlow<Boolean> = _isGeneratingReplies.asStateFlow()

    private val _isRewritingVibe = MutableStateFlow(false)
    val isRewritingVibe: StateFlow<Boolean> = _isRewritingVibe.asStateFlow()

    private var summaryJob: Job? = null

    val themeMode: StateFlow<ThemeMode> = themePreferences.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.DARK)

    val appLanguage: StateFlow<AppLanguage> = themePreferences.appLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.ENGLISH)

    val autoTranslateLanguage: StateFlow<String?> = themePreferences.autoTranslateLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val defaultStatusPrivacy: StateFlow<StatusPrivacyMode> = themePreferences.defaultStatusPrivacy
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StatusPrivacyMode.EVERYONE)

    val pinnedChatIds: StateFlow<Set<String>> = themePreferences.pinnedChatIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val starredMessageIds: StateFlow<Set<String>> = themePreferences.starredMessageIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val myProfile: StateFlow<UiState<UserPrivateProfile?>> =
        repository.observeMyPrivateProfile(currentUserId)
            .map<UserPrivateProfile?, UiState<UserPrivateProfile?>> { UiState.Success(it) }
            .unwrapFirestoreErrors("profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val directoryProfiles: StateFlow<UiState<List<PublicProfile>>> =
        repository.observeDiscoverableProfiles(currentUserId)
            .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("directory")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val rawChats: StateFlow<UiState<List<ChatRoom>>> =
        repository.observeChats(currentUserId)
            .map<List<ChatRoom>, UiState<List<ChatRoom>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("chats")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val chatListItems: StateFlow<UiState<List<ChatListItem>>> = combine(
        rawChats,
        directoryProfiles,
        _searchQuery,
        _chatFilter,
        pinnedChatIds
    ) { chatsState, profilesState, query, filter, pinned ->
        when (chatsState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> chatsState
            is UiState.Success -> {
                val profileMap = (profilesState as? UiState.Success)?.data
                    ?.associateBy { it.userId } ?: emptyMap()
                val items = chatsState.data.map { chat ->
                    val peerUid = chat.memberUids.firstOrNull { it != currentUserId }
                    val peerProfile = peerUid?.let { profileMap[it] }
                    val sessionKey = resolveSessionKey(chat, profileMap)
                    val displayTitle = if (chat.isGroupChat) {
                        chat.title?.ifBlank { "Encrypted Group" } ?: "Encrypted Group"
                    } else {
                        peerProfile?.displayName ?: "GlobalChat Contact"
                    }
                    val preview = decryptPreview(chat, sessionKey)
                    val subtitle = if (chat.isGroupChat) {
                        "${chat.memberUids.size} members • End-to-end encrypted"
                    } else {
                        peerProfile?.about ?: "End-to-end encrypted"
                    }
                    val unreadHint = chat.lastMessageSenderId != null && chat.lastMessageSenderId != currentUserId
                    ChatListItem(
                        chat = chat,
                        displayTitle = displayTitle,
                        subtitle = subtitle,
                        peerProfile = peerProfile?.let { sanitizePeerPresence(it, isContact = true) },
                        lastPreview = preview,
                        lastTimestamp = chat.lastMessageAt ?: chat.updatedAt ?: chat.createdAt,
                        unreadHint = unreadHint,
                        encryptedReady = sessionKey != null,
                        pinned = chat.id in pinned
                    )
                }.filter { item ->
                    val matchesFilter = when (filter) {
                        ChatFilter.ALL -> true
                        ChatFilter.DIRECT -> !item.chat.isGroupChat
                        ChatFilter.GROUPS -> item.chat.isGroupChat
                        ChatFilter.PINNED -> item.pinned
                    }
                    val q = query.trim().lowercase()
                    val matchesQuery = q.isEmpty() ||
                        item.displayTitle.lowercase().contains(q) ||
                        item.lastPreview.lowercase().contains(q) ||
                        (item.peerProfile?.handle?.lowercase()?.contains(q) == true)
                    matchesFilter && matchesQuery
                }.sortedWith(
                    compareByDescending<ChatListItem> { it.pinned }
                        .thenByDescending { it.lastTimestamp?.seconds ?: 0L }
                )
                UiState.Success(items)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val selectedChatItem: StateFlow<ChatListItem?> = combine(
        _selectedChatId,
        rawChats,
        directoryProfiles,
        pinnedChatIds
    ) { chatId, chatsState, profilesState, pinned ->
        if (chatId == null) return@combine null
        val chat = (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
            ?: return@combine null
        val profileMap = (profilesState as? UiState.Success)?.data?.associateBy { it.userId } ?: emptyMap()
        val peerUid = chat.memberUids.firstOrNull { it != currentUserId }
        val rawPeer = peerUid?.let { profileMap[it] }
        val peerProfile = rawPeer?.let { sanitizePeerPresence(it, isContact = true) }
        val sessionKey = resolveSessionKey(chat, profileMap)
        val presenceLabel = when {
            chat.isGroupChat -> "${chat.memberUids.size} members"
            rawPeer == null -> "Encrypted"
            PrivacyOption.fromWire(rawPeer.lastSeenPrivacy) == PrivacyOption.NOBODY -> "Encrypted"
            rawPeer.online -> "Online"
            else -> "Last seen recently"
        }
        ChatListItem(
            chat = chat,
            displayTitle = if (chat.isGroupChat) chat.title ?: "Encrypted Group" else peerProfile?.displayName ?: "Contact",
            subtitle = presenceLabel,
            peerProfile = peerProfile,
            lastPreview = decryptPreview(chat, sessionKey),
            lastTimestamp = chat.lastMessageAt,
            unreadHint = false,
            encryptedReady = sessionKey != null,
            pinned = chat.id in pinned
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeMessages: StateFlow<UiState<List<DecryptedMessage>>> = combine(
        _selectedChatId,
        rawChats,
        directoryProfiles,
        _identityKeyState
    ) { chatId, chatsState, profilesState, _ ->
        Triple(chatId, chatsState, profilesState)
    }.flatMapLatest { (chatId, chatsState, profilesState) ->
        if (chatId == null) {
            flowOf(UiState.Success(emptyList()))
        } else {
            val chat = (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
            val profileMap = (profilesState as? UiState.Success)?.data?.associateBy { it.userId } ?: emptyMap()
            val sessionKey = chat?.let { resolveSessionKey(it, profileMap) }
            val disappearingMs = DisappearingDuration.fromWire(chat?.disappearingDuration).durationMs
            val nowMs = System.currentTimeMillis()
            repository.observeMessages(chatId, currentUserId)
                .map<List<EncryptedMessageDoc>, UiState<List<DecryptedMessage>>> { docs ->
                    val filtered = if (disappearingMs != null) {
                        docs.filter { doc ->
                            val createdMs = doc.createdAt?.toDate()?.time ?: nowMs
                            (nowMs - createdMs) <= disappearingMs
                        }
                    } else docs
                    UiState.Success(filtered.map { doc -> decryptMessage(doc, sessionKey) })
                }
                .unwrapFirestoreErrors("messages")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val publicStatuses: StateFlow<UiState<List<StatusUpdate>>> =
        repository.observePublicStatuses(currentUserId)
            .map<List<StatusUpdate>, UiState<List<StatusUpdate>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("statuses")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val callHistory: StateFlow<UiState<List<CallSession>>> =
        repository.observeCalls(currentUserId)
            .map<List<CallSession>, UiState<List<CallSession>>> { UiState.Success(it) }
            .unwrapFirestoreErrors("calls")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val incomingRingingCall: StateFlow<CallSession?> = combine(
        callHistory,
        _activeCall
    ) { historyState, currentActive ->
        if (currentActive != null) return@combine null
        (historyState as? UiState.Success)?.data?.firstOrNull { call ->
            call.calleeId == currentUserId &&
                CallStatus.fromWire(call.status) == CallStatus.RINGING
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeCallSession: StateFlow<CallSession?> = _activeCall
        .flatMapLatest { active ->
            if (active == null) flowOf(null)
            else repository.observeCall(active.callId, currentUserId).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeCallCandidates: StateFlow<List<IceCandidateDoc>> = _activeCall
        .flatMapLatest { active ->
            if (active == null) flowOf(emptyList())
            else repository.observeIceCandidates(active.callId, currentUserId).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        initializeIdentityAndSyncProfile()
    }

    private fun sanitizePeerPresence(peer: PublicProfile, isContact: Boolean): PublicProfile {
        val privacy = PrivacyOption.fromWire(peer.lastSeenPrivacy)
        val allowPresence = when (privacy) {
            PrivacyOption.EVERYONE -> true
            PrivacyOption.CONTACTS -> isContact
            PrivacyOption.NOBODY -> false
        }
        return if (allowPresence) peer else peer.copy(online = false, lastSeen = null)
    }

    private fun initializeIdentityAndSyncProfile() {
        viewModelScope.launch {
            _isSyncingProfile.value = true
            val keyState = withContext(Dispatchers.Default) {
                val kp = identityKeyStore.getOrCreateKeyPair(currentUserId)
                val pub = E2eeCryptoManager.encodePublicKey(kp.public)
                val fp = E2eeCryptoManager.computeFingerprint(pub)
                IdentityKeyState(kp, pub, fp)
            }
            _identityKeyState.value = keyState
            val result = repository.ensureProfilesSynced(
                userId = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl,
                publicKeyBase64 = keyState.publicKeyBase64,
                safetyFingerprint = keyState.fingerprint
            )
            result.onFailure {
                _bannerMessage.value = "Could not sync profile: ${it.localizedMessage}"
            }
            _isSyncingProfile.value = false
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun selectChat(chatId: String?) {
        _selectedChatId.value = chatId
        _replyTarget.value = null
        _editingMessage.value = null
        _smartReplies.value = emptyList()
        dismissAiSummary()
    }

    fun setReplyTarget(message: DecryptedMessage?) {
        _replyTarget.value = message
        if (message != null) _editingMessage.value = null
    }

    fun setEditingMessage(message: DecryptedMessage?) {
        _editingMessage.value = message
        if (message != null) _replyTarget.value = null
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themePreferences.setThemeMode(mode) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { themePreferences.setAppLanguage(language) }
    }

    fun setAutoTranslateLanguage(language: String?) {
        viewModelScope.launch { themePreferences.setAutoTranslateLanguage(language) }
    }

    fun setDefaultStatusPrivacy(mode: StatusPrivacyMode) {
        viewModelScope.launch { themePreferences.setDefaultStatusPrivacy(mode) }
    }

    fun togglePinChat(chatId: String) {
        viewModelScope.launch { themePreferences.togglePinnedChat(chatId) }
    }

    fun toggleStarMessage(messageId: String) {
        viewModelScope.launch { themePreferences.toggleStarredMessage(messageId) }
    }

    fun updatePrivacySettings(lastSeenPrivacy: PrivacyOption, readReceiptsEnabled: Boolean) {
        viewModelScope.launch {
            repository.updatePrivacySettings(currentUserId, lastSeenPrivacy, readReceiptsEnabled)
                .onSuccess { _bannerMessage.value = "Privacy settings updated" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not update privacy" }
        }
    }

    fun setDisappearingTimer(chatId: String, duration: DisappearingDuration) {
        viewModelScope.launch {
            repository.updateDisappearingTimer(chatId, duration)
                .onSuccess { _bannerMessage.value = "Disappearing messages: ${duration.label}" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not update timer" }
        }
    }

    // --- Real Firebase AI Logic Actions ---

    fun translateMessage(messageId: String, text: String, targetLanguage: String) {
        if (text.isBlank()) return
        _translations.update { it + (messageId to MessageTranslationState.Loading(targetLanguage)) }
        viewModelScope.launch {
            val result = aiService.translateMessage(text, targetLanguage)
            result.fold(
                onSuccess = { translated ->
                    _translations.update {
                        it + (messageId to MessageTranslationState.Ready(translated, targetLanguage))
                    }
                },
                onFailure = { error ->
                    _translations.update {
                        it + (messageId to MessageTranslationState.Error(
                            error.localizedMessage ?: "Translation failed.",
                            targetLanguage
                        ))
                    }
                }
            )
        }
    }

    fun clearTranslation(messageId: String) {
        _translations.update { it - messageId }
    }

    fun summarizeActiveChat() {
        val messages = (activeMessages.value as? UiState.Success)?.data ?: return
        if (messages.isEmpty()) {
            _aiSummaryState.value = AiTextUiState.Error("No messages to summarize yet.")
            return
        }
        summaryJob?.cancel()
        _aiSummaryState.value = AiTextUiState.Loading
        val lines = messages.filter { it.decryptionOk }.takeLast(24).map { msg ->
            val speaker = if (msg.senderId == currentUserId) "Me" else "Them"
            "$speaker: ${msg.plaintext}"
        }
        val lang = appLanguage.value.englishName
        summaryJob = viewModelScope.launch {
            try {
                var lastText = ""
                aiService.summarizeConversationStream(lines, lang).collect { partial ->
                    lastText = partial
                    _aiSummaryState.value = AiTextUiState.Streaming(partial)
                }
                if (lastText.isNotBlank()) {
                    _aiSummaryState.value = AiTextUiState.Success(lastText)
                } else {
                    _aiSummaryState.value = AiTextUiState.Error("Model returned an empty summary.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI summary failed", e)
                _aiSummaryState.value = AiTextUiState.Error(e.localizedMessage ?: "Summary failed.")
            }
        }
    }

    fun dismissAiSummary() {
        summaryJob?.cancel()
        _aiSummaryState.value = AiTextUiState.Idle
    }

    fun fetchSmartReplies() {
        val messages = (activeMessages.value as? UiState.Success)?.data ?: return
        val lines = messages.filter { it.decryptionOk }.takeLast(8).map { msg ->
            val speaker = if (msg.senderId == currentUserId) "Me" else "Them"
            "$speaker: ${msg.plaintext}"
        }
        if (lines.isEmpty()) return
        val lang = appLanguage.value.englishName
        _isGeneratingReplies.value = true
        viewModelScope.launch {
            aiService.generateSmartReplies(lines, lang)
                .onSuccess { _smartReplies.value = it }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not suggest replies" }
            _isGeneratingReplies.value = false
        }
    }

    fun rewriteDraftWithVibe(
        draft: String,
        vibe: MessageVibe,
        onRewritten: (String) -> Unit
    ) {
        if (draft.isBlank()) return
        _isRewritingVibe.value = true
        viewModelScope.launch {
            aiService.rewriteDraftWithVibe(draft, vibe, appLanguage.value.englishName)
                .onSuccess { rewritten -> onRewritten(rewritten) }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Rewrite failed" }
            _isRewritingVibe.value = false
        }
    }

    fun startDirectChat(peer: PublicProfile) {
        viewModelScope.launch {
            repository.createOrGetDirectChat(currentUserId, peer.userId)
                .onSuccess { chatId -> _selectedChatId.value = chatId }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to open chat" }
        }
    }

    fun createGroupChat(title: String, selectedPeers: List<PublicProfile>) {
        viewModelScope.launch {
            val keyState = _identityKeyState.value ?: run {
                _bannerMessage.value = "Encryption key is still initializing. Please try again."
                return@launch
            }
            val groupKey = E2eeCryptoManager.generateRandomGroupKey()
            val wraps = mutableMapOf<String, String>()
            wraps[currentUserId] = E2eeCryptoManager.wrapGroupKey(
                groupKey,
                keyState.keyPair.private,
                keyState.keyPair.public
            )
            selectedPeers.forEach { peer ->
                try {
                    val peerPub = E2eeCryptoManager.decodePublicKey(peer.publicKeyBase64)
                    wraps[peer.userId] = E2eeCryptoManager.wrapGroupKey(
                        groupKey,
                        keyState.keyPair.private,
                        peerPub
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Skipping invalid public key for ${peer.userId}", e)
                }
            }
            repository.createGroupChat(
                currentUserId = currentUserId,
                title = title,
                memberUids = selectedPeers.map { it.userId },
                groupKeyWraps = wraps
            )
                .onSuccess { chatId -> _selectedChatId.value = chatId }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to create group" }
        }
    }

    fun sendMessage(
        text: String,
        messageType: MessageType = MessageType.TEXT,
        mediaMeta: String? = null,
        viewOnce: Boolean = false
    ) {
        val chatItem = selectedChatItem.value ?: return
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val profileMap = (directoryProfiles.value as? UiState.Success)?.data
            ?.associateBy { it.userId } ?: emptyMap()
        val sessionKey = resolveSessionKey(chatItem.chat, profileMap)
        if (sessionKey == null) {
            _bannerMessage.value = "Recipient encryption key not ready yet. Ask them to open GlobalChat."
            return
        }

        val editing = _editingMessage.value
        if (editing != null) {
            val encrypted = E2eeCryptoManager.encrypt(cleanText, sessionKey)
            _editingMessage.value = null
            viewModelScope.launch {
                repository.editEncryptedMessage(chatItem.chat.id, editing.id, encrypted)
                    .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not edit message" }
            }
            return
        }

        val reply = _replyTarget.value
        val encrypted = E2eeCryptoManager.encrypt(cleanText, sessionKey)
        val replyEncrypted = reply?.let {
            E2eeCryptoManager.encrypt(it.plaintext.take(120), sessionKey)
        }
        _replyTarget.value = null
        _smartReplies.value = emptyList()

        viewModelScope.launch {
            repository.sendEncryptedMessage(
                chatId = chatItem.chat.id,
                memberUids = chatItem.chat.memberUids,
                encryptedPayload = encrypted,
                messageType = messageType,
                replyToMessageId = reply?.id,
                replyPreviewPayload = replyEncrypted,
                mediaMeta = mediaMeta,
                viewOnce = viewOnce
            ).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Message failed to send"
            }
        }
    }

    fun sendPoll(question: String, options: List<String>) {
        val chatItem = selectedChatItem.value ?: return
        val cleanQ = question.trim().take(200)
        val cleanOpts = options.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(10)
        if (cleanQ.isEmpty() || cleanOpts.size < 2) return
        val profileMap = (directoryProfiles.value as? UiState.Success)?.data
            ?.associateBy { it.userId } ?: emptyMap()
        val sessionKey = resolveSessionKey(chatItem.chat, profileMap) ?: run {
            _bannerMessage.value = "Encryption key not ready yet."
            return
        }
        val encrypted = E2eeCryptoManager.encrypt("Poll: $cleanQ", sessionKey)
        viewModelScope.launch {
            repository.sendEncryptedMessage(
                chatId = chatItem.chat.id,
                memberUids = chatItem.chat.memberUids,
                encryptedPayload = encrypted,
                messageType = MessageType.POLL,
                pollQuestion = cleanQ,
                pollOptions = cleanOpts
            ).onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Could not create poll"
            }
        }
    }

    fun votePoll(chatId: String, message: DecryptedMessage, optionIndex: Int) {
        viewModelScope.launch {
            repository.votePoll(chatId, message.id, message.pollVotes, optionIndex)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not submit vote" }
        }
    }

    fun markMessageRead(chatId: String, messageId: String) {
        val myReceiptsOn = (myProfile.value as? UiState.Success)?.data?.readReceiptsEnabled ?: true
        if (!myReceiptsOn) return
        viewModelScope.launch {
            repository.markMessageRead(chatId, messageId)
        }
    }

    fun reactToMessage(chatId: String, messageId: String, emoji: String) {
        viewModelScope.launch {
            repository.reactToMessage(chatId, messageId, emoji)
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(chatId, messageId)
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to delete message" }
        }
    }

    fun computeSafetyNumber(peer: PublicProfile?): String? {
        peer ?: return null
        val myPub = _identityKeyState.value?.publicKeyBase64 ?: return null
        return try {
            E2eeCryptoManager.computeSafetyNumber(myPub, peer.publicKeyBase64)
        } catch (_: Exception) {
            null
        }
    }

    fun postStatus(
        caption: String,
        backgroundHex: String,
        privacyMode: StatusPrivacyMode,
        allowedUids: List<String> = emptyList(),
        excludedUids: List<String> = emptyList()
    ) {
        val displayName = (myProfile.value as? UiState.Success)?.data?.displayName ?: initialDisplayName
        viewModelScope.launch {
            repository.postStatus(
                authorName = displayName,
                caption = caption,
                backgroundHex = backgroundHex,
                privacyMode = privacyMode,
                allowedUids = allowedUids,
                excludedUids = excludedUids
            ).onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to post status" }
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        if (status.userId == currentUserId || currentUserId in status.viewerUids) return
        viewModelScope.launch {
            repository.markStatusViewed(status.id, status.viewerUids)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
        }
    }

    fun updateProfile(displayName: String, about: String, discoverable: Boolean) {
        viewModelScope.launch {
            repository.updateProfileDetails(currentUserId, displayName, about, discoverable)
                .onSuccess { _bannerMessage.value = "Profile updated" }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Could not update profile" }
        }
    }

    // --- WebRTC Call Controls ---

    fun startOutgoingCall(peerId: String, peerName: String, callType: CallType) {
        val callId = "call_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val myName = (myProfile.value as? UiState.Success)?.data?.displayName ?: initialDisplayName
        val members = listOf(currentUserId, peerId)
        viewModelScope.launch {
            repository.createCallSession(
                callId = callId,
                callerName = myName,
                calleeId = peerId,
                calleeName = peerName,
                callType = callType,
                offerSdp = null
            ).onSuccess {
                _activeCall.value = ActiveCallUiState(
                    callId = callId,
                    peerId = peerId,
                    peerName = peerName,
                    memberUids = members,
                    callType = callType,
                    outgoing = true
                )
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Failed to start call"
            }
        }
    }

    fun answerIncomingCall(call: CallSession) {
        _activeCall.value = ActiveCallUiState(
            callId = call.id,
            peerId = call.callerId,
            peerName = call.callerName,
            memberUids = call.memberUids,
            callType = CallType.fromWire(call.callType),
            outgoing = false,
            initialOfferSdp = call.offerSdp
        )
    }

    fun declineIncomingCall(call: CallSession) {
        viewModelScope.launch {
            repository.endOrDeclineCall(call.id, CallStatus.DECLINED, 0)
        }
    }

    fun publishOfferSdp(callId: String, sdp: String) {
        viewModelScope.launch { repository.updateCallOfferSdp(callId, sdp) }
    }

    fun publishAnswerSdp(callId: String, sdp: String) {
        viewModelScope.launch { repository.acceptCallWithAnswer(callId, sdp) }
    }

    fun publishIceCandidate(callId: String, memberUids: List<String>, sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        viewModelScope.launch {
            repository.addIceCandidate(callId, memberUids, sdpMid, sdpMLineIndex, candidate)
        }
    }

    fun endActiveCall(durationSeconds: Int) {
        val current = _activeCall.value ?: return
        _activeCall.value = null
        viewModelScope.launch {
            repository.endOrDeclineCall(current.callId, CallStatus.ENDED, durationSeconds)
        }
    }

    fun clearActiveCallLocally() {
        _activeCall.value = null
    }

    suspend fun markOfflineBeforeSignOut() {
        repository.setOnlinePresence(currentUserId, online = false)
    }

    // --- Crypto Helpers ---

    private fun resolveSessionKey(chat: ChatRoom, profileMap: Map<String, PublicProfile>): ByteArray? {
        val keyState = _identityKeyState.value ?: return null
        return try {
            if (chat.isGroupChat) {
                val wrapped = chat.groupKeyWraps?.get(currentUserId) ?: return null
                val senderPubBase64 = if (chat.createdBy == currentUserId) {
                    keyState.publicKeyBase64
                } else {
                    profileMap[chat.createdBy]?.publicKeyBase64 ?: return null
                }
                val senderPub = E2eeCryptoManager.decodePublicKey(senderPubBase64)
                E2eeCryptoManager.unwrapGroupKey(wrapped, keyState.keyPair.private, senderPub)
            } else {
                val peerUid = chat.memberUids.firstOrNull { it != currentUserId } ?: return null
                val peerPubBase64 = profileMap[peerUid]?.publicKeyBase64 ?: return null
                val peerPub = E2eeCryptoManager.decodePublicKey(peerPubBase64)
                E2eeCryptoManager.deriveSharedKey(keyState.keyPair.private, peerPub)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to derive session key for chat ${chat.id}: ${e.message}")
            null
        }
    }

    private fun decryptPreview(chat: ChatRoom, sessionKey: ByteArray?): String {
        val ct = chat.lastMessageCiphertext
        val iv = chat.lastMessageIv
        if (ct.isNullOrBlank() || iv.isNullOrBlank()) {
            return "Encrypted conversation started"
        }
        val type = MessageType.fromWire(chat.lastMessageType)
        if (sessionKey == null) return "🔒 Encrypted message"
        return try {
            val plain = E2eeCryptoManager.decrypt(EncryptedPayload(ct, iv), sessionKey)
            when (type) {
                MessageType.IMAGE -> "📷 $plain"
                MessageType.VOICE -> "🎤 $plain"
                MessageType.POLL -> "📊 $plain"
                else -> plain
            }
        } catch (_: Exception) {
            "🔒 Encrypted message"
        }
    }

    private fun decryptMessage(doc: EncryptedMessageDoc, sessionKey: ByteArray?): DecryptedMessage {
        val ts = doc.createdAt ?: Timestamp.now()
        val msgType = MessageType.fromWire(doc.messageType)
        val status = MessageDeliveryStatus.fromWire(doc.status)
        val intVotes = doc.pollVotes.mapValues { it.value.toInt() }
        if (sessionKey == null) {
            return DecryptedMessage(
                id = doc.id,
                chatId = doc.chatId,
                senderId = doc.senderId,
                plaintext = "Encrypted message (waiting for key)",
                messageType = msgType,
                status = status,
                replyToMessageId = doc.replyToMessageId,
                replyToPreview = null,
                reaction = doc.reaction,
                mediaMeta = doc.mediaMeta,
                viewOnce = doc.viewOnce,
                edited = doc.edited,
                pollQuestion = doc.pollQuestion,
                pollOptions = doc.pollOptions,
                pollVotes = intVotes,
                timestamp = ts,
                decryptionOk = false
            )
        }
        return try {
            val plaintext = E2eeCryptoManager.decrypt(
                EncryptedPayload(doc.ciphertext, doc.iv, doc.keyVersion.toInt()),
                sessionKey
            )
            val replyPreview = if (!doc.replyToPreviewCiphertext.isNullOrBlank() && !doc.replyToPreviewIv.isNullOrBlank()) {
                try {
                    E2eeCryptoManager.decrypt(
                        EncryptedPayload(doc.replyToPreviewCiphertext, doc.replyToPreviewIv),
                        sessionKey
                    )
                } catch (_: Exception) {
                    "Encrypted message"
                }
            } else null
            DecryptedMessage(
                id = doc.id,
                chatId = doc.chatId,
                senderId = doc.senderId,
                plaintext = plaintext,
                messageType = msgType,
                status = status,
                replyToMessageId = doc.replyToMessageId,
                replyToPreview = replyPreview,
                reaction = doc.reaction,
                mediaMeta = doc.mediaMeta,
                viewOnce = doc.viewOnce,
                edited = doc.edited,
                pollQuestion = doc.pollQuestion,
                pollOptions = doc.pollOptions,
                pollVotes = intVotes,
                timestamp = ts,
                decryptionOk = true
            )
        } catch (_: Exception) {
            DecryptedMessage(
                id = doc.id,
                chatId = doc.chatId,
                senderId = doc.senderId,
                plaintext = "Unable to decrypt (key rotated)",
                messageType = msgType,
                status = status,
                replyToMessageId = doc.replyToMessageId,
                replyToPreview = null,
                reaction = doc.reaction,
                mediaMeta = doc.mediaMeta,
                viewOnce = doc.viewOnce,
                edited = doc.edited,
                pollQuestion = doc.pollQuestion,
                pollOptions = doc.pollOptions,
                pollVotes = intVotes,
                timestamp = ts,
                decryptionOk = false
            )
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<UiState<T>>.unwrapFirestoreErrors(label: String) =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
        }

    private companion object {
        const val TAG = "GlobalChatVM"
    }
}
