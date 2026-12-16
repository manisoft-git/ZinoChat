const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_elzino_1";
const BOB_UID = "bob_elzino_2";
const EVE_UID = "eve_intruder_3";
const SAMPLE_PUBKEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE1234567890abcdef1234567890abcdef";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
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

// 1. Unauthenticated access must always fail
test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("directory").where("discoverable", "==", true).get());
  await assertFails(unauth.collection("chats").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("statuses").where("discoverable", "==", true).get());
  await assertFails(unauth.collection("calls").where("participantUids", "array-contains", ALICE_UID).get());
});

// 2. Private UserAccount & Starred Messages isolation
test("UserAccount & StarredMessages: owner succeeds, cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      secretPin: "$$manisoft11",
      stealthMode: false,
      dataSaverEnabled: false,
      readReceiptsEnabled: true,
      pinnedChatIds: [],
      mutedChatIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update allowed (including owner-only encrypted key backup)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      stealthMode: true,
      keyBackupPublic: SAMPLE_PUBKEY,
      keyBackupCiphertext: "ZW5jcnlwdGVkX3ByaXZfa2V5",
      keyBackupIv: "MTIzNDU2Nzg5MDEy",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      stealthMode: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Bob cannot read or write Alice's private account (PII protection)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ stealthMode: false, updatedAt: pastDate(500) }));

  // Starred subcollection (owner list works even when empty, Bob denied)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("starred").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("starred").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("starred").doc("msg_1").set({
      chatId: "dm_a_b",
      chatTitle: "Bob",
      senderName: "Bob",
      messageType: "text",
      preview: "Hello Elo Zino",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("starred").doc("msg_1").delete());
});

// 3. Directory profile discovery & ownership
test("Directory: discoverable query succeeds, unfiltered list fails, only owner writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(4000);

  // Cold-start bootstrap: owner can check non-existent directory doc; others cannot
  await assertSucceeds(aliceDb.collection("directory").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("directory").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Elo Zino",
      handle: "elo_zino",
      statusBio: "Hey there! I am using Elzino.",
      avatarColor: 0,
      publicKey: SAMPLE_PUBKEY,
      keyFingerprint: "1234 5678",
      discoverable: true,
      online: true,
      lastSeenAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query discoverable directory profiles
  await assertSucceeds(bobDb.collection("directory").where("discoverable", "==", true).get());
  // Unfiltered directory list fails
  await assertFails(bobDb.collection("directory").get());
  // Bob cannot overwrite Alice's directory entry
  await assertFails(bobDb.collection("directory").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastDate(500) }));
});

// 4. Chats & Messages: participant isolation, Parent Gate, actions
test("Chats & EncryptedMessages: participants exchange messages, intruder denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = pastDate(5000);
  const chatId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Cold-start bootstrap: owner can check non-existent vault/DM docs; intruder cannot
  await assertSucceeds(aliceDb.collection("chats").doc(`vault_${ALICE_UID}`).get());
  await assertSucceeds(aliceDb.collection("chats").doc(chatId).get());
  await assertSucceeds(bobDb.collection("chats").doc(chatId).get());
  await assertFails(eveDb.collection("chats").doc(`vault_${ALICE_UID}`).get());
  await assertFails(eveDb.collection("chats").doc(chatId).get());

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: BOB_UID,
      creatorName: "Elo Zino",
      peerName: "Bob",
      creatorPublicKey: SAMPLE_PUBKEY,
      peerPublicKey: SAMPLE_PUBKEY,
      chatType: "direct",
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

  // Aligned Kotlin query for chats succeeds for Alice & Bob; unfiltered fails
  await assertSucceeds(aliceDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("chats").where("participantUids", "array-contains", BOB_UID).get());
  await assertFails(eveDb.collection("chats").get());
  await assertFails(eveDb.collection("chats").doc(chatId).get());

  // Alice creates encrypted message (passes Parent Gate)
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_100").set({
      chatId,
      senderUid: ALICE_UID,
      senderName: "Elo Zino",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      ciphertext: "YWJjZGVmMTIzNDU2",
      iv: "MTIzNDU2Nzg5MDEy",
      senderPublicKey: SAMPLE_PUBKEY,
      readBy: [ALICE_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice updates chat preview
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).update({
      lastCiphertext: "YWJjZGVmMTIzNDU2",
      lastIv: "MTIzNDU2Nzg5MDEy",
      lastMessageType: "text",
      lastSenderUid: ALICE_UID,
      lastMessageAt: pastDate(1000),
      typingUid: null,
      typingName: null,
      typingAt: null,
      updatedAt: pastDate(1000),
    })
  );

  // Bob lists messages with aligned filter & reacts / marks read
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_100").update({
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_100").update({
      readBy: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(800),
    })
  );

  // Bob cannot edit or recall Alice's message; Eve cannot read or write
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_100").update({
      ciphertext: "tampered",
      iv: "tampered_iv",
      edited: true,
      updatedAt: pastDate(700),
    })
  );
  await assertFails(eveDb.collection("chats").doc(chatId).collection("messages").doc("msg_100").get());

  // Alice can edit and recall her own message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_100").update({
      ciphertext: "ZWRpdGVkMTIzNDU2",
      iv: "OTg3NjU0MzIxMDk4",
      edited: true,
      updatedAt: pastDate(600),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_100").update({
      deleted: true,
      ciphertext: "recalled",
      iv: "recalled_iv_0000",
      mediaCiphertext: null,
      mediaIv: null,
      updatedAt: pastDate(500),
    })
  );
});

// 5. Statuses & Calls (including Terminal State Locking on Calls)
test("Statuses & Calls: discoverable statuses and terminal-locked calls enforce rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const ts = pastDate(4000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      userId: ALICE_UID,
      authorName: "Elo Zino",
      authorColor: 1,
      statusType: "text",
      text: "Hello pink world!",
      bgColorIndex: 0,
      discoverable: true,
      viewerUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("statuses").where("discoverable", "==", true).get());
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_1").update({
      viewerUids: [BOB_UID],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("statuses").doc("st_1").delete());
  await assertSucceeds(aliceDb.collection("statuses").doc("st_1").delete());

  // Calls signaling & terminal state lock
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      participantUids: [ALICE_UID, BOB_UID],
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      callerName: "Elo Zino",
      calleeName: "Bob",
      callType: "voice",
      status: "ringing",
      durationSec: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get());
  await assertFails(eveDb.collection("calls").doc("call_1").get());

  // Bob accepts -> connected -> ends
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "connected",
      durationSec: 0,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      durationSec: 42,
      updatedAt: pastDate(500),
    })
  );
  // Terminal state lock: once ended, no further updates permitted
  await assertFails(
    bobDb.collection("calls").doc("call_1").update({
      status: "connected",
      durationSec: 100,
      updatedAt: pastDate(100),
    })
  );
});
