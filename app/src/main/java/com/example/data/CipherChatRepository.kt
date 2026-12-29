package com.example.data

import android.content.Context
import com.example.R
import com.example.crypto.EncryptedPayload
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CipherChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(operationType: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, operationType, path)
            }
            throw error
        }

    // --- 1. User Profiles (Split Private PII / Public Directory) ---

    suspend fun ensureProfilesSynced(
        userId: String,
        displayName: String,
        email: String?,
        photoUrl: String?,
        publicKeyBase64: String,
        safetyFingerprint: String
    ): Result<Unit> {
        val privatePath = "users/$userId"
        val publicPath = "public_profiles/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val safeName = displayName.trim().ifBlank { "GlobalChat User" }.take(80)
            val safeHandle = (email?.substringBefore('@') ?: safeName)
                .lowercase()
                .replace(Regex("[^a-z0-9_]+"), "")
                .ifBlank { "user${uid.take(6)}" }
                .take(40)

            val privateRef = db.collection("users").document(uid)
            val privateExisting = privateRef.get().await()
            if (!privateExisting.exists()) {
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(160),
                    "about" to "Available on GlobalChat",
                    "photoUrl" to photoUrl?.take(500),
                    "publicKeyBase64" to publicKeyBase64,
                    "safetyFingerprint" to safetyFingerprint,
                    "online" to true,
                    "lastSeenPrivacy" to PrivacyOption.EVERYONE.wireValue,
                    "readReceiptsEnabled" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                privateRef.set(createMap).await()
            } else {
                val updateMap = mutableMapOf<String, Any?>(
                    "displayName" to (privateExisting.getString("displayName") ?: safeName).take(80),
                    "email" to email?.take(160),
                    "photoUrl" to photoUrl?.take(500),
                    "publicKeyBase64" to publicKeyBase64,
                    "safetyFingerprint" to safetyFingerprint,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                privateRef.update(updateMap).await()
            }

            val publicRef = db.collection("public_profiles").document(uid)
            val publicExisting = publicRef.get().await()
            if (!publicExisting.exists()) {
                val pubCreate = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "handle" to safeHandle,
                    "about" to "Available on GlobalChat",
                    "photoUrl" to photoUrl?.take(500),
                    "publicKeyBase64" to publicKeyBase64,
                    "safetyFingerprint" to safetyFingerprint,
                    "discoverable" to true,
                    "online" to true,
                    "lastSeenPrivacy" to PrivacyOption.EVERYONE.wireValue,
                    "readReceiptsEnabled" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                publicRef.set(pubCreate).await()
            } else {
                val pubUpdate = mutableMapOf<String, Any?>(
                    "displayName" to (publicExisting.getString("displayName") ?: safeName).take(80),
                    "handle" to (publicExisting.getString("handle") ?: safeHandle).take(40),
                    "photoUrl" to photoUrl?.take(500),
                    "publicKeyBase64" to publicKeyBase64,
                    "safetyFingerprint" to safetyFingerprint,
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                publicRef.update(pubUpdate).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$privatePath | $publicPath")
            Result.failure(e)
        }
    }

    fun observeMyPrivateProfile(userId: String): Flow<UserPrivateProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserPrivateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .logFirestoreErrors(OperationType.GET, "users/$userId", userId)

    fun observeDiscoverableProfiles(userId: String): Flow<List<PublicProfile>> =
        db.collection("public_profiles")
            .whereEqualTo("discoverable", true)
            .snapshots()
            .map { qs ->
                qs.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase() }
            }
            .logFirestoreErrors(OperationType.LIST, "public_profiles", userId)

    suspend fun updateProfileDetails(
        userId: String,
        displayName: String,
        about: String,
        discoverable: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val cleanName = displayName.trim().take(80)
        require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
        val cleanAbout = about.trim().take(200)

        val batch = db.batch()
        val privRef = db.collection("users").document(uid)
        val pubRef = db.collection("public_profiles").document(uid)
        batch.update(
            privRef,
            mapOf(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            pubRef,
            mapOf(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "discoverable" to discoverable,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun updatePrivacySettings(
        userId: String,
        lastSeenPrivacy: PrivacyOption,
        readReceiptsEnabled: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val updates = mapOf(
            "lastSeenPrivacy" to lastSeenPrivacy.wireValue,
            "readReceiptsEnabled" to readReceiptsEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        batch.update(db.collection("users").document(uid), updates)
        batch.update(db.collection("public_profiles").document(uid), updates)
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun setOnlinePresence(userId: String, online: Boolean): Result<Unit> = try {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (uid != userId) return Result.success(Unit)
        val updates = mapOf(
            "online" to online,
            "lastSeen" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        batch.update(db.collection("users").document(uid), updates)
        batch.update(db.collection("public_profiles").document(uid), updates)
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$userId")
        Result.failure(e)
    }

    // --- 2. Conversations (Direct & Group) ---

    fun observeChats(userId: String): Flow<List<ChatRoom>> =
        db.collection("chats")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { qs ->
                qs.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "chats", userId)

    suspend fun createOrGetDirectChat(currentUserId: String, peerUserId: String): Result<String> {
        val sorted = listOf(currentUserId, peerUserId).sorted()
        val chatId = "direct_${sorted[0].take(20)}_${sorted[1].take(20)}"
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            check(uid == currentUserId) { "Signed-in user mismatch" }
            require(peerUserId.isNotBlank() && peerUserId != uid) { "Select a different contact to chat with" }
            val ref = db.collection("chats").document(chatId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "type" to "direct",
                    "memberUids" to sorted,
                    "createdBy" to uid,
                    "disappearingDuration" to DisappearingDuration.OFF.wireValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentUserId: String,
        title: String,
        memberUids: List<String>,
        groupKeyWraps: Map<String, String>
    ): Result<String> {
        val chatId = "group_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            check(uid == currentUserId) { "Signed-in user mismatch" }
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group name is required" }
            val members = (memberUids + uid).distinct().take(50)
            require(members.size >= 2) { "Add at least one member to create a group" }

            val payload = mapOf(
                "type" to "group",
                "title" to cleanTitle,
                "memberUids" to members,
                "createdBy" to uid,
                "groupKeyWraps" to groupKeyWraps,
                "disappearingDuration" to DisappearingDuration.OFF.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("chats").document(chatId).set(payload).await()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisappearingTimer(chatId: String, duration: DisappearingDuration): Result<Unit> = try {
        requireUserId()
        db.collection("chats").document(chatId)
            .update(
                mapOf(
                    "disappearingDuration" to duration.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
        Result.failure(e)
    }

    // --- 3. End-to-End Encrypted Messages & Polls ---

    fun observeMessages(chatId: String, userId: String): Flow<List<EncryptedMessageDoc>> =
        db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { qs ->
                qs.toObjects(EncryptedMessageDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "chats/$chatId/messages", userId)

    suspend fun sendEncryptedMessage(
        chatId: String,
        memberUids: List<String>,
        encryptedPayload: EncryptedPayload,
        messageType: MessageType,
        replyToMessageId: String? = null,
        replyPreviewPayload: EncryptedPayload? = null,
        mediaMeta: String? = null,
        viewOnce: Boolean = false,
        pollQuestion: String? = null,
        pollOptions: List<String> = emptyList()
    ): Result<Unit> {
        val messageId = "msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val msgPath = "chats/$chatId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(uid in memberUids) { "Not a participant in this chat" }
            require(encryptedPayload.ciphertext.isNotEmpty() && encryptedPayload.ciphertext.length <= 8192) {
                "Encrypted message exceeds allowed size"
            }

            val batch = db.batch()
            val msgRef = db.collection("chats").document(chatId).collection("messages").document(messageId)
            val messageMap = mutableMapOf<String, Any?>(
                "chatId" to chatId,
                "senderId" to uid,
                "memberUids" to memberUids.distinct().take(50),
                "ciphertext" to encryptedPayload.ciphertext,
                "iv" to encryptedPayload.iv,
                "keyVersion" to encryptedPayload.keyVersion,
                "messageType" to messageType.wireValue,
                "replyToMessageId" to replyToMessageId?.take(128),
                "replyToPreviewCiphertext" to replyPreviewPayload?.ciphertext?.take(1024),
                "replyToPreviewIv" to replyPreviewPayload?.iv?.take(128),
                "mediaMeta" to mediaMeta?.take(256),
                "viewOnce" to viewOnce,
                "edited" to false,
                "pollQuestion" to pollQuestion?.take(200),
                "pollOptions" to pollOptions.take(10).ifEmpty { null },
                "pollVotes" to if (messageType == MessageType.POLL) emptyMap<String, Long>() else null,
                "status" to MessageDeliveryStatus.SENT.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            batch.set(msgRef, messageMap)

            val chatRef = db.collection("chats").document(chatId)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageCiphertext" to encryptedPayload.ciphertext.take(4096),
                    "lastMessageIv" to encryptedPayload.iv.take(128),
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to messageType.wireValue,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgPath)
            Result.failure(e)
        }
    }

    suspend fun editEncryptedMessage(
        chatId: String,
        messageId: String,
        encryptedPayload: EncryptedPayload
    ): Result<Unit> = try {
        requireUserId()
        db.collection("chats").document(chatId).collection("messages").document(messageId)
            .update(
                mapOf(
                    "ciphertext" to encryptedPayload.ciphertext,
                    "iv" to encryptedPayload.iv,
                    "keyVersion" to encryptedPayload.keyVersion,
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun votePoll(
        chatId: String,
        messageId: String,
        currentVotes: Map<String, Int>,
        optionIndex: Int
    ): Result<Unit> = try {
        val uid = requireUserId()
        val updated = currentVotes.toMutableMap()
        if (updated[uid] == optionIndex) {
            updated.remove(uid)
        } else {
            updated[uid] = optionIndex
        }
        val wireVotes = updated.mapValues { it.value.toLong() }
        db.collection("chats").document(chatId).collection("messages").document(messageId)
            .update(
                mapOf(
                    "pollVotes" to wireVotes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun markMessageRead(chatId: String, messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("chats").document(chatId).collection("messages").document(messageId)
            .update(
                mapOf(
                    "status" to MessageDeliveryStatus.READ.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun reactToMessage(chatId: String, messageId: String, emoji: String): Result<Unit> = try {
        requireUserId()
        db.collection("chats").document(chatId).collection("messages").document(messageId)
            .update(
                mapOf(
                    "reaction" to emoji.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("chats").document(chatId).collection("messages").document(messageId)
            .delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "chats/$chatId/messages/$messageId")
        Result.failure(e)
    }

    // --- 4. Status Updates (24h Stories + WhatsApp Status Privacy) ---

    fun observePublicStatuses(userId: String): Flow<List<StatusUpdate>> {
        val publicFlow = db.collection("statuses")
            .whereEqualTo("visibility", "public")
            .snapshots()
            .map { qs -> qs.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "statuses", userId)

        val sharedWithMeFlow = db.collection("statuses")
            .whereArrayContains("allowedUids", userId)
            .snapshots()
            .map { qs -> qs.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "statuses", userId)

        val mineFlow = db.collection("statuses")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { qs -> qs.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.LIST, "statuses", userId)

        return combine(publicFlow, sharedWithMeFlow, mineFlow) { pub, shared, mine ->
            val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            (pub + shared + mine)
                .distinctBy { it.id }
                .filter { status ->
                    val tsMs = status.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    if (tsMs < cutoffMs) return@filter false
                    if (status.userId == userId) return@filter true
                    val mode = StatusPrivacyMode.fromWire(status.privacyMode)
                    when (mode) {
                        StatusPrivacyMode.ONLY -> userId in status.allowedUids
                        StatusPrivacyMode.EXCEPT -> userId !in status.excludedUids
                        StatusPrivacyMode.CONTACTS, StatusPrivacyMode.EVERYONE -> true
                    }
                }
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
    }

    suspend fun postStatus(
        authorName: String,
        caption: String,
        backgroundHex: String,
        privacyMode: StatusPrivacyMode = StatusPrivacyMode.EVERYONE,
        allowedUids: List<String> = emptyList(),
        excludedUids: List<String> = emptyList()
    ): Result<Unit> {
        val statusId = "st_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(400)
            require(cleanCaption.isNotEmpty()) { "Status text cannot be empty" }
            val visibility = if (privacyMode == StatusPrivacyMode.ONLY) "private" else "public"
            val payload = mapOf(
                "userId" to uid,
                "authorName" to authorName.trim().ifBlank { "GlobalChat User" }.take(80),
                "caption" to cleanCaption,
                "backgroundHex" to backgroundHex.take(16),
                "visibility" to visibility,
                "privacyMode" to privacyMode.wireValue,
                "allowedUids" to allowedUids.distinct().take(100),
                "excludedUids" to excludedUids.distinct().take(100),
                "viewerUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("statuses").document(statusId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(statusId: String, currentViewers: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        if (uid in currentViewers || currentViewers.size >= 100) return Result.success(Unit)
        db.collection("statuses").document(statusId)
            .update(
                mapOf(
                    "viewerUids" to (currentViewers + uid).distinct().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "statuses/$statusId")
        Result.failure(e)
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> = try {
        requireUserId()
        db.collection("statuses").document(statusId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "statuses/$statusId")
        Result.failure(e)
    }

    // --- 5. WebRTC Call Signaling & Call Log ---

    fun observeCalls(userId: String): Flow<List<CallSession>> =
        db.collection("calls")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { qs ->
                qs.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logFirestoreErrors(OperationType.LIST, "calls", userId)

    fun observeCall(callId: String, userId: String): Flow<CallSession?> =
        db.collection("calls").document(callId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .logFirestoreErrors(OperationType.GET, "calls/$callId", userId)

    fun observeIceCandidates(callId: String, userId: String): Flow<List<IceCandidateDoc>> =
        db.collection("calls").document(callId).collection("candidates")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { qs ->
                qs.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logFirestoreErrors(OperationType.LIST, "calls/$callId/candidates", userId)

    suspend fun createCallSession(
        callId: String,
        callerName: String,
        calleeId: String,
        calleeName: String,
        callType: CallType,
        offerSdp: String?
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(calleeId.isNotBlank() && calleeId != uid) { "Invalid call recipient" }
        val payload = mutableMapOf<String, Any?>(
            "callerId" to uid,
            "calleeId" to calleeId,
            "callerName" to callerName.trim().ifBlank { "GlobalChat User" }.take(80),
            "calleeName" to calleeName.trim().ifBlank { "Contact" }.take(80),
            "memberUids" to listOf(uid, calleeId),
            "callType" to callType.wireValue,
            "status" to CallStatus.RINGING.wireValue,
            "offerSdp" to offerSdp?.take(32768),
            "durationSeconds" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        db.collection("calls").document(callId).set(payload, SetOptions.merge()).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun updateCallOfferSdp(callId: String, offerSdp: String): Result<Unit> = try {
        requireUserId()
        db.collection("calls").document(callId)
            .update(
                mapOf(
                    "offerSdp" to offerSdp.take(32768),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun acceptCallWithAnswer(callId: String, answerSdp: String?): Result<Unit> = try {
        requireUserId()
        val updates = mutableMapOf<String, Any?>(
            "status" to CallStatus.ACCEPTED.wireValue,
            "answerSdp" to answerSdp?.take(32768),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        db.collection("calls").document(callId).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun endOrDeclineCall(
        callId: String,
        targetStatus: CallStatus,
        durationSeconds: Int
    ): Result<Unit> = try {
        requireUserId()
        db.collection("calls").document(callId)
            .update(
                mapOf(
                    "status" to targetStatus.wireValue,
                    "durationSeconds" to durationSeconds.coerceIn(0, 86400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    suspend fun addIceCandidate(
        callId: String,
        memberUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val candId = "ice_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "callId" to callId,
                "senderId" to uid,
                "memberUids" to memberUids.take(2),
                "sdpMid" to sdpMid.take(64),
                "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                "candidate" to candidate.take(2048),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("calls").document(callId).collection("candidates").document(candId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/$callId/candidates/$candId")
            Result.failure(e)
        }
    }
}
