package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.CallSession
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.IceCandidateDoc
import com.example.ui.ActiveCallUiState
import com.example.ui.components.ContactAvatar
import com.example.ui.components.formatCallDuration
import com.example.ui.theme.CallCoral
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Emerald950
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.Mint400
import com.example.webrtc.WebRtcCallManager
import kotlinx.coroutines.delay
import org.webrtc.PeerConnection
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun IncomingCallDialog(
    call: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val isVideo = CallType.fromWire(call.callType) == CallType.VIDEO
    AlertDialog(
        onDismissRequest = onDecline,
        icon = {
            Icon(
                imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(if (isVideo) "Incoming Video Call" else "Incoming Voice Call")
        },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ContactAvatar(name = call.callerName, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(call.callerName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Encrypted WebRTC Peer-to-Peer",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("accept_call_button")
            ) {
                Text("Answer")
            }
        },
        dismissButton = {
            Button(
                onClick = onDecline,
                colors = ButtonDefaults.buttonColors(containerColor = CallCoral, contentColor = Color.White),
                modifier = Modifier.testTag("decline_call_button")
            ) {
                Text("Decline")
            }
        }
    )
}

@Composable
fun ActiveCallScreen(
    currentUserId: String,
    activeCall: ActiveCallUiState,
    remoteSession: CallSession?,
    iceCandidates: List<IceCandidateDoc>,
    onPublishOffer: (String, String) -> Unit,
    onPublishAnswer: (String, String) -> Unit,
    onPublishIceCandidate: (String, List<String>, String, Int, String) -> Unit,
    onEndCall: (Int) -> Unit,
    onCallClosedRemotely: () -> Unit
) {
    BackHandler { onEndCall(0) }

    val context = LocalContext.current
    val isVideo = activeCall.callType == CallType.VIDEO
    val requiredPermissions = remember(isVideo) {
        if (isVideo) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    var permissionsGranted by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        permissionsGranted = grants.values.all { it }
        permissionDeniedNote = !permissionsGranted
    }

    LaunchedEffect(Unit) {
        if (!permissionsGranted) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    var connectionLabel by remember { mutableStateOf(if (activeCall.outgoing) "Calling..." else "Connecting...") }
    var isConnected by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(isVideo) }
    var isCameraOn by remember { mutableStateOf(isVideo) }
    var remoteVideoTrack by remember { mutableStateOf<VideoTrack?>(null) }
    val appliedCandidateIds = remember { mutableSetOf<String>() }
    var offerSent by remember { mutableStateOf(false) }
    var answerSent by remember { mutableStateOf(false) }
    var remoteAnswerApplied by remember { mutableStateOf(false) }

    val callManager = remember(activeCall.callId) {
        WebRtcCallManager(
            context = context,
            onLocalIceCandidate = { cand ->
                onPublishIceCandidate(
                    activeCall.callId,
                    activeCall.memberUids,
                    cand.sdpMid ?: "0",
                    cand.sdpMLineIndex,
                    cand.sdp
                )
            },
            onRemoteVideoTrack = { track ->
                remoteVideoTrack = track
            },
            onConnectionStateChanged = { state ->
                when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        isConnected = true
                        connectionLabel = "Connected • P2P"
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        connectionLabel = "Connection lost"
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        connectionLabel = "Reconnecting..."
                    }
                    else -> Unit
                }
            }
        )
    }

    DisposableEffect(callManager) {
        onDispose {
            callManager.dispose()
        }
    }

    // Start local WebRTC session once permissions are granted
    LaunchedEffect(permissionsGranted, activeCall.callId) {
        if (!permissionsGranted) return@LaunchedEffect
        callManager.startLocalSession(isVideo = isVideo)
        if (activeCall.outgoing && !offerSent) {
            offerSent = true
            callManager.createOffer(
                onOfferCreated = { sdp ->
                    onPublishOffer(activeCall.callId, sdp.description)
                },
                onError = { err -> connectionLabel = err }
            )
        }
    }

    // Apply incoming offer (callee) or incoming answer (caller)
    LaunchedEffect(remoteSession?.offerSdp, remoteSession?.answerSdp, remoteSession?.status, permissionsGranted) {
        if (remoteSession == null) return@LaunchedEffect
        val status = CallStatus.fromWire(remoteSession.status)
        if (status.terminal) {
            onCallClosedRemotely()
            return@LaunchedEffect
        }
        if (!permissionsGranted) return@LaunchedEffect

        if (!activeCall.outgoing && !answerSent) {
            val offerSdp = remoteSession.offerSdp ?: activeCall.initialOfferSdp
            if (!offerSdp.isNullOrBlank()) {
                answerSent = true
                callManager.createAnswerFromOffer(
                    offerSdp = offerSdp,
                    onAnswerCreated = { answer ->
                        onPublishAnswer(activeCall.callId, answer.description)
                    },
                    onError = { err -> connectionLabel = err }
                )
            }
        }
        if (activeCall.outgoing && !remoteAnswerApplied && !remoteSession.answerSdp.isNullOrBlank()) {
            remoteAnswerApplied = true
            callManager.setRemoteAnswer(remoteSession.answerSdp)
        }
    }

    // Feed remote trickle ICE candidates into PeerConnection
    LaunchedEffect(iceCandidates.size, permissionsGranted) {
        if (!permissionsGranted) return@LaunchedEffect
        iceCandidates.forEach { cand ->
            if (cand.senderId != currentUserId && appliedCandidateIds.add(cand.id)) {
                callManager.addRemoteIceCandidate(
                    sdpMid = cand.sdpMid,
                    sdpMLineIndex = cand.sdpMLineIndex.toInt(),
                    candidate = cand.candidate
                )
            }
        }
    }

    // Call timer once connected
    LaunchedEffect(isConnected) {
        if (isConnected) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Emerald900, Emerald950)))
    ) {
        // Remote Video surface if video track is active
        if (isVideo && remoteVideoTrack != null) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(callManager.eglBase.eglBaseContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        remoteVideoTrack?.addSink(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Local Camera PiP preview
        if (isVideo && permissionsGranted && isCameraOn) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 80.dp, end = 16.dp)
                    .size(width = 108.dp, height = 152.dp)
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            init(callManager.eglBase.eglBaseContext, null)
                            setMirror(true)
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                            callManager.attachLocalRenderer(this)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Caller header info
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 48.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isVideo || remoteVideoTrack == null) {
                Spacer(Modifier.height(48.dp))
                ContactAvatar(name = activeCall.peerName, size = 108.dp)
                Spacer(Modifier.height(22.dp))
            }
            Text(
                text = activeCall.peerName,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isConnected) formatCallDuration(elapsedSeconds.toLong()) else connectionLabel,
                fontFamily = if (isConnected) JetBrainsMono else null,
                style = MaterialTheme.typography.titleMedium,
                color = Mint400
            )
            if (permissionDeniedNote) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    color = CallCoral.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Grant Microphone${if (isVideo) " & Camera" else ""} permission to connect media.",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Bottom call controls bar
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = Color.Black.copy(alpha = 0.45f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlCircle(
                    icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    contentDescription = if (isMuted) "Unmute microphone" else "Mute microphone",
                    active = isMuted,
                    onClick = {
                        isMuted = !isMuted
                        callManager.setMuted(isMuted)
                    }
                )
                CallControlCircle(
                    icon = Icons.Filled.VolumeUp,
                    contentDescription = "Toggle speakerphone",
                    active = isSpeakerOn,
                    onClick = {
                        isSpeakerOn = !isSpeakerOn
                        callManager.setSpeakerEnabled(isSpeakerOn)
                    }
                )
                if (isVideo) {
                    CallControlCircle(
                        icon = if (isCameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        contentDescription = if (isCameraOn) "Turn off camera" else "Turn on camera",
                        active = !isCameraOn,
                        onClick = {
                            isCameraOn = !isCameraOn
                            callManager.setCameraEnabled(isCameraOn)
                        }
                    )
                    CallControlCircle(
                        icon = Icons.Filled.Cameraswitch,
                        contentDescription = "Switch camera",
                        active = false,
                        onClick = { callManager.switchCamera() }
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = CallCoral,
                    modifier = Modifier.size(62.dp)
                ) {
                    IconButton(
                        onClick = { onEndCall(elapsedSeconds) },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("end_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "End call",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (active) Color.White else Color.White.copy(alpha = 0.16f),
        modifier = Modifier.size(52.dp)
    ) {
        IconButton(onClick = onClick, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Emerald950 else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
