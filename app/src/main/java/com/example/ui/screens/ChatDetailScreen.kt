package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.MessageVibe
import com.example.data.CallType
import com.example.data.ChatListItem
import com.example.data.DecryptedMessage
import com.example.data.DisappearingDuration
import com.example.data.LocalAppStrings
import com.example.data.MessageDeliveryStatus
import com.example.data.MessageType
import com.example.data.TRANSLATION_LANGUAGES
import com.example.data.UiState
import com.example.ui.AiTextUiState
import com.example.ui.MessageTranslationState
import com.example.ui.components.ContactAvatar
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.MessageStatusIcon
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.Cyan300
import com.example.ui.theme.Cyan400
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkGlass
import com.example.ui.theme.Mint300
import com.example.ui.theme.Mint400
import com.example.ui.theme.SecurityGold

private val quickReactions = listOf("👍", "❤️", "😂", "😮", "🙏", "🔥")
private val waveformBars = listOf(0.35f, 0.7f, 0.5f, 0.95f, 0.6f, 0.85f, 0.4f, 0.78f, 0.55f, 0.9f, 0.45f, 0.68f)

@Composable
fun ChatDetailScreen(
    currentUserId: String,
    chatItem: ChatListItem,
    messagesState: UiState<List<DecryptedMessage>>,
    replyTarget: DecryptedMessage?,
    editingMessage: DecryptedMessage?,
    translations: Map<String, MessageTranslationState>,
    autoTranslateLanguage: String?,
    aiSummaryState: AiTextUiState,
    smartReplies: List<String>,
    isGeneratingReplies: Boolean,
    isRewritingVibe: Boolean,
    starredMessageIds: Set<String>,
    safetyNumber: String?,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onSendMessage: (String, MessageType, String?, Boolean) -> Unit,
    onSendPoll: (String, List<String>) -> Unit,
    onVotePoll: (DecryptedMessage, Int) -> Unit,
    onSetReplyTarget: (DecryptedMessage?) -> Unit,
    onSetEditingMessage: (DecryptedMessage?) -> Unit,
    onToggleStar: (String) -> Unit,
    onSetDisappearingTimer: (DisappearingDuration) -> Unit,
    onTranslateMessage: (String, String, String) -> Unit,
    onClearTranslation: (String) -> Unit,
    onSummarizeChat: () -> Unit,
    onDismissSummary: () -> Unit,
    onFetchSmartReplies: () -> Unit,
    onRewriteWithVibe: (String, MessageVibe, (String) -> Unit) -> Unit,
    onMarkRead: (String) -> Unit,
    onReact: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onStartCall: (CallType) -> Unit
) {
    BackHandler(enabled = showBackButton, onBack = onBack)

    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkGlass.current

    var draftText by remember { mutableStateOf("") }
    var viewOnceNext by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showTimerMenu by remember { mutableStateOf(false) }
    var showVibeMenu by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var translateDialogMsg by remember { mutableStateOf<DecryptedMessage?>(null) }
    var selectedMessageForActions by remember { mutableStateOf<DecryptedMessage?>(null) }
    val revealedViewOnceIds = remember { mutableStateListOf<String>() }

    LaunchedEffect(editingMessage?.id) {
        if (editingMessage != null) {
            draftText = editingMessage.plaintext
        }
    }

    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val label = uri.lastPathSegment?.take(48) ?: "Encrypted Photo"
            onSendMessage("Shared photo: $label", MessageType.IMAGE, "photo", viewOnceNext)
            viewOnceNext = false
        }
    }

    // Mark unread incoming messages as read & optionally auto-translate incoming messages
    LaunchedEffect(messages.size, autoTranslateLanguage) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            messages.filter {
                it.senderId != currentUserId && it.status != MessageDeliveryStatus.READ
            }.takeLast(10).forEach { msg ->
                onMarkRead(msg.id)
            }
            if (!autoTranslateLanguage.isNullOrBlank()) {
                messages.filter {
                    it.senderId != currentUserId &&
                        it.decryptionOk &&
                        it.messageType == MessageType.TEXT &&
                        it.id !in translations
                }.takeLast(4).forEach { msg ->
                    onTranslateMessage(msg.id, msg.plaintext, autoTranslateLanguage)
                }
            }
        }
    }

    val activeTimer = DisappearingDuration.fromWire(chatItem.chat.disappearingDuration)

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Floating Liquid Glass Header
            GlassCard(
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chats")
                        }
                    } else {
                        Spacer(Modifier.width(10.dp))
                    }
                    ContactAvatar(
                        name = chatItem.displayTitle,
                        photoUrl = chatItem.peerProfile?.photoUrl,
                        isGroup = chatItem.chat.isGroupChat,
                        online = chatItem.peerProfile?.online == true,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chatItem.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val timerHint = if (activeTimer != DisappearingDuration.OFF) " • ${activeTimer.label}" else ""
                        Text(
                            text = if (chatItem.encryptedReady) "${chatItem.subtitle}$timerHint" else "Syncing key...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    // AI Catch-Up Summary Sparkle
                    IconButton(
                        onClick = onSummarizeChat,
                        modifier = Modifier.testTag("ai_summary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = strings.aiCatchUp,
                            tint = AuroraViolet
                        )
                    }
                    // Disappearing Timer Menu
                    Box {
                        IconButton(
                            onClick = { showTimerMenu = true },
                            modifier = Modifier.testTag("disappearing_timer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = "Disappearing messages",
                                tint = if (activeTimer != DisappearingDuration.OFF) Cyan400 else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = showTimerMenu,
                            onDismissRequest = { showTimerMenu = false }
                        ) {
                            DisappearingDuration.entries.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text("Disappear: ${d.label}") },
                                    onClick = {
                                        showTimerMenu = false
                                        onSetDisappearingTimer(d)
                                    }
                                )
                            }
                        }
                    }
                    if (!chatItem.chat.isGroupChat && chatItem.peerProfile != null) {
                        IconButton(
                            onClick = { onStartCall(CallType.VIDEO) },
                            modifier = Modifier.testTag("video_call_button")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Start video call")
                        }
                        IconButton(
                            onClick = { onStartCall(CallType.AUDIO) },
                            modifier = Modifier.testTag("voice_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Start voice call")
                        }
                    }
                    IconButton(
                        onClick = { showSafetyDialog = true },
                        modifier = Modifier.testTag("verify_safety_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "Verify safety number",
                            tint = SecurityGold
                        )
                    }
                }
            }

            // Streaming AI Catch-Up Summary Glass Card
            AnimatedVisibility(visible = aiSummaryState !is AiTextUiState.Idle) {
                GlassCard(
                    shape = RoundedCornerShape(20.dp),
                    elevated = true,
                    tintOverride = if (isDark) Color(0xBB1B224D) else Color(0xE8EEF2FF),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = AuroraViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = strings.aiCatchUp,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = onDismissSummary,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss summary", modifier = Modifier.size(18.dp))
                            }
                        }
                        when (aiSummaryState) {
                            is AiTextUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AuroraViolet)
                                Spacer(Modifier.width(8.dp))
                                Text("Summarizing encrypted chat...", style = MaterialTheme.typography.bodySmall)
                            }
                            is AiTextUiState.Streaming -> Text(
                                text = aiSummaryState.text,
                                style = MaterialTheme.typography.bodySmall
                            )
                            is AiTextUiState.Success -> Text(
                                text = aiSummaryState.text,
                                style = MaterialTheme.typography.bodySmall
                            )
                            is AiTextUiState.Error -> Text(
                                text = aiSummaryState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            AiTextUiState.Idle -> Unit
                        }
                    }
                }
            }

            // Messages List
            Box(modifier = Modifier.weight(1f)) {
                when (messagesState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Cyan400)
                    }
                    is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(messagesState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is UiState.Success -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                GlassCard(
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = SecurityGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "End-to-end encrypted with ECDH P-256 & AES-256-GCM. Translate any message with AI.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            items(messages, key = { it.id }) { message ->
                                GlassMessageBubble(
                                    message = message,
                                    currentUserId = currentUserId,
                                    isMine = message.senderId == currentUserId,
                                    isStarred = message.id in starredMessageIds,
                                    isRevealed = message.id in revealedViewOnceIds,
                                    translationState = translations[message.id],
                                    onRevealViewOnce = {
                                        if (message.id !in revealedViewOnceIds) {
                                            revealedViewOnceIds.add(message.id)
                                        }
                                    },
                                    onVotePoll = { idx -> onVotePoll(message, idx) },
                                    onOpenTranslate = { translateDialogMsg = message },
                                    onClearTranslation = { onClearTranslation(message.id) },
                                    onLongPress = { selectedMessageForActions = message }
                                )
                            }
                        }
                    }
                }
            }

            // Smart Replies Strip (Real Firebase AI Logic)
            AnimatedVisibility(visible = smartReplies.isNotEmpty() || isGeneratingReplies) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isGeneratingReplies) {
                        item {
                            GlassPill(height = 36.dp) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Mint300)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Thinking...", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    items(smartReplies) { suggestion ->
                        GlassPill(
                            onClick = {
                                onSendMessage(suggestion, MessageType.TEXT, null, false)
                            },
                            height = 36.dp
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium,
                                color = Cyan300,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }

            // Reply / Edit Preview Bar
            AnimatedVisibility(visible = replyTarget != null || editingMessage != null) {
                GlassCard(
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (editingMessage != null) Icons.Filled.Edit else Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = Cyan400,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (editingMessage != null) {
                                "Editing: ${editingMessage.plaintext}"
                            } else {
                                replyTarget?.plaintext.orEmpty()
                            },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            onSetReplyTarget(null)
                            onSetEditingMessage(null)
                            draftText = ""
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel")
                        }
                    }
                }
            }

            // Liquid Glass Composer Dock
            GlassCard(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                elevated = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    // Quick Action Micro-Row (Smart Reply, Vibe AI, Poll, View-Once, Photo)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GlassPill(
                            onClick = onFetchSmartReplies,
                            height = 34.dp,
                            modifier = Modifier.testTag("smart_replies_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Cyan300, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Replies", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        // Magic Vibe Rewriter
                        Box {
                            GlassPill(
                                onClick = {
                                    if (draftText.isNotBlank()) showVibeMenu = true
                                },
                                height = 34.dp,
                                modifier = Modifier.testTag("vibe_ai_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isRewritingVibe) {
                                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = AuroraViolet, modifier = Modifier.size(14.dp))
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.vibeRewrite, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            DropdownMenu(
                                expanded = showVibeMenu,
                                onDismissRequest = { showVibeMenu = false }
                            ) {
                                MessageVibe.entries.forEach { vibe ->
                                    DropdownMenuItem(
                                        text = { Text("${vibe.emoji}  ${vibe.label}") },
                                        onClick = {
                                            showVibeMenu = false
                                            onRewriteWithVibe(draftText, vibe) { rewritten ->
                                                draftText = rewritten
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        GlassPill(
                            onClick = { showPollDialog = true },
                            height = 34.dp,
                            modifier = Modifier.testTag("create_poll_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Poll, contentDescription = null, tint = Mint300, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.createPoll, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        GlassPill(
                            selected = viewOnceNext,
                            onClick = { viewOnceNext = !viewOnceNext },
                            height = 34.dp,
                            modifier = Modifier.testTag("view_once_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.VisibilityOff,
                                    contentDescription = "View once message",
                                    tint = if (viewOnceNext) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "1×",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (viewOnceNext) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("attach_photo_button")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = "Share photo")
                        }
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it.take(1500) },
                            placeholder = {
                                Text(if (viewOnceNext) "View-once secret message..." else strings.messageInputPlaceholder)
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(26.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
                                focusedBorderColor = Cyan400,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_input")
                        )
                        Spacer(Modifier.width(6.dp))
                        if (draftText.isBlank()) {
                            IconButton(
                                onClick = {
                                    onSendMessage("Voice note (0:06)", MessageType.VOICE, "0:06", viewOnceNext)
                                    viewOnceNext = false
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f))
                                    .testTag("voice_note_button")
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = "Send voice note", tint = Cyan300)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    onSendMessage(draftText, MessageType.TEXT, null, viewOnceNext)
                                    draftText = ""
                                    viewOnceNext = false
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Cyan400, Mint400)))
                                    .testTag("send_message_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send encrypted message",
                                    tint = Color(0xFF041022)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Actions Sheet Dialog
    selectedMessageForActions?.let { msg ->
        val isStarred = msg.id in starredMessageIds
        AlertDialog(
            onDismissRequest = { selectedMessageForActions = null },
            title = { Text("Message Actions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        quickReactions.forEach { emoji ->
                            TextButton(
                                onClick = {
                                    onReact(msg.id, emoji)
                                    selectedMessageForActions = null
                                },
                                modifier = Modifier.widthIn(min = 48.dp)
                            ) {
                                Text(emoji, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                    if (msg.decryptionOk && msg.messageType == MessageType.TEXT) {
                        TextButton(
                            onClick = {
                                translateDialogMsg = msg
                                selectedMessageForActions = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Translate, contentDescription = null, tint = Cyan400)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.translateAction)
                        }
                    }
                    TextButton(
                        onClick = {
                            onSetReplyTarget(msg)
                            selectedMessageForActions = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Reply")
                    }
                    TextButton(
                        onClick = {
                            onToggleStar(msg.id)
                            selectedMessageForActions = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            if (isStarred) Icons.Filled.Star else Icons.Filled.StarOutline,
                            contentDescription = null,
                            tint = SecurityGold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isStarred) "Unstar message" else "Star message")
                    }
                    if (msg.senderId == currentUserId && msg.messageType == MessageType.TEXT) {
                        TextButton(
                            onClick = {
                                onSetEditingMessage(msg)
                                selectedMessageForActions = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Edit message")
                        }
                    }
                    if (msg.senderId == currentUserId) {
                        TextButton(
                            onClick = {
                                onDeleteMessage(msg.id)
                                selectedMessageForActions = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text("Delete for everyone", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessageForActions = null }) { Text("Close") }
            }
        )
    }

    // Translate to ANY World Language Dialog
    translateDialogMsg?.let { msg ->
        var customLang by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { translateDialogMsg = null },
            icon = { Icon(Icons.Filled.Translate, contentDescription = null, tint = Cyan400) },
            title = { Text("Translate Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customLang,
                        onValueChange = { customLang = it.take(40) },
                        label = { Text("Any language (e.g. Korean, Swahili)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (customLang.isNotBlank()) {
                        Button(
                            onClick = {
                                onTranslateMessage(msg.id, msg.plaintext, customLang.trim())
                                translateDialogMsg = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Translate to ${customLang.trim()}")
                        }
                    }
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(TRANSLATION_LANGUAGES) { lang ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onTranslateMessage(msg.id, msg.plaintext, lang)
                                        translateDialogMsg = null
                                    }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(lang, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { translateDialogMsg = null }) { Text("Close") }
            }
        )
    }

    // Create Poll Dialog
    if (showPollDialog) {
        var question by remember { mutableStateOf("") }
        var opt1 by remember { mutableStateOf("") }
        var opt2 by remember { mutableStateOf("") }
        var opt3 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPollDialog = false },
            icon = { Icon(Icons.Filled.Poll, contentDescription = null, tint = Mint300) },
            title = { Text("Create Live Poll") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it.take(200) },
                        label = { Text("Question") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = opt1,
                        onValueChange = { opt1 = it.take(60) },
                        label = { Text("Option 1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = opt2,
                        onValueChange = { opt2 = it.take(60) },
                        label = { Text("Option 2") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = opt3,
                        onValueChange = { opt3 = it.take(60) },
                        label = { Text("Option 3 (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendPoll(question, listOf(opt1, opt2, opt3))
                        showPollDialog = false
                    },
                    enabled = question.isNotBlank() && opt1.isNotBlank() && opt2.isNotBlank()
                ) {
                    Text("Send Poll")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPollDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            icon = { Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = SecurityGold) },
            title = { Text("Verify Safety Number") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (safetyNumber != null) {
                            "Compare this 60-digit number with ${chatItem.displayTitle}. Matching digits confirm end-to-end encryption integrity."
                        } else {
                            "This group uses ECDH-wrapped AES-256-GCM keys unique to every member."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    if (safetyNumber != null) {
                        Spacer(Modifier.height(14.dp))
                        GlassCard(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = safetyNumber,
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSafetyDialog = false }) { Text("Done") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassMessageBubble(
    message: DecryptedMessage,
    currentUserId: String,
    isMine: Boolean,
    isStarred: Boolean,
    isRevealed: Boolean,
    translationState: MessageTranslationState?,
    onRevealViewOnce: () -> Unit,
    onVotePoll: (Int) -> Unit,
    onOpenTranslate: () -> Unit,
    onClearTranslation: () -> Unit,
    onLongPress: () -> Unit
) {
    val isDark = LocalIsDarkGlass.current
    val bubbleTint = when {
        isMine && isDark -> Color(0xCC0D5A8A)
        isMine -> Color(0xE60284C7)
        isDark -> Color(0xA6112442)
        else -> Color(0xDDFFFFFF)
    }
    val contentTextColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val subtleTextColor = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val bubbleShape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = if (isMine) 22.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 22.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(bubbleShape)
                .background(bubbleTint, bubbleShape)
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (isMine) 0.42f else if (isDark) 0.30f else 0.9f),
                            Color.Transparent
                        )
                    ),
                    bubbleShape
                )
                .combinedClickable(
                    onClick = {
                        if (message.viewOnce && !isRevealed && !isMine) {
                            onRevealViewOnce()
                        }
                    },
                    onLongClick = onLongPress
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (!message.replyToPreview.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = if (isMine) 0.22f else 0.08f))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = message.replyToPreview,
                            style = MaterialTheme.typography.labelSmall,
                            color = subtleTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                when {
                    message.viewOnce && !isRevealed && !isMine -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = Cyan300, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "View-once secret • Tap to reveal",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = contentTextColor
                            )
                        }
                    }
                    message.messageType == MessageType.POLL && !message.pollQuestion.isNullOrBlank() -> {
                        val totalVotes = message.pollVotes.size.coerceAtLeast(1)
                        val myVote = message.pollVotes[currentUserId]
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Poll, contentDescription = null, tint = Mint300, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = message.pollQuestion,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = contentTextColor
                                )
                            }
                            message.pollOptions.forEachIndexed { idx, opt ->
                                val votesForOpt = message.pollVotes.values.count { it == idx }
                                val fraction by animateFloatAsState(
                                    targetValue = votesForOpt.toFloat() / totalVotes.toFloat(),
                                    label = "poll_bar"
                                )
                                val chosen = myVote == idx
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(
                                            1.dp,
                                            if (chosen) Mint300 else Color.Transparent,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onVotePoll(idx) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                            .height(34.dp)
                                            .background(Mint400.copy(alpha = 0.35f))
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(opt, style = MaterialTheme.typography.bodySmall, color = contentTextColor, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
                                        Text("$votesForOpt", style = MaterialTheme.typography.labelSmall, color = subtleTextColor)
                                    }
                                }
                            }
                        }
                    }
                    message.messageType == MessageType.VOICE -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = null, tint = contentTextColor, modifier = Modifier.size(18.dp))
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                waveformBars.forEach { bar ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height((22 * bar).dp)
                                            .clip(CircleShape)
                                            .background(contentTextColor.copy(alpha = 0.8f))
                                    )
                                }
                            }
                            Text(message.mediaMeta ?: "0:06", style = MaterialTheme.typography.labelSmall, color = subtleTextColor)
                        }
                    }
                    message.messageType == MessageType.IMAGE -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = contentTextColor, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(message.plaintext, style = MaterialTheme.typography.bodyMedium, color = contentTextColor)
                        }
                    }
                    else -> {
                        Text(
                            text = message.plaintext,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (message.decryptionOk) contentTextColor else subtleTextColor
                        )
                    }
                }

                // Inline AI Translation Card
                if (translationState != null) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = if (isMine) 0.24f else 0.08f))
                            .border(1.dp, Cyan300.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        when (translationState) {
                            is MessageTranslationState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp, color = Cyan300)
                                Spacer(Modifier.width(6.dp))
                                Text("Translating to ${translationState.targetLanguage}...", style = MaterialTheme.typography.labelSmall, color = subtleTextColor)
                            }
                            is MessageTranslationState.Ready -> Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Translated • ${translationState.targetLanguage}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Cyan300,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Hide",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = subtleTextColor,
                                        modifier = Modifier.clickable(onClick = onClearTranslation)
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = translationState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentTextColor
                                )
                            }
                            is MessageTranslationState.Error -> Text(
                                text = translationState.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (message.decryptionOk && message.messageType == MessageType.TEXT && translationState == null) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = "Translate message",
                            tint = subtleTextColor.copy(alpha = 0.85f),
                            modifier = Modifier
                                .size(14.dp)
                                .clickable(onClick = onOpenTranslate)
                        )
                    }
                    if (message.viewOnce) {
                        Icon(
                            Icons.Filled.VisibilityOff,
                            contentDescription = "View once",
                            tint = subtleTextColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (isStarred) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "Starred",
                            tint = SecurityGold,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (message.edited) {
                        Text("edited", style = MaterialTheme.typography.labelSmall, color = subtleTextColor)
                    }
                    Text(
                        text = formatMessageTime(message.timestamp.toDate()),
                        style = MaterialTheme.typography.labelSmall,
                        color = subtleTextColor
                    )
                    if (isMine) {
                        MessageStatusIcon(status = message.status)
                    }
                }
            }
        }
        if (!message.reaction.isNullOrBlank()) {
            GlassCard(
                shape = CircleShape,
                elevated = true,
                modifier = Modifier.padding(top = 2.dp, start = 8.dp, end = 8.dp)
            ) {
                Text(
                    text = message.reaction,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}
