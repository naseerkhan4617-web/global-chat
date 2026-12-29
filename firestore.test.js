const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const EVE_UID = "eve_789";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = (ms = 5000) => new Date(Date.now() - ms);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("public_profiles").where("discoverable", "==", true).get());
  await assertFails(db.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(db.collection("statuses").where("visibility", "==", "public").get());
  await assertFails(db.collection("calls").where("memberUids", "array-contains", ALICE_UID).get());
});

test("Private user profile enforces strict PII owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTs(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      about: "Private messaging",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtestkey1234567890",
      safetyFingerprint: "12345 67890 12345 67890",
      online: true,
      lastSeen: t,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Bob cannot read or mutate Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastTs() }));

  // Alice rejects ghost fields ("Shadow Update Test")
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ isAdmin: true, updatedAt: pastTs() })
  );

  // Alice partial update succeeds while preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({ about: "Available", updatedAt: pastTs() })
  );
});

test("Public directory enforces discoverable query alignment and no ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTs(10000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "alice",
      about: "Hey there",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtestkey1234567890",
      safetyFingerprint: "12345 67890 12345 67890",
      discoverable: true,
      online: true,
      lastSeen: t,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Aligned filtered query succeeds
  await assertSucceeds(bobDb.collection("public_profiles").where("discoverable", "==", true).get());
  // Unfiltered list fails
  await assertFails(bobDb.collection("public_profiles").get());
  // Cross-user overwrite fails
  await assertFails(bobDb.collection("public_profiles").doc(ALICE_UID).update({ about: "Spoof", updatedAt: pastTs() }));
});

test("Encrypted chats & messages enforce participant isolation and deny outsiders", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const t = pastTs(10000);
  const chatId = "direct_alice_123_bob_456";

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      type: "direct",
      memberUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Alice and Bob can list their chats via where array-contains
  await assertSucceeds(aliceDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get());
  // Eve cannot read the chat or run unfiltered list
  await assertFails(eveDb.collection("chats").doc(chatId).get());
  await assertFails(eveDb.collection("chats").get());

  // Alice sends an encrypted message (no "id" field!)
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      ciphertext: "YWVzMjU2Z2NtY2lwaGVydGV4dA==",
      iv: "MTIzNDU2Nzg5MDEy",
      keyVersion: 1,
      messageType: "text",
      status: "sent",
      createdAt: t,
      updatedAt: t,
    })
  );

  // Bob can query messages with array-contains & mark read
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      status: "read",
      reaction: "👍",
      updatedAt: pastTs(),
    })
  );

  // Bob cannot rewrite Alice's ciphertext
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").update({
      ciphertext: "dGFtcGVyZWQ=",
      updatedAt: pastTs(),
    })
  );

  // Eve cannot read messages
  await assertFails(eveDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_future").set({
      chatId,
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      ciphertext: "YWVzMjU2Z2NtY2lwaGVydGV4dA==",
      iv: "MTIzNDU2Nzg5MDEy",
      keyVersion: 1,
      messageType: "text",
      status: "sent",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Statuses enforce visibility queries and owner-only edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t = pastTs(8000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("status_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      caption: "End-to-end encrypted morning!",
      backgroundHex: "#0A3D36",
      visibility: "public",
      viewerUids: [],
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(bobDb.collection("statuses").where("visibility", "==", "public").get());
  await assertSucceeds(
    bobDb.collection("statuses").doc("status_1").update({ viewerUids: [BOB_UID], updatedAt: pastTs() })
  );
  await assertFails(
    bobDb.collection("statuses").doc("status_1").update({ caption: "Hijacked", updatedAt: pastTs() })
  );
});

test("WebRTC calls enforce participant checks, ICE immutability, and terminal locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const t = pastTs(5000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      calleeId: BOB_UID,
      callerName: "Alice",
      calleeName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      callType: "video",
      status: "ringing",
      offerSdp: "v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n",
      durationSeconds: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Eve denied
  await assertFails(eveDb.collection("calls").doc("call_1").get());

  // Bob answers call
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      answerSdp: "v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n",
      status: "accepted",
      updatedAt: pastTs(),
    })
  );

  // Trickle ICE candidate creation succeeds; mutation denied
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").set({
      callId: "call_1",
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 udp 2122260223 192.168.1.1 50000 typ host",
      createdAt: t,
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").update({
      sdpMid: "1",
    })
  );

  // Alice ends call -> terminal state locked!
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      durationSeconds: 42,
      updatedAt: pastTs(),
    })
  );
  await assertFails(
    bobDb.collection("calls").doc("call_1").update({
      status: "accepted",
      updatedAt: pastTs(),
    })
  );
});

test("Privacy controls, disappearing messages, polls, and status privacy modes validate cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const t = pastTs(9000);

  // Alice creates profile with privacy fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      about: "Global",
      publicKeyBase64: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtestkey1234567890",
      safetyFingerprint: "12345 67890",
      online: true,
      lastSeenPrivacy: "contacts",
      readReceiptsEnabled: false,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Invalid lastSeenPrivacy rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lastSeenPrivacy: "invalid_mode",
      updatedAt: pastTs(),
    })
  );

  // Chat disappearing timer + poll vote + edit
  const chatId = "direct_alice_bob_poll";
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      type: "direct",
      memberUids: [ALICE_UID, BOB_UID],
      createdBy: ALICE_UID,
      disappearingDuration: "24h",
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).update({
      disappearingDuration: "7d",
      updatedAt: pastTs(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("poll_1").set({
      chatId,
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      ciphertext: "YWVzMjU2Z2NtY2lwaGVydGV4dA==",
      iv: "MTIzNDU2Nzg5MDEy",
      keyVersion: 1,
      messageType: "poll",
      pollQuestion: "Best language?",
      pollOptions: ["English", "Urdu", "Arabic"],
      pollVotes: {},
      viewOnce: false,
      edited: false,
      status: "sent",
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("poll_1").update({
      pollVotes: { [BOB_UID]: 1 },
      updatedAt: pastTs(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("poll_1").update({
      ciphertext: "ZWRpdGVkY2lwaGVydGV4dA==",
      iv: "MTIzNDU2Nzg5MDEy",
      keyVersion: 1,
      edited: true,
      updatedAt: pastTs(),
    })
  );

  // Status privacy: "only" mode hides status from Eve
  await assertSucceeds(
    aliceDb.collection("statuses").doc("status_private").set({
      userId: ALICE_UID,
      authorName: "Alice",
      caption: "Only for Bob!",
      backgroundHex: "#0B254B",
      visibility: "private",
      privacyMode: "only",
      allowedUids: [BOB_UID],
      excludedUids: [],
      viewerUids: [],
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(bobDb.collection("statuses").where("allowedUids", "array-contains", BOB_UID).get());
  await assertFails(eveDb.collection("statuses").doc("status_private").get());
  await assertSucceeds(
    bobDb.collection("statuses").doc("status_private").update({ viewerUids: [BOB_UID], updatedAt: pastTs() })
  );
});

