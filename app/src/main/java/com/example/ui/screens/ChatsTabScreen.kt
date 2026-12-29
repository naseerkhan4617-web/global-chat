package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatListItem
import com.example.data.DisappearingDuration
import com.example.data.LocalAppStrings
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.data.shareGlobalChatInvite
import com.example.ui.ChatFilter
import com.example.ui.components.ContactAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Mint400

@Composable
fun ChatsTabScreen(
    currentUserId: String,
    myHandle: String?,
    chatsState: UiState<List<ChatListItem>>,
    directoryState: UiState<List<PublicProfile>>,
    searchQuery: String,
    chatFilter: ChatFilter,
    selectedChatId: String?,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ChatFilter) -> Unit,
    onChatSelected: (String) -> Unit,
    onTogglePinChat: (String) -> Unit,
    onStartDirectChat: (PublicProfile) -> Unit,
    onCreateGroupChat: (String, List<PublicProfile>) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }

    val availableContacts = remember(directoryState, currentUserId) {
        (directoryState as? UiState.Success)?.data?.filter { it.userId != currentUserId } ?: emptyList()
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(
                    shape = CircleShape,
                    elevated = true,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { showNewGroupDialog = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("new_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GroupAdd,
                            contentDescription = "New encrypted group",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                FloatingActionButton(
                    onClick = { showNewChatDialog = true },
                    shape = CircleShape,
                    containerColor = Cyan400,
                    contentColor = Color(0xFF041022),
                    modifier = Modifier.testTag("new_chat_fab")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddComment,
                        contentDescription = "Start new chat"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Liquid Glass Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.globalchat_icon_fg),
                        contentDescription = "GlobalChat logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(11.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                GlassPill(
                    onClick = {
                        shareGlobalChatInvite(context, myHandle, strings.shareInviteText)
                    },
                    height = 40.dp,
                    modifier = Modifier.testTag("invite_friends_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = strings.inviteFriends,
                            tint = Mint400,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.inviteFriends,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Glass Search Pill
            GlassCard(
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            strings.searchChatsPlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chats_search_input")
                )
            }

            // Filter Pills
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ChatFilter.entries) { filter ->
                    val label = when (filter) {
                        ChatFilter.ALL -> strings.filterAll
                        ChatFilter.DIRECT -> strings.filterDirect
                        ChatFilter.GROUPS -> strings.filterGroups
                        ChatFilter.PINNED -> strings.filterPinned
                    }
                    val selected = filter == chatFilter
                    GlassPill(
                        selected = selected,
                        onClick = { onFilterChange(filter) },
                        height = 38.dp,
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            when (chatsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Cyan400)
                }
                is UiState.Error -> EmptyStateView(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    title = "Couldn't load chats",
                    subtitle = chatsState.message
                )
                is UiState.Success -> {
                    if (chatsState.data.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            title = if (searchQuery.isNotBlank()) "No matching chats" else strings.emptyChatsTitle,
                            subtitle = if (searchQuery.isNotBlank()) {
                                "Try a different search or filter."
                            } else {
                                strings.emptyChatsSubtitle
                            },
                            action = {
                                if (searchQuery.isBlank()) {
                                    Button(onClick = { showNewChatDialog = true }) {
                                        Text(strings.findContact)
                                    }
                                }
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 4.dp,
                                bottom = 104.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(chatsState.data, key = { it.chat.id }) { item ->
                                ChatRowGlassItem(
                                    item = item,
                                    selected = item.chat.id == selectedChatId,
                                    onClick = { onChatSelected(item.chat.id) },
                                    onLongClick = { onTogglePinChat(item.chat.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewChatDialog) {
        NewDirectChatDialog(
            contacts = availableContacts,
            title = strings.newEncryptedChat,
            onDismiss = { showNewChatDialog = false },
            onSelectContact = { peer ->
                showNewChatDialog = false
                onStartDirectChat(peer)
            }
        )
    }

    if (showNewGroupDialog) {
        NewGroupChatDialog(
            contacts = availableContacts,
            onDismiss = { showNewGroupDialog = false },
            onCreateGroup = { title, peers ->
                showNewGroupDialog = false
                onCreateGroupChat(title, peers)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRowGlassItem(
    item: ChatListItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val disappearingActive = DisappearingDuration.fromWire(item.chat.disappearingDuration) != DisappearingDuration.OFF
    GlassCard(
        shape = RoundedCornerShape(22.dp),
        elevated = selected,
        tintOverride = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else null,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("chat_item_${item.chat.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatar(
                name = item.displayTitle,
                photoUrl = item.peerProfile?.photoUrl,
                isGroup = item.chat.isGroupChat,
                online = item.peerProfile?.online == true,
                size = 52.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = item.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "End-to-end encrypted",
                            tint = Mint400,
                            modifier = Modifier.size(13.dp)
                        )
                        if (disappearingActive) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = "Disappearing messages active",
                                tint = Cyan400,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = formatChatTimestamp(item.lastTimestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.unreadHint) Cyan400 else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.lastPreview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.pinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned chat",
                            tint = Cyan400,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewDirectChatDialog(
    contacts: List<PublicProfile>,
    title: String,
    onDismiss: () -> Unit,
    onSelectContact: (PublicProfile) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (contacts.isEmpty()) {
                Text(
                    "No other discoverable GlobalChat users yet. Share your @handle invite link so friends anywhere on Earth can join!",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(contacts, key = { it.userId }) { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectContact(contact) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ContactAvatar(
                                name = contact.displayName,
                                photoUrl = contact.photoUrl,
                                online = contact.online,
                                size = 44.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.displayName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "@${contact.handle} • ${contact.about}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun NewGroupChatDialog(
    contacts: List<PublicProfile>,
    onDismiss: () -> Unit,
    onCreateGroup: (String, List<PublicProfile>) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Encrypted Group") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it.take(80) },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input")
                )
                Spacer(Modifier.height(12.dp))
                if (contacts.isEmpty()) {
                    Text(
                        "At least one other discoverable contact is needed to form an encrypted group.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "Select members",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(modifier = Modifier.height(180.dp)) {
                        items(contacts, key = { it.userId }) { contact ->
                            val checked = contact.userId in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedIds.remove(contact.userId)
                                        else selectedIds.add(contact.userId)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it && !checked) selectedIds.add(contact.userId)
                                        if (!it) selectedIds.remove(contact.userId)
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(contact.displayName, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "@${contact.handle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = contacts.filter { it.userId in selectedIds }
                    onCreateGroup(groupName, chosen)
                },
                enabled = groupName.isNotBlank() && selectedIds.isNotEmpty(),
                modifier = Modifier.testTag("create_group_confirm")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
