const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_elzino_123";
const BOB_UID = "bob_elzino_456";
const CHARLIE_UID = "charlie_elzino_789";

const SAMPLE_PUB_KEY_A = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEAlicePublicKeyBase64EncodedSampleValue0000111122223333";
const SAMPLE_PUB_KEY_B = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEBobPublicKeyBase64EncodedSampleValue000044445555666677";
const SAMPLE_FINGERPRINT_A = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55";
const SAMPLE_FINGERPRINT_B = "11:22:33:44:55:66:77:88:99:AA:BB:CC";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function directoryPayload(uid, name, handle, pubKey, fingerprint, discoverable = true) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: name,
    handle,
    statusBio: "Protected by Elzino E2EE • Mani$oft",
    avatarColor: 0,
    publicKey: pubKey,
    keyFingerprint: fingerprint,
    discoverable,
    online: true,
    lastSeen: ts,
    createdAt: ts,
    updatedAt: ts,
  };
}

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

// --- 1. PRIVATE USER ACCOUNT (/users/{userId}) ---

test("Users: unauthenticated cannot read or write; owner can create & update; cross-user PII denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "elo@manisoft.example",
      dataSaverEnabled: false,
      readReceiptsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid Kotlin create payload (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "elo@manisoft.example",
      dataSaverEnabled: false,
      readReceiptsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial settings update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dataSaverEnabled: true,
      readReceiptsEnabled: false,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field & future timestamp & immutable createdAt tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dataSaverEnabled: false,
      updatedAt: futureDate(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user PII isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ dataSaverEnabled: false }));
});

// --- 2. PUBLIC MESSAGING DIRECTORY (/directory/{userId}) ---

test("Directory: owner creates & updates; discoverable query succeeds; unfiltered query & hidden profile denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set(
      directoryPayload(ALICE_UID, "Elo Zino", "elo_zino", SAMPLE_PUB_KEY_A, SAMPLE_FINGERPRINT_A, true)
    )
  );
  await assertSucceeds(
    bobDb.collection("directory").doc(BOB_UID).set(
      directoryPayload(BOB_UID, "Hidden Bob", "hidden_bob", SAMPLE_PUB_KEY_B, SAMPLE_FINGERPRINT_B, false)
    )
  );

  // Kotlin-aligned discoverable list query succeeds
  await assertSucceeds(
    aliceDb.collection("directory").where("discoverable", "==", true).get()
  );

  // Unfiltered directory scrape is rejected
  await assertFails(aliceDb.collection("directory").get());

  // Non-discoverable user cannot be read by another user, but can read self
  await assertFails(aliceDb.collection("directory").doc(BOB_UID).get());
  await assertSucceeds(bobDb.collection("directory").doc(BOB_UID).get());

  // Presence heartbeat update succeeds; cross-user update fails
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      online: false,
      lastSeen: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("directory").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Invalid handle regex rejected
  await assertFails(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      handle: "BAD HANDLE!!",
      updatedAt: pastDate(1000),
    })
  );
});

// --- 3. ENCRYPTED CHATS & MESSAGES (/chats/{chatId} & /messages/{messageId}) ---

test("Chats & Messages: vault and direct E2EE flows, query alignment, read receipts, recall terminal lock, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  // Seed directory entries
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set(
      directoryPayload(ALICE_UID, "Elo Zino", "elo_zino", SAMPLE_PUB_KEY_A, SAMPLE_FINGERPRINT_A, true)
    )
  );
  await assertSucceeds(
    bobDb.collection("directory").doc(BOB_UID).set(
      directoryPayload(BOB_UID, "Zino Friend", "zino_friend", SAMPLE_PUB_KEY_B, SAMPLE_FINGERPRINT_B, true)
    )
  );

  // A. Create personal Vault chat
  const vaultId = `vault_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("chats").doc(vaultId).set({
      participantUids: [ALICE_UID],
      creatorUid: ALICE_UID,
      peerUid: ALICE_UID,
      creatorName: "Elo Zino",
      peerName: "Elo Zino Vault",
      creatorPublicKey: SAMPLE_PUB_KEY_A,
      peerPublicKey: SAMPLE_PUB_KEY_A,
      chatType: "vault",
      lastCiphertext: "",
      lastIv: "",
      lastMessageType: "none",
      lastSenderUid: "",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // B. Create direct E2EE chat between Alice & Bob
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: BOB_UID,
      creatorName: "Elo Zino",
      peerName: "Zino Friend",
      creatorPublicKey: SAMPLE_PUB_KEY_A,
      peerPublicKey: SAMPLE_PUB_KEY_B,
      chatType: "direct",
      lastCiphertext: "",
      lastIv: "",
      lastMessageType: "none",
      lastSenderUid: "",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Direct chat with non-existent peer fails Global Consistency exists() check
  await assertFails(
    aliceDb.collection("chats").doc("dm_ghost_peer").set({
      participantUids: [ALICE_UID, "nonexistent_uid"],
      creatorUid: ALICE_UID,
      peerUid: "nonexistent_uid",
      creatorName: "Elo Zino",
      peerName: "Ghost",
      creatorPublicKey: SAMPLE_PUB_KEY_A,
      peerPublicKey: SAMPLE_PUB_KEY_B,
      chatType: "direct",
      lastCiphertext: "",
      lastIv: "",
      lastMessageType: "none",
      lastSenderUid: "",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Kotlin-aligned chats list query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("chats").get());

  // Non-participant Charlie cannot read Alice & Bob's chat
  await assertFails(charlieDb.collection("chats").doc(dmId).get());

  // C. Send encrypted image message with caption (matches Kotlin sendEncryptedImage payload)
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).collection("messages").doc("msg_001").set({
      chatId: dmId,
      senderUid: ALICE_UID,
      senderName: "Elo Zino",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "image",
      ciphertext: "YWVzMjU2Z2NtX2VuY3J5cHRlZF9jYXB0aW9u",
      iv: "MTJieXRlX2djbV9pdg==",
      mediaCiphertext: "ZW5jcnlwdGVkX2pwZWdfYnl0ZXNfYmFzZTY0",
      mediaIv: "bWVkaWFfMTJieXRlX2l2",
      mediaWidth: 800,
      mediaHeight: 600,
      senderPublicKey: SAMPLE_PUB_KEY_A,
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Update chat encrypted preview succeeds
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).update({
      lastCiphertext: "ZW5jcnlwdGVkX3ByZXZpZXc=",
      lastIv: "MTJieXRlX2djbV9pdg==",
      lastMessageType: "image",
      lastSenderUid: ALICE_UID,
      lastMessageAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Kotlin-aligned messages list query succeeds for Bob; unfiltered fails; Charlie denied access to Alice/Bob messages
  await assertSucceeds(
    bobDb.collection("chats").doc(dmId).collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(bobDb.collection("chats").doc(dmId).collection("messages").get());
  await assertFails(
    charlieDb.collection("chats").doc(dmId).collection("messages").doc("msg_001").get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(dmId).collection("messages")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );
  const charlieOwnQuery = await assertSucceeds(
    charlieDb.collection("chats").doc(dmId).collection("messages")
      .where("participantUids", "array-contains", CHARLIE_UID)
      .get()
  );
  if (!charlieOwnQuery.empty) {
    throw new Error("Expected Charlie's scoped query to return 0 documents");
  }

  // Bob marks message read (Action 1: MarkRead)
  await assertSucceeds(
    bobDb.collection("chats").doc(dmId).collection("messages").doc("msg_001").update({
      readBy: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(800),
    })
  );

  // Bob cannot recall Alice's message
  await assertFails(
    bobDb.collection("chats").doc(dmId).collection("messages").doc("msg_001").update({
      deleted: true,
      ciphertext: "recalled",
      iv: "recalled_iv_0000",
      mediaCiphertext: "",
      mediaIv: "",
      updatedAt: pastDate(700),
    })
  );

  // Alice recalls her own message (Action 2: RecallMessage -> terminal deleted state)
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).collection("messages").doc("msg_001").update({
      deleted: true,
      ciphertext: "recalled",
      iv: "recalled_iv_0000",
      mediaCiphertext: "",
      mediaIv: "",
      updatedAt: pastDate(600),
    })
  );

  // Terminal state lock: no further updates allowed after recall
  await assertFails(
    aliceDb.collection("chats").doc(dmId).collection("messages").doc("msg_001").update({
      readBy: [ALICE_UID],
      updatedAt: pastDate(500),
    })
  );

  // Orphaned message without existing parent chat fails
  await assertFails(
    aliceDb.collection("chats").doc("missing_chat").collection("messages").doc("msg_orphan").set({
      chatId: "missing_chat",
      senderUid: ALICE_UID,
      senderName: "Elo Zino",
      participantUids: [ALICE_UID],
      messageType: "text",
      ciphertext: "YWVzMjU2Z2NtX3RleHQ=",
      iv: "MTJieXRlX2djbV9pdg==",
      senderPublicKey: SAMPLE_PUB_KEY_A,
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

// --- 4. E2EE GROUPS, VOICE NOTES, FILES, REACTIONS, EDITS, TYPING, PINS, & STARRED MESSAGES ---

test("Groups, Voice Notes, Files, Reactions, Edits, Typing, Pins, and Starred Messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  // Seed Alice's user doc & test pinned/muted chat updates + starred messages
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "elo@manisoft.example",
      dataSaverEnabled: false,
      readReceiptsEnabled: true,
      pinnedChatIds: [],
      mutedChatIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pinnedChatIds: ["grp_001"],
      mutedChatIds: ["grp_001"],
      updatedAt: pastDate(1000),
    })
  );

  // Starred message private subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("starred").doc("star_001").set({
      chatId: "grp_001",
      chatTitle: "Elo Zino Circle",
      senderName: "Elo Zino",
      messageType: "text",
      preview: "Important group note",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("starred").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("starred").doc("star_001").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("starred").get());

  // Create E2EE Group Chat
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_001").set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: ALICE_UID,
      creatorName: "Elo Zino",
      peerName: "Elo Zino Circle",
      creatorPublicKey: SAMPLE_PUB_KEY_A,
      peerPublicKey: SAMPLE_PUB_KEY_A,
      chatType: "group",
      groupName: "Elo Zino Circle",
      groupColor: 2,
      encryptedGroupKeys: {
        [ALICE_UID]: "aXZfMTJieXRlcw==:d3JhcHBlZF9rZXlfYQ==",
        [BOB_UID]: "aXZfMTJieXRlcw==:d3JhcHBlZF9rZXlfYg==",
      },
      disappearingSeconds: 0,
      lastCiphertext: "",
      lastIv: "",
      lastMessageType: "none",
      lastSenderUid: "",
      lastMessageAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Typing indicator update & disappearing messages timer update
  await assertSucceeds(
    bobDb.collection("chats").doc("grp_001").update({
      typingUid: BOB_UID,
      typingName: "Zino Friend",
      typingAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_001").update({
      disappearingSeconds: 86400,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("chats").doc("grp_001").update({
      disappearingSeconds: 99999,
      updatedAt: pastDate(300),
    })
  );

  // Send text message with reply, then react (Bob), then edit (Alice), reject cross-user edit (Bob)
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_001").collection("messages").doc("msg_txt").set({
      chatId: "grp_001",
      senderUid: ALICE_UID,
      senderName: "Elo Zino",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      ciphertext: "ZW5jcnlwdGVkX21lc3NhZ2U=",
      iv: "MTJieXRlX2djbV9pdg==",
      replyToId: "prev_1",
      replyToSender: "Zino Friend",
      replyToCiphertext: "ZW5jcnlwdGVkX3JlcGx5",
      replyToIv: "MTJieXRlX3JlcGx5X2l2",
      forwarded: true,
      senderPublicKey: SAMPLE_PUB_KEY_A,
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reaction toggle by participant Bob
  await assertSucceeds(
    bobDb.collection("chats").doc("grp_001").collection("messages").doc("msg_txt").update({
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: pastDate(500),
    })
  );

  // Sender Alice edits text message
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_001").collection("messages").doc("msg_txt").update({
      ciphertext: "ZWRpdGVkX2NpcGhlcnRleHQ=",
      iv: "ZWRpdGVkX2l2XzEyMzQ=",
      edited: true,
      updatedAt: pastDate(400),
    })
  );

  // Bob cannot edit Alice's message
  await assertFails(
    bobDb.collection("chats").doc("grp_001").collection("messages").doc("msg_txt").update({
      ciphertext: "aGlqYWNrZWRfdGV4dA==",
      iv: "aGlqYWNrZWRfaXZfMTI=",
      edited: true,
      updatedAt: pastDate(300),
    })
  );

  // Encrypted Voice Note (audio) & Encrypted Document (file)
  await assertSucceeds(
    aliceDb.collection("chats").doc("grp_001").collection("messages").doc("msg_voice").set({
      chatId: "grp_001",
      senderUid: ALICE_UID,
      senderName: "Elo Zino",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "audio",
      ciphertext: "dm9pY2VfbGFiZWw=",
      iv: "MTJieXRlX2djbV9pdg==",
      mediaCiphertext: "ZW5jcnlwdGVkX2FhY19ieXRlcw==",
      mediaIv: "bWVkaWFfMTJieXRlX2l2",
      mediaMimeType: "audio/mp4",
      mediaFileName: "voice_note.m4a",
      mediaDurationSec: 12,
      senderPublicKey: SAMPLE_PUB_KEY_A,
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("grp_001").collection("messages").doc("msg_doc").set({
      chatId: "grp_001",
      senderUid: BOB_UID,
      senderName: "Zino Friend",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "file",
      ciphertext: "ZmlsZV9sYWJlbA==",
      iv: "MTJieXRlX2djbV9pdg==",
      mediaCiphertext: "ZW5jcnlwdGVkX3BkZl9ieXRlcw==",
      mediaIv: "bWVkaWFfMTJieXRlX2l2",
      mediaMimeType: "application/pdf",
      mediaFileName: "contract.pdf",
      senderPublicKey: SAMPLE_PUB_KEY_B,
      readBy: [BOB_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Charlie is not a member of grp_001
  await assertFails(charlieDb.collection("chats").doc("grp_001").get());
  await assertFails(charlieDb.collection("chats").doc("grp_001").collection("messages").doc("msg_voice").get());
});

// --- 5. 24-HOUR STATUS / STORIES (/statuses/{statusId}) ---

test("Statuses: owner creates & deletes; discoverable query succeeds; unfiltered denied; viewer count update; cross-user delete denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("status_001").set({
      userId: ALICE_UID,
      authorName: "Elo Zino",
      authorColor: 0,
      statusType: "text",
      text: "Hello from Elzino by Mani$oft!",
      bgColorIndex: 1,
      discoverable: true,
      viewerUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Discoverable query succeeds; unfiltered scrape fails
  await assertSucceeds(bobDb.collection("statuses").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("statuses").get());

  // Bob marks status viewed
  await assertSucceeds(
    bobDb.collection("statuses").doc("status_001").update({
      viewerUids: [BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot alter status text or delete Alice's status
  await assertFails(
    bobDb.collection("statuses").doc("status_001").update({
      text: "Tampered",
      updatedAt: pastDate(800),
    })
  );
  await assertFails(bobDb.collection("statuses").doc("status_001").delete());

  // Alice deletes her own status
  await assertSucceeds(aliceDb.collection("statuses").doc("status_001").delete());
});

// --- 6. REAL-TIME VOICE & VIDEO CALLS (/calls/{callId}) ---

test("Calls: caller rings callee, callee accepts, ends, terminal state locked, and cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate(5000);

  // Seed callee Bob in directory (required by exists() consistency check)
  await assertSucceeds(
    bobDb.collection("directory").doc(BOB_UID).set(
      directoryPayload(BOB_UID, "Zino Friend", "zino_friend", SAMPLE_PUB_KEY_B, SAMPLE_FINGERPRINT_B, true)
    )
  );

  // Alice initiates video call to Bob
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_001").set({
      participantUids: [ALICE_UID, BOB_UID],
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      callerName: "Elo Zino",
      calleeName: "Zino Friend",
      callType: "video",
      status: "ringing",
      durationSec: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped list query succeeds; unfiltered fails; Charlie denied
  await assertSucceeds(bobDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get());
  await assertFails(bobDb.collection("calls").get());
  await assertFails(charlieDb.collection("calls").doc("call_001").get());

  // Bob accepts call (ringing -> connected)
  await assertSucceeds(
    bobDb.collection("calls").doc("call_001").update({
      status: "connected",
      durationSec: 0,
      updatedAt: pastDate(1000),
    })
  );

  // Alice ends call (connected -> ended, terminal state)
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_001").update({
      status: "ended",
      durationSec: 42,
      updatedAt: pastDate(500),
    })
  );

  // Terminal state lock: cannot update after ended
  await assertFails(
    bobDb.collection("calls").doc("call_001").update({
      status: "connected",
      durationSec: 99,
      updatedAt: pastDate(200),
    })
  );
});

