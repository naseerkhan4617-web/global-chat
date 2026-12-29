package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.performSignOut
import com.example.crypto.IdentityKeyStore
import com.example.data.CipherChatRepository
import com.example.data.LocalAppStrings
import com.example.data.MainTab
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlassNavDestination
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassBottomBar
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.IncomingCallDialog
import com.example.ui.screens.SettingsTabScreen
import com.example.ui.screens.UpdatesTabScreen
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun AuthenticatedApp(
    currentUserId: String,
    displayName: String,
    email: String?,
    photoUrl: String?,
    isDarkTheme: Boolean,
    onThemeChanged: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CipherChatViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CipherChatViewModel(
                    repository = CipherChatRepository(db),
                    identityKeyStore = IdentityKeyStore(app),
                    themePreferences = ThemePreferences(app),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email,
                    initialPhotoUrl = photoUrl
                )
            }
        }
    )

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val autoTranslateLanguage by viewModel.autoTranslateLanguage.collectAsStateWithLifecycle()
    val defaultStatusPrivacy by viewModel.defaultStatusPrivacy.collectAsStateWithLifecycle()
    val starredMessageIds by viewModel.starredMessageIds.collectAsStateWithLifecycle()

    LaunchedEffect(themeMode) {
        onThemeChanged(themeMode)
    }

    val myProfileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryProfiles.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatListItems.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val selectedChatItem by viewModel.selectedChatItem.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
    val replyTarget by viewModel.replyTarget.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val translations by viewModel.translations.collectAsStateWithLifecycle()
    val aiSummaryState by viewModel.aiSummaryState.collectAsStateWithLifecycle()
    val smartReplies by viewModel.smartReplies.collectAsStateWithLifecycle()
    val isGeneratingReplies by viewModel.isGeneratingReplies.collectAsStateWithLifecycle()
    val isRewritingVibe by viewModel.isRewritingVibe.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val chatFilter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val statusesState by viewModel.publicStatuses.collectAsStateWithLifecycle()
    val callsState by viewModel.callHistory.collectAsStateWithLifecycle()
    val incomingCall by viewModel.incomingRingingCall.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val activeCallSession by viewModel.activeCallSession.collectAsStateWithLifecycle()
    val activeCallCandidates by viewModel.activeCallCandidates.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val myFingerprint by viewModel.myFingerprint.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.CHATS) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissBanner()
    }

    val runningCall = activeCall
    if (runningCall != null) {
        ActiveCallScreen(
            currentUserId = currentUserId,
            activeCall = runningCall,
            remoteSession = activeCallSession,
            iceCandidates = activeCallCandidates,
            onPublishOffer = viewModel::publishOfferSdp,
            onPublishAnswer = viewModel::publishAnswerSdp,
            onPublishIceCandidate = viewModel::publishIceCandidate,
            onEndCall = viewModel::endActiveCall,
            onCallClosedRemotely = viewModel::clearActiveCallLocally
        )
        return
    }

    val myHandle = remember(directoryState, currentUserId) {
        (directoryState as? UiState.Success)?.data
            ?.firstOrNull { it.userId == currentUserId }?.handle
    }

    val navDestinations = remember(strings, currentTab) {
        MainTab.entries.map { tab ->
            val label = when (tab) {
                MainTab.CHATS -> strings.tabChats
                MainTab.UPDATES -> strings.tabUpdates
                MainTab.CALLS -> strings.tabCalls
                MainTab.SETTINGS -> strings.tabSettings
            }
            GlassNavDestination(
                id = tab.name,
                label = label,
                icon = tabIcon(tab, tab == currentTab),
                testTag = "nav_${tab.name.lowercase()}"
            )
        }
    }

    val availablePeers = remember(directoryState, currentUserId) {
        (directoryState as? UiState.Success)?.data?.filter { it.userId != currentUserId } ?: emptyList()
    }

    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 700.dp

            val showMobileChatDetail = !isExpanded && currentTab == MainTab.CHATS && selectedChatItem != null
            if (showMobileChatDetail) {
                val item = selectedChatItem!!
                ChatDetailScreen(
                    currentUserId = currentUserId,
                    chatItem = item,
                    messagesState = messagesState,
                    replyTarget = replyTarget,
                    editingMessage = editingMessage,
                    translations = translations,
                    autoTranslateLanguage = autoTranslateLanguage,
                    aiSummaryState = aiSummaryState,
                    smartReplies = smartReplies,
                    isGeneratingReplies = isGeneratingReplies,
                    isRewritingVibe = isRewritingVibe,
                    starredMessageIds = starredMessageIds,
                    safetyNumber = viewModel.computeSafetyNumber(item.peerProfile),
                    showBackButton = true,
                    onBack = { viewModel.selectChat(null) },
                    onSendMessage = { text, type, meta, viewOnce ->
                        viewModel.sendMessage(text, type, meta, viewOnce)
                    },
                    onSendPoll = viewModel::sendPoll,
                    onVotePoll = { msg, idx -> viewModel.votePoll(item.chat.id, msg, idx) },
                    onSetReplyTarget = viewModel::setReplyTarget,
                    onSetEditingMessage = viewModel::setEditingMessage,
                    onToggleStar = viewModel::toggleStarMessage,
                    onSetDisappearingTimer = { duration -> viewModel.setDisappearingTimer(item.chat.id, duration) },
                    onTranslateMessage = viewModel::translateMessage,
                    onClearTranslation = viewModel::clearTranslation,
                    onSummarizeChat = viewModel::summarizeActiveChat,
                    onDismissSummary = viewModel::dismissAiSummary,
                    onFetchSmartReplies = viewModel::fetchSmartReplies,
                    onRewriteWithVibe = viewModel::rewriteDraftWithVibe,
                    onMarkRead = { msgId -> viewModel.markMessageRead(item.chat.id, msgId) },
                    onReact = { msgId, emoji -> viewModel.reactToMessage(item.chat.id, msgId, emoji) },
                    onDeleteMessage = { msgId -> viewModel.deleteMessage(item.chat.id, msgId) },
                    onStartCall = { type ->
                        item.peerProfile?.let { peer ->
                            viewModel.startOutgoingCall(peer.userId, peer.displayName, type)
                        }
                    }
                )
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!isExpanded) {
                            LiquidGlassBottomBar(
                                destinations = navDestinations,
                                selectedIndex = MainTab.entries.indexOf(currentTab),
                                onSelect = { index -> currentTab = MainTab.entries[index] }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isExpanded) {
                            NavigationRail(
                                containerColor = if (isDarkTheme) Color(0x8A08172E) else Color(0xB8FFFFFF)
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = tab == currentTab
                                    val label = when (tab) {
                                        MainTab.CHATS -> strings.tabChats
                                        MainTab.UPDATES -> strings.tabUpdates
                                        MainTab.CALLS -> strings.tabCalls
                                        MainTab.SETTINGS -> strings.tabSettings
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = { Icon(tabIcon(tab, selected), contentDescription = label) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                                    )
                                }
                            }
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (currentTab) {
                                MainTab.CHATS -> {
                                    if (isExpanded) {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            Box(modifier = Modifier.width(340.dp).fillMaxHeight()) {
                                                ChatsTabScreen(
                                                    currentUserId = currentUserId,
                                                    myHandle = myHandle,
                                                    chatsState = chatsState,
                                                    directoryState = directoryState,
                                                    searchQuery = searchQuery,
                                                    chatFilter = chatFilter,
                                                    selectedChatId = selectedChatId,
                                                    onSearchChange = viewModel::setSearchQuery,
                                                    onFilterChange = viewModel::setChatFilter,
                                                    onChatSelected = viewModel::selectChat,
                                                    onTogglePinChat = viewModel::togglePinChat,
                                                    onStartDirectChat = viewModel::startDirectChat,
                                                    onCreateGroupChat = viewModel::createGroupChat
                                                )
                                            }
                                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                                val active = selectedChatItem
                                                if (active != null) {
                                                    ChatDetailScreen(
                                                        currentUserId = currentUserId,
                                                        chatItem = active,
                                                        messagesState = messagesState,
                                                        replyTarget = replyTarget,
                                                        editingMessage = editingMessage,
                                                        translations = translations,
                                                        autoTranslateLanguage = autoTranslateLanguage,
                                                        aiSummaryState = aiSummaryState,
                                                        smartReplies = smartReplies,
                                                        isGeneratingReplies = isGeneratingReplies,
                                                        isRewritingVibe = isRewritingVibe,
                                                        starredMessageIds = starredMessageIds,
                                                        safetyNumber = viewModel.computeSafetyNumber(active.peerProfile),
                                                        showBackButton = false,
                                                        onBack = { viewModel.selectChat(null) },
                                                        onSendMessage = { text, type, meta, viewOnce ->
                                                            viewModel.sendMessage(text, type, meta, viewOnce)
                                                        },
                                                        onSendPoll = viewModel::sendPoll,
                                                        onVotePoll = { msg, idx -> viewModel.votePoll(active.chat.id, msg, idx) },
                                                        onSetReplyTarget = viewModel::setReplyTarget,
                                                        onSetEditingMessage = viewModel::setEditingMessage,
                                                        onToggleStar = viewModel::toggleStarMessage,
                                                        onSetDisappearingTimer = { duration -> viewModel.setDisappearingTimer(active.chat.id, duration) },
                                                        onTranslateMessage = viewModel::translateMessage,
                                                        onClearTranslation = viewModel::clearTranslation,
                                                        onSummarizeChat = viewModel::summarizeActiveChat,
                                                        onDismissSummary = viewModel::dismissAiSummary,
                                                        onFetchSmartReplies = viewModel::fetchSmartReplies,
                                                        onRewriteWithVibe = viewModel::rewriteDraftWithVibe,
                                                        onMarkRead = { msgId -> viewModel.markMessageRead(active.chat.id, msgId) },
                                                        onReact = { msgId, emoji -> viewModel.reactToMessage(active.chat.id, msgId, emoji) },
                                                        onDeleteMessage = { msgId -> viewModel.deleteMessage(active.chat.id, msgId) },
                                                        onStartCall = { type ->
                                                            active.peerProfile?.let { peer ->
                                                                viewModel.startOutgoingCall(peer.userId, peer.displayName, type)
                                                            }
                                                        }
                                                    )
                                                } else {
                                                    EmptyStateView(
                                                        icon = Icons.Filled.Lock,
                                                        title = "GlobalChat Desktop",
                                                        subtitle = strings.desktopEmptySubtitle
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        ChatsTabScreen(
                                            currentUserId = currentUserId,
                                            myHandle = myHandle,
                                            chatsState = chatsState,
                                            directoryState = directoryState,
                                            searchQuery = searchQuery,
                                            chatFilter = chatFilter,
                                            selectedChatId = selectedChatId,
                                            onSearchChange = viewModel::setSearchQuery,
                                            onFilterChange = viewModel::setChatFilter,
                                            onChatSelected = viewModel::selectChat,
                                            onTogglePinChat = viewModel::togglePinChat,
                                            onStartDirectChat = viewModel::startDirectChat,
                                            onCreateGroupChat = viewModel::createGroupChat
                                        )
                                    }
                                }
                                MainTab.UPDATES -> UpdatesTabScreen(
                                    currentUserId = currentUserId,
                                    myDisplayName = (myProfileState as? UiState.Success)?.data?.displayName ?: displayName,
                                    availableContacts = availablePeers,
                                    defaultPrivacyMode = defaultStatusPrivacy,
                                    statusesState = statusesState,
                                    onPostStatus = viewModel::postStatus,
                                    onMarkViewed = viewModel::markStatusViewed,
                                    onDeleteStatus = viewModel::deleteStatus
                                )
                                MainTab.CALLS -> CallsTabScreen(
                                    currentUserId = currentUserId,
                                    callsState = callsState,
                                    directoryState = directoryState,
                                    onStartCall = { peerId, peerName, callType ->
                                        viewModel.startOutgoingCall(peerId, peerName, callType)
                                    }
                                )
                                MainTab.SETTINGS -> SettingsTabScreen(
                                    myProfileState = myProfileState,
                                    myHandle = myHandle,
                                    fallbackName = displayName,
                                    fallbackEmail = email,
                                    myFingerprint = myFingerprint,
                                    themeMode = themeMode,
                                    appLanguage = appLanguage,
                                    autoTranslateLanguage = autoTranslateLanguage,
                                    defaultStatusPrivacy = defaultStatusPrivacy,
                                    onSaveProfile = viewModel::updateProfile,
                                    onUpdatePrivacy = viewModel::updatePrivacySettings,
                                    onDefaultStatusPrivacyChange = viewModel::setDefaultStatusPrivacy,
                                    onAppLanguageChange = viewModel::setAppLanguage,
                                    onAutoTranslateChange = viewModel::setAutoTranslateLanguage,
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onSignOut = {
                                        performSignOut(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            beforeAuthSignOut = { viewModel.markOfflineBeforeSignOut() }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    incomingCall?.let { call ->
        IncomingCallDialog(
            call = call,
            onAccept = { viewModel.answerIncomingCall(call) },
            onDecline = { viewModel.declineIncomingCall(call) }
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.CHATS -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
    MainTab.UPDATES -> if (selected) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge
    MainTab.CALLS -> if (selected) Icons.Filled.Call else Icons.Outlined.Call
    MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
