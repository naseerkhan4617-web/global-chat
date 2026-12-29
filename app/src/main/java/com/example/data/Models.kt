package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PrivacyOption(val wireValue: String, val label: String, val description: String) {
    EVERYONE("everyone", "Everyone", "All GlobalChat users can see this"),
    CONTACTS("contacts", "My Contacts", "Only people you have chatted with"),
    NOBODY("nobody", "Nobody", "Completely hidden from everyone");

    companion object {
        fun fromWire(raw: String?): PrivacyOption =
            entries.firstOrNull { it.wireValue == raw } ?: EVERYONE
    }
}

enum class StatusPrivacyMode(val wireValue: String, val label: String, val description: String) {
    EVERYONE("everyone", "Everyone", "Visible to all users"),
    CONTACTS("contacts", "My Contacts", "Visible to people you chat with"),
    EXCEPT("except", "Contacts except...", "Hide from selected people"),
    ONLY("only", "Only share with...", "Share strictly with chosen people");

    companion object {
        fun fromWire(raw: String?): StatusPrivacyMode =
            entries.firstOrNull { it.wireValue == raw } ?: EVERYONE
    }
}

enum class DisappearingDuration(val wireValue: String, val label: String, val durationMs: Long?) {
    OFF("off", "Off", null),
    HOURS_24("24h", "24 hours", 24L * 60L * 60L * 1000L),
    DAYS_7("7d", "7 days", 7L * 24L * 60L * 60L * 1000L),
    DAYS_90("90d", "90 days", 90L * 24L * 60L * 60L * 1000L);

    companion object {
        fun fromWire(raw: String?): DisappearingDuration =
            entries.firstOrNull { it.wireValue == raw } ?: OFF
    }
}

enum class MessageType(val wireValue: String) {
    TEXT("text"),
    IMAGE("image"),
    VOICE("voice"),
    POLL("poll"),
    SYSTEM("system");

    companion object {
        fun fromWire(raw: String?): MessageType =
            entries.firstOrNull { it.wireValue == raw } ?: TEXT
    }
}

enum class MessageDeliveryStatus(val wireValue: String) {
    SENT("sent"),
    DELIVERED("delivered"),
    READ("read");

    companion object {
        fun fromWire(raw: String?): MessageDeliveryStatus =
            entries.firstOrNull { it.wireValue == raw } ?: SENT
    }
}

enum class CallType(val wireValue: String) {
    AUDIO("audio"),
    VIDEO("video");

    companion object {
        fun fromWire(raw: String?): CallType =
            entries.firstOrNull { it.wireValue == raw } ?: AUDIO
    }
}

enum class CallStatus(val wireValue: String) {
    RINGING("ringing"),
    ACCEPTED("accepted"),
    DECLINED("declined"),
    MISSED("missed"),
    ENDED("ended");

    val terminal: Boolean
        get() = this == DECLINED || this == MISSED || this == ENDED

    companion object {
        fun fromWire(raw: String?): CallStatus =
            entries.firstOrNull { it.wireValue == raw } ?: ENDED
    }
}

@Keep
@IgnoreExtraProperties
data class UserPrivateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val about: String = "Available on GlobalChat",
    val photoUrl: String? = null,
    val publicKeyBase64: String = "",
    val safetyFingerprint: String = "",
    val online: Boolean = false,
    val lastSeenPrivacy: String = "everyone",
    val readReceiptsEnabled: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val about: String = "Available on GlobalChat",
    val photoUrl: String? = null,
    val publicKeyBase64: String = "",
    val safetyFingerprint: String = "",
    val discoverable: Boolean = true,
    val online: Boolean = false,
    val lastSeenPrivacy: String = "everyone",
    val readReceiptsEnabled: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val type: String = "direct",
    val memberUids: List<String> = emptyList(),
    val title: String? = null,
    val createdBy: String = "",
    val lastMessageCiphertext: String? = null,
    val lastMessageIv: String? = null,
    val lastMessageSenderId: String? = null,
    val lastMessageType: String? = null,
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val groupKeyWraps: Map<String, String>? = null,
    val disappearingDuration: String = "off",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isGroupChat: Boolean get() = type == "group"
}

@Keep
@IgnoreExtraProperties
data class EncryptedMessageDoc(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val ciphertext: String = "",
    val iv: String = "",
    val keyVersion: Long = 1L,
    val messageType: String = "text",
    val replyToMessageId: String? = null,
    val replyToPreviewCiphertext: String? = null,
    val replyToPreviewIv: String? = null,
    val reaction: String? = null,
    val mediaMeta: String? = null,
    val viewOnce: Boolean = false,
    val edited: Boolean = false,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val status: String = "sent",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DecryptedMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val plaintext: String,
    val messageType: MessageType,
    val status: MessageDeliveryStatus,
    val replyToMessageId: String?,
    val replyToPreview: String?,
    val reaction: String?,
    val mediaMeta: String?,
    val viewOnce: Boolean = false,
    val edited: Boolean = false,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Int> = emptyMap(),
    val timestamp: Timestamp,
    val decryptionOk: Boolean
)

data class ChatListItem(
    val chat: ChatRoom,
    val displayTitle: String,
    val subtitle: String,
    val peerProfile: PublicProfile?,
    val lastPreview: String,
    val lastTimestamp: Timestamp?,
    val unreadHint: Boolean,
    val encryptedReady: Boolean,
    val pinned: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val caption: String = "",
    val backgroundHex: String = "#0B254B",
    val visibility: String = "public",
    val privacyMode: String = "everyone",
    val allowedUids: List<String> = emptyList(),
    val excludedUids: List<String> = emptyList(),
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val callerName: String = "",
    val calleeName: String = "",
    val memberUids: List<String> = emptyList(),
    val callType: String = "audio",
    val status: String = "ringing",
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val callId: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ThemeMode {
    SYSTEM, DARK, LIGHT
}

enum class MainTab(val label: String) {
    CHATS("Chats"),
    UPDATES("Updates"),
    CALLS("Calls"),
    SETTINGS("Settings")
}
