package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.LocalAppStrings
import com.example.data.PublicProfile
import com.example.data.StatusPrivacyMode
import com.example.data.StatusUpdate
import com.example.data.UiState
import com.example.data.shareStatusText
import com.example.ui.components.ContactAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Mint400

private val statusSwatches = listOf(
    "#0B254B" to Color(0xFF0B254B),
    "#0D5C63" to Color(0xFF0D5C63),
    "#3730A3" to Color(0xFF3730A3),
    "#86198F" to Color(0xFF86198F),
    "#9A3412" to Color(0xFF9A3412),
    "#1E293B" to Color(0xFF1E293B)
)

@Composable
fun UpdatesTabScreen(
    currentUserId: String,
    myDisplayName: String,
    availableContacts: List<PublicProfile>,
    defaultPrivacyMode: StatusPrivacyMode,
    statusesState: UiState<List<StatusUpdate>>,
    onPostStatus: (String, String, StatusPrivacyMode, List<String>, List<String>) -> Unit,
    onMarkViewed: (StatusUpdate) -> Unit,
    onDeleteStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var showComposer by remember { mutableStateOf(false) }
    var viewingStatus by remember { mutableStateOf<StatusUpdate?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showComposer = true },
                shape = CircleShape,
                containerColor = Cyan400,
                contentColor = Color(0xFF041022),
                modifier = Modifier.testTag("new_status_fab")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "Post status update")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.updatesTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                GlassPill(height = 32.dp) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Mint400, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = defaultPrivacyMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // My Status Glass Card
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clickable { showComposer = true }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        ContactAvatar(name = myDisplayName, size = 54.dp)
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Cyan400, Mint400)))
                                .border(2.dp, Color(0xFF0A1D38), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color(0xFF041022),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.myStatus, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Share a 24h status with custom privacy controls",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = strings.recentUpdates,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            when (statusesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Cyan400)
                }
                is UiState.Error -> EmptyStateView(
                    icon = Icons.Filled.DonutLarge,
                    title = "Couldn't load updates",
                    subtitle = statusesState.message
                )
                is UiState.Success -> {
                    if (statusesState.data.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Filled.DonutLarge,
                            title = "No status updates yet",
                            subtitle = "Choose who sees your 24h status (Everyone, Contacts, Except, or Only Share With)!"
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(statusesState.data, key = { it.id }) { status ->
                                val seen = currentUserId in status.viewerUids || status.userId == currentUserId
                                val mode = StatusPrivacyMode.fromWire(status.privacyMode)
                                GlassCard(
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onMarkViewed(status)
                                            viewingStatus = status
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ContactAvatar(
                                            name = status.authorName,
                                            showStatusRing = !seen,
                                            size = 50.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = if (status.userId == currentUserId) "You" else status.authorName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (status.userId == currentUserId && mode != StatusPrivacyMode.EVERYONE) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Icon(
                                                        Icons.Filled.Lock,
                                                        contentDescription = mode.label,
                                                        tint = Cyan400,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = status.caption,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = { shareStatusText(context, status.authorName, status.caption) }
                                        ) {
                                            Icon(
                                                Icons.Filled.Share,
                                                contentDescription = "Share status",
                                                tint = Cyan400,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = formatChatTimestamp(status.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (status.userId == currentUserId) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Filled.Visibility,
                                                        contentDescription = "Views",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        text = "${status.viewerUids.size}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        var caption by remember { mutableStateOf("") }
        var selectedHex by remember { mutableStateOf(statusSwatches.first().first) }
        var selectedPrivacy by remember { mutableStateOf(defaultPrivacyMode) }
        val chosenUids = remember { mutableStateListOf<String>() }
        val previewColor = statusSwatches.firstOrNull { it.first == selectedHex }?.second ?: Color(0xFF0B254B)

        AlertDialog(
            onDismissRequest = { showComposer = false },
            title = { Text("Share Status Update") },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(previewColor, previewColor.copy(alpha = 0.72f))))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = caption.ifBlank { "Your status preview..." },
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = caption,
                            onValueChange = { caption = it.take(400) },
                            placeholder = { Text("Share a thought with the world...") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("status_caption_input")
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            statusSwatches.forEach { (hex, color) ->
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (hex == selectedHex) 3.dp else 1.dp,
                                            color = if (hex == selectedHex) Cyan400 else Color.White.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                        .clickable { selectedHex = hex }
                                )
                            }
                        }
                    }
                    item {
                        Text(
                            "Status Privacy",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(StatusPrivacyMode.entries) { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPrivacy = mode
                                    chosenUids.clear()
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedPrivacy == mode,
                                onClick = {
                                    selectedPrivacy = mode
                                    chosenUids.clear()
                                }
                            )
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(mode.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (selectedPrivacy == StatusPrivacyMode.ONLY || selectedPrivacy == StatusPrivacyMode.EXCEPT) {
                        item {
                            Text(
                                text = if (selectedPrivacy == StatusPrivacyMode.ONLY) "Select who can view:" else "Select who to hide from:",
                                style = MaterialTheme.typography.labelMedium,
                                color = Cyan400
                            )
                        }
                        items(availableContacts, key = { it.userId }) { contact ->
                            val checked = contact.userId in chosenUids
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) chosenUids.remove(contact.userId)
                                        else chosenUids.add(contact.userId)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it && !checked) chosenUids.add(contact.userId)
                                        if (!it) chosenUids.remove(contact.userId)
                                    }
                                )
                                Text(contact.displayName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val allowed = if (selectedPrivacy == StatusPrivacyMode.ONLY) chosenUids.toList() else emptyList()
                        val excluded = if (selectedPrivacy == StatusPrivacyMode.EXCEPT) chosenUids.toList() else emptyList()
                        onPostStatus(caption, selectedHex, selectedPrivacy, allowed, excluded)
                        showComposer = false
                    },
                    enabled = caption.isNotBlank() && (selectedPrivacy != StatusPrivacyMode.ONLY || chosenUids.isNotEmpty()),
                    modifier = Modifier.testTag("post_status_button")
                ) {
                    Text("Post")
                }
            },
            dismissButton = {
                TextButton(onClick = { showComposer = false }) { Text("Cancel") }
            }
        )
    }

    viewingStatus?.let { status ->
        StoryViewerDialog(
            status = status,
            isMine = status.userId == currentUserId,
            onShare = { shareStatusText(context, status.authorName, status.caption) },
            onDismiss = { viewingStatus = null },
            onDelete = {
                onDeleteStatus(status.id)
                viewingStatus = null
            }
        )
    }
}

@Composable
private fun StoryViewerDialog(
    status: StatusUpdate,
    isMine: Boolean,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val progress = remember(status.id) { Animatable(0f) }
    val bgColor = remember(status.backgroundHex) {
        statusSwatches.firstOrNull { it.first.equals(status.backgroundHex, ignoreCase = true) }?.second
            ?: Color(0xFF0B254B)
    }
    val mode = StatusPrivacyMode.fromWire(status.privacyMode)

    LaunchedEffect(status.id) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 5500, easing = LinearEasing))
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgColor, Color(0xFF040A17))))
                .clickable(onClick = onDismiss)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.align(Alignment.TopCenter)) {
                LinearProgressIndicator(
                    progress = { progress.value },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ContactAvatar(name = status.authorName, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(status.authorName, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            "${formatChatTimestamp(status.createdAt)} • ${mode.label}",
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, contentDescription = "Share status", tint = Color.White)
                    }
                    if (isMine) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete status", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close status", tint = Color.White)
                    }
                }
            }

            Text(
                text = status.caption,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )

            if (isMine) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${status.viewerUids.size} views", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
