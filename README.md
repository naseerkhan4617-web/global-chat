# GlobalChat — Worldwide Liquid Glass Messaging, AI Translation & WebRTC Calling

GlobalChat is a modern Android messaging app built with **Kotlin**, **Jetpack Compose (Material 3)**, an **iOS 27-inspired Liquid Glass** design system, **Firebase Auth, Cloud Firestore & Firebase AI Logic (Gemini)**, real **End-to-End Encryption (ECDH P-256 + HKDF-SHA256 + AES-256-GCM)**, and peer-to-peer **WebRTC voice & video calling** (`io.getstream:stream-webrtc-android`).

## Features
- **iOS 27 Liquid Glass Aesthetic**: Translucent frosted sapphire & pearlescent cards, luminous specular rim highlights, floating pill bottom navigation bar, and smooth cosmic aurora backdrops across both dark and light modes.
- **Built for Everyone Worldwide**:
  - **12 UI languages** with full **RTL layout mirroring** for Arabic and Urdu: English, Urdu, Hindi, Arabic, Russian, Turkish, Spanish, French, German, Portuguese, Chinese, and Japanese.
  - One-tap `@handle` copy and global invite sharing so anyone can connect instantly.
- **AI Messaging Superpowers (Firebase AI Logic + App Check)**:
  - **Live Message Translation** into 30+ preset languages or any custom language right inside any chat, plus optional auto-translation for incoming messages.
  - **Smart Replies**: One-tap contextual reply suggestions tailored to the chat's language.
  - **Magic Vibe Rewriter**: Rewrite drafts in Formal, Warm, Funny, Poetic, Concise, Confident, or Pirate styles before sending.
  - **Streaming AI Catch-Up Summary**: Catch up on long conversations in seconds.
- **WhatsApp-Style Privacy Center**:
  - **Last Seen & Online Privacy**: `Everyone`, `My Contacts`, or `Nobody`.
  - **Read Receipts** toggle.
  - **Status Privacy**: `Everyone`, `My Contacts`, `Contacts except...`, or `Only share with...`, plus native Android sharing.
- **Latest Chat Features**:
  - **Disappearing Messages** (`Off`, `24h`, `7d`, `90d`).
  - **View-Once Secret Messages** (`1×` tap-to-reveal).
  - **Interactive Live Polls** with animated voting bars.
  - **Message Editing, Reactions, Reply Quotes, Pinning, Starring & Audio Waveform Bubbles**.
  - Zero-permission **Android Photo Picker** (`PickVisualMedia`).
- **Real End-to-End Encryption (E2EE)**:
  - ECDH `secp256r1` (P-256) identity keypairs wrapped in **Android Keystore (AES-256-GCM)**.
  - HKDF-SHA256 pairwise session keys + per-message 12-byte IV with **AES-256-GCM**.
  - 60-digit **Safety Number** verification dialog inside every 1:1 chat.
- **Peer-to-Peer WebRTC Voice & Video Calls**:
  - Real SDP Offer/Answer negotiation and trickle ICE candidates relayed via Firestore.
  - Mute, speakerphone, camera toggle, front/back camera flip, incoming call dialog, and call history.
- **Zero-Trust Security Rules & App Check**:
  - Verified against the local Firestore Emulator (`firestore.test.js`).

## Setup Instructions

### 1. Prerequisites
- Android Studio (latest stable supporting AGP 9.1 / SDK 37)
- JDK 17+
- A Firebase project with **Firestore Database**, **Authentication → Google Sign-In**, **App Check**, and **Firebase AI Logic** enabled (already auto-provisioned in AI Studio!).

### 2. Firebase Configuration (If Moving to Your Own Project)
1. Create a project in [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name `com.aistudio.cipherchat.qvxnrt` (or your own `applicationId`).
3. Add your debug and release **SHA-1** and **SHA-256** fingerprints:
   ```bash
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
   ```
4. Download `google-services.json` and place it at `app/google-services.json`.
5. Update `app/src/main/res/values/firebase_applet_config.xml` with your Firestore database ID.
6. Deploy security rules:
   ```bash
   firebase deploy --only firestore:rules
   ```

### 3. Production TURN Server for WebRTC (Recommended)
`WebRtcCallManager.kt` uses Google's public STUN servers (`stun.l.google.com:19302`) for direct NAT traversal. For reliable calling across strict corporate or mobile symmetric NAT firewalls, add a TURN server (e.g., Metered.ca or self-hosted `coturn`) to `iceServers` in `app/src/main/java/com/example/webrtc/WebRtcCallManager.kt`.

### 4. Build & Run
```bash
./gradlew :app:assembleDebug
```

### 5. Run Unit Tests & Security Rule Tests
```bash
# Kotlin & Robolectric unit tests
./gradlew :app:testDebugUnitTest

# Firestore Security Rules tests (requires Firebase CLI & Node.js)
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```
