package com.example.webrtc

import android.content.Context
import android.media.AudioManager
import android.util.Log
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

/**
 * Manages a real WebRTC peer-to-peer audio/video session using Stream WebRTC Android (`org.webrtc.*`).
 * Uses public Google STUN servers for NAT traversal; replace/extend with your TURN server credentials
 * in production deployments for restrictive symmetric NAT networks.
 */
class WebRtcCallManager(
    context: Context,
    private val onLocalIceCandidate: (IceCandidate) -> Unit,
    private val onRemoteVideoTrack: (VideoTrack) -> Unit,
    private val onConnectionStateChanged: (PeerConnection.IceConnectionState) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val eglBase: EglBase = EglBase.create()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var isInitialized = false

    private var activeVideoTrack: VideoTrack? = null

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
    )

    private fun ensureFactory() {
        if (isInitialized) return
        val initOptions = PeerConnectionFactory.InitializationOptions.builder(appContext)
            .setEnableInternalTracer(false)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(initOptions)

        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
        isInitialized = true
    }

    fun startLocalSession(isVideo: Boolean, localRenderer: SurfaceViewRenderer? = null) {
        try {
            ensureFactory()
            val pcf = factory ?: return
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            }

            peerConnection?.close()
            peerConnection = pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                    state?.let { onConnectionStateChanged(it) }
                }
                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidate(candidate: IceCandidate?) {
                    candidate?.let { onLocalIceCandidate(it) }
                }
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
                override fun onAddStream(stream: MediaStream?) {
                    stream?.videoTracks?.firstOrNull()?.let { onRemoteVideoTrack(it) }
                }
                override fun onRemoveStream(stream: MediaStream?) = Unit
                override fun onDataChannel(channel: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        onRemoteVideoTrack(track)
                    }
                }
            })

            // Audio track
            val audioConstraints = MediaConstraints()
            audioSource = pcf.createAudioSource(audioConstraints)
            localAudioTrack = pcf.createAudioTrack("cipher_audio_0", audioSource)
            localAudioTrack?.setEnabled(true)
            peerConnection?.addTrack(localAudioTrack, listOf("cipher_stream"))

            // Audio routing
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = isVideo

            // Video track if requested
            if (isVideo) {
                val capturer = createCameraCapturer()
                if (capturer != null) {
                    videoCapturer = capturer
                    surfaceTextureHelper = SurfaceTextureHelper.create("CipherCaptureThread", eglBase.eglBaseContext)
                    videoSource = pcf.createVideoSource(capturer.isScreencast)
                    capturer.initialize(surfaceTextureHelper, appContext, videoSource!!.capturerObserver)
                    capturer.startCapture(640, 480, 24)
                    val track = pcf.createVideoTrack("cipher_video_0", videoSource)
                    track.setEnabled(true)
                    activeVideoTrack = track
                    localRenderer?.let { track.addSink(it) }
                    peerConnection?.addTrack(track, listOf("cipher_stream"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize WebRTC local session", e)
        }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        activeVideoTrack?.addSink(renderer)
    }

    fun createOffer(onOfferCreated: (SessionDescription) -> Unit, onError: (String) -> Unit) {
        val pc = peerConnection ?: run {
            onError("PeerConnection not initialized")
            return
        }
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", (activeVideoTrack != null).toString()))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) {
                    onError("Offer SDP was null")
                    return
                }
                pc.setLocalDescription(SimpleSdpObserver(), sdp)
                onOfferCreated(sdp)
            }
            override fun onCreateFailure(error: String?) {
                onError(error ?: "Failed to create offer")
            }
        }, constraints)
    }

    fun createAnswerFromOffer(
        offerSdp: String,
        onAnswerCreated: (SessionDescription) -> Unit,
        onError: (String) -> Unit
    ) {
        val pc = peerConnection ?: run {
            onError("PeerConnection not initialized")
            return
        }
        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", (activeVideoTrack != null).toString()))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        if (answer == null) {
                            onError("Answer SDP was null")
                            return
                        }
                        pc.setLocalDescription(SimpleSdpObserver(), answer)
                        onAnswerCreated(answer)
                    }
                    override fun onCreateFailure(error: String?) {
                        onError(error ?: "Failed to create answer")
                    }
                }, constraints)
            }
            override fun onSetFailure(error: String?) {
                onError(error ?: "Failed to set remote offer")
            }
        }, remoteOffer)
    }

    fun setRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        if (pc.remoteDescription != null) return
        val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(SimpleSdpObserver(), remoteAnswer)
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        try {
            peerConnection?.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex, candidate))
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring ICE candidate error: ${e.message}")
        }
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        activeVideoTrack?.setEnabled(enabled)
    }

    fun setSpeakerEnabled(enabled: Boolean) {
        audioManager.isSpeakerphoneOn = enabled
    }

    fun switchCamera() {
        videoCapturer?.switchCamera(null)
    }

    fun dispose() {
        try {
            videoCapturer?.stopCapture()
        } catch (_: Exception) {
        }
        try {
            videoCapturer?.dispose()
            videoCapturer = null
            surfaceTextureHelper?.dispose()
            surfaceTextureHelper = null
            activeVideoTrack?.dispose()
            activeVideoTrack = null
            localAudioTrack?.dispose()
            localAudioTrack = null
            videoSource?.dispose()
            videoSource = null
            audioSource?.dispose()
            audioSource = null
            peerConnection?.close()
            peerConnection?.dispose()
            peerConnection = null
            factory?.dispose()
            factory = null
            audioManager.mode = AudioManager.MODE_NORMAL
            eglBase.release()
        } catch (e: Exception) {
            Log.w(TAG, "WebRTC dispose warning: ${e.message}")
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(appContext)
        val frontCamera = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
        if (frontCamera != null) {
            return enumerator.createCapturer(frontCamera, null)
        }
        val backCamera = enumerator.deviceNames.firstOrNull { enumerator.isBackFacing(it) }
        return backCamera?.let { enumerator.createCapturer(it, null) }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(p0: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(p0: String?) = Unit
        override fun onSetFailure(p0: String?) = Unit
    }

    private companion object {
        const val TAG = "WebRtcCallManager"
    }
}
