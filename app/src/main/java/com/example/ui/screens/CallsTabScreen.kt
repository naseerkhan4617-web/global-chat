package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CallSession
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.LocalAppStrings
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.ui.components.ContactAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.formatCallDuration
import com.example.ui.components.formatChatTimestamp
import com.example.ui.theme.CallCoral
import com.example.ui.theme.Cyan400

@Composable
fun CallsTabScreen(
    currentUserId: String,
    callsState: UiState<List<CallSession>>,
    directoryState: UiState<List<PublicProfile>>,
    onStartCall: (peerId: String, peerName: String, callType: CallType) -> Unit
) {
    val strings = LocalAppStrings.current
    var showNewCallDialog by remember { mutableStateOf(false) }

    val contacts = remember(directoryState, currentUserId) {
        (directoryState as? UiState.Success)?.data?.filter { it.userId != currentUserId } ?: emptyList()
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewCallDialog = true },
                shape = CircleShape,
                containerColor = Cyan400,
                contentColor = Color(0xFF041022),
                modifier = Modifier.testTag("new_call_fab")
            ) {
                Icon(Icons.Filled.AddIcCall, contentDescription = "Start new call")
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
                    strings.callsTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                GlassPill(height = 32.dp) {
                    Text(
                        text = "WebRTC HD",
                        style = MaterialTheme.typography.labelSmall,
                        color = Cyan400,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            when (callsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Cyan400)
                }
                is UiState.Error -> EmptyStateView(
                    icon = Icons.Filled.Call,
                    title = "Couldn't load call log",
                    subtitle = callsState.message
                )
                is UiState.Success -> {
                    if (callsState.data.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Filled.Call,
                            title = "No calls yet",
                            subtitle = "Place crystal-clear peer-to-peer WebRTC voice or video calls with any GlobalChat user worldwide.",
                            action = {
                                Button(onClick = { showNewCallDialog = true }) {
                                    Text(strings.placeACall)
                                }
                            }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                bottom = 104.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(callsState.data, key = { it.id }) { call ->
                                CallLogGlassRow(
                                    call = call,
                                    currentUserId = currentUserId,
                                    onRedial = { type ->
                                        val peerId = if (call.callerId == currentUserId) call.calleeId else call.callerId
                                        val peerName = if (call.callerId == currentUserId) call.calleeName else call.callerName
                                        onStartCall(peerId, peerName, type)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCallDialog) {
        AlertDialog(
            onDismissRequest = { showNewCallDialog = false },
            title = { Text("Start WebRTC Call") },
            text = {
                if (contacts.isEmpty()) {
                    Text(
                        "No other discoverable GlobalChat contacts yet. Invite a friend to place a live voice or video call!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(contacts, key = { it.userId }) { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ContactAvatar(name = contact.displayName, online = contact.online, size = 42.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = contact.displayName,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        showNewCallDialog = false
                                        onStartCall(contact.userId, contact.displayName, CallType.AUDIO)
                                    }
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = "Voice call ${contact.displayName}")
                                }
                                IconButton(
                                    onClick = {
                                        showNewCallDialog = false
                                        onStartCall(contact.userId, contact.displayName, CallType.VIDEO)
                                    }
                                ) {
                                    Icon(Icons.Filled.Videocam, contentDescription = "Video call ${contact.displayName}")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewCallDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun CallLogGlassRow(
    call: CallSession,
    currentUserId: String,
    onRedial: (CallType) -> Unit
) {
    val outgoing = call.callerId == currentUserId
    val peerName = if (outgoing) call.calleeName else call.callerName
    val status = CallStatus.fromWire(call.status)
    val callType = CallType.fromWire(call.callType)
    val missed = !outgoing && (status == CallStatus.MISSED || status == CallStatus.DECLINED)

    val dirIcon = when {
        missed -> Icons.AutoMirrored.Filled.CallMissed
        outgoing -> Icons.AutoMirrored.Filled.CallMade
        else -> Icons.AutoMirrored.Filled.CallReceived
    }
    val dirTint = if (missed) CallCoral else Cyan400

    GlassCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRedial(callType) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatar(name = peerName, size = 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (missed) CallCoral else MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(dirIcon, contentDescription = null, tint = dirTint, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    val durationLabel = if (call.durationSeconds > 0L) " • ${formatCallDuration(call.durationSeconds)}" else ""
                    Text(
                        text = "${if (outgoing) "Outgoing" else if (missed) "Missed" else "Incoming"} • ${formatChatTimestamp(call.createdAt)}$durationLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = { onRedial(callType) }) {
                Icon(
                    imageVector = if (callType == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                    contentDescription = "Redial $peerName",
                    tint = Cyan400
                )
            }
        }
    }
}
