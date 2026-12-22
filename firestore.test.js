const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_elzi_1";
const BOB_UID = "bob_elzi_2";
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
      statusBio: "Hey there! I am using Elzi.",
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

  // Bob accepts -> connected -> upgrades voice to video -> exchanges E2EE media packets -> ends
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "connected",
      durationSec: 0,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      callType: "video",
      updatedAt: pastDate(900),
    })
  );
  // Participants can exchange E2EE call media packets; intruder AND even admin cannot read encrypted call media
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("media").doc(`${ALICE_UID}_a0`).set({
      callId: "call_1",
      senderUid: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      mediaKind: "audio",
      seq: 1,
      ciphertext: "YWJjZGVmMTIzNDU2",
      iv: "MTIzNDU2Nzg5MDEy",
      audioLevel: 0.42,
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("media").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    eveDb.collection("calls").doc("call_1").collection("media").doc(`${ALICE_UID}_a0`).get()
  );
  const adminCallDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  // Admin can list/observe call metadata for Call Ops, but CANNOT read encrypted /media packets
  await assertSucceeds(adminCallDb.collection("calls").get());
  await assertFails(adminCallDb.collection("calls").doc("call_1").collection("media").doc(`${ALICE_UID}_a0`).get());

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      durationSec: 42,
      updatedAt: pastDate(500),
    })
  );
  // Terminal state lock: once ended, no further updates or media writes permitted
  await assertFails(
    bobDb.collection("calls").doc("call_1").update({
      status: "connected",
      durationSec: 100,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_1").collection("media").doc(`${ALICE_UID}_a1`).set({
      callId: "call_1",
      senderUid: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      mediaKind: "audio",
      seq: 2,
      ciphertext: "YWJjZGVmMTIzNDU2",
      iv: "MTIzNDU2Nzg5MDEy",
      updatedAt: pastDate(100),
    })
  );

  // Admin can force-terminate an active call for moderation
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_2").set({
      participantUids: [ALICE_UID, BOB_UID],
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      callerName: "Elo Zino",
      calleeName: "Bob",
      callType: "video",
      status: "ringing",
      durationSec: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminCallDb.collection("calls").doc("call_2").update({
      status: "ended",
      durationSec: 0,
      updatedAt: pastDate(200),
    })
  );
});

// 6. Reports, Mani$oft Admin Privileges, & Official Sender Messaging
test("Mani$oft Admin & Reports: users file reports, only verified admin moderates/deletes users & sends official comms", async () => {
  const ADMIN_UID = "manisoft_owner_uid";
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const fakeAdminDb = testEnv.authenticatedContext("fake_admin", {
    email: "manifestsubeno@gmail.com",
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(5000);

  // Unauthenticated cannot read reports
  await assertFails(unauthDb.collection("reports").get());

  // Seed Bob's user account, hidden directory profile, and status
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@gmail.com",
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
  await assertSucceeds(
    bobDb.collection("directory").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob_elzi",
      statusBio: "Stealth user",
      avatarColor: 2,
      publicKey: SAMPLE_PUBKEY,
      keyFingerprint: "ABCD 1234",
      discoverable: false,
      online: true,
      lastSeenAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("statuses").doc("bob_status_1").set({
      userId: BOB_UID,
      authorName: "Bob",
      authorColor: 2,
      statusType: "text",
      text: "Moderation test story",
      bgColorIndex: 1,
      discoverable: true,
      viewerUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice files a report against Bob
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      reporterName: "Alice",
      reportedUid: BOB_UID,
      reportedName: "Bob",
      chatId: `dm_${ALICE_UID}_${BOB_UID}`,
      reason: "Spam",
      details: "Unsolicited spam messages.",
      status: "open",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice can read her own report; cannot resolve it or list everyone's reports
  await assertSucceeds(aliceDb.collection("reports").where("reporterUid", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("reports").get());
  await assertFails(aliceDb.collection("reports").doc("rep_1").update({ status: "resolved", updatedAt: pastDate(500) }));

  // Bob cannot read Alice's report; unverified admin email cannot act as admin
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
  await assertFails(fakeAdminDb.collection("reports").get());
  await assertFails(fakeAdminDb.collection("directory").get());

  // Verified Mani$oft Admin lists ALL reports & ALL directory users (including hidden)
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(adminDb.collection("directory").get());

  // Admin resolves the report with an adminNote
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "resolved",
      adminNote: "Warned user via ELZI| • |MANI$OFT",
      updatedAt: pastDate(800),
    })
  );

  // Admin sends an official message as "ELZI| • |MANI$OFT" & posts an official story
  const officialChatId = `dm_${ADMIN_UID}_${BOB_UID}`;
  await assertSucceeds(
    adminDb.collection("chats").doc(officialChatId).set({
      participantUids: [ADMIN_UID, BOB_UID],
      creatorUid: ADMIN_UID,
      peerUid: BOB_UID,
      creatorName: "ELZI| • |MANI$OFT",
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
  await assertSucceeds(
    adminDb.collection("chats").doc(officialChatId).collection("messages").doc("official_msg_1").set({
      chatId: officialChatId,
      senderUid: ADMIN_UID,
      senderName: "ELZI| • |MANI$OFT",
      participantUids: [ADMIN_UID, BOB_UID],
      messageType: "text",
      ciphertext: "YWJjZGVmMTIzNDU2",
      iv: "MTIzNDU2Nzg5MDEy",
      senderPublicKey: SAMPLE_PUBKEY,
      readBy: [ADMIN_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("statuses").doc("official_story_1").set({
      userId: ADMIN_UID,
      authorName: "ELZI| • |MANI$OFT",
      authorColor: 0,
      statusType: "text",
      text: "Official Elzi system announcement.",
      bgColorIndex: 2,
      discoverable: true,
      viewerUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user cannot delete Bob or Bob's status
  await assertFails(aliceDb.collection("directory").doc(BOB_UID).delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
  await assertFails(aliceDb.collection("statuses").doc("bob_status_1").delete());

  // Verified Mani$oft Admin suspends/updates discoverable, moderates status, deletes user & deletes report
  await assertSucceeds(
    adminDb.collection("directory").doc(BOB_UID).update({
      discoverable: true,
      statusBio: "Reviewed by Mani$oft",
      updatedAt: pastDate(600),
    })
  );
  await assertSucceeds(adminDb.collection("statuses").doc("bob_status_1").delete());
  await assertSucceeds(adminDb.collection("directory").doc(BOB_UID).delete());
  await assertSucceeds(adminDb.collection("users").doc(BOB_UID).delete());
  await assertSucceeds(adminDb.collection("reports").doc("rep_1").delete());
});

// 7. Live Global Platform Controls (/platform_config/global)
test("PlatformConfig: all signed-in users can read global config, ONLY verified Mani$oft Admin can write", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(2000);

  // Unauthenticated denied
  await assertFails(unauthDb.collection("platform_config").doc("global").get());

  // Regular user cannot write platform config
  await assertFails(
    aliceDb.collection("platform_config").doc("global").set({
      bannerText: "Hacked",
      bannerSeverity: "alert",
      allowStories: false,
      allowCalls: false,
      allowBurnMessages: true,
      allowBroadcasts: true,
      maintenanceMode: true,
      updatedBy: "Alice",
      updatedAt: ts,
    })
  );

  // Verified admin creates and updates global config (including suspendedUids, slowModeSeconds, version gate & kill switch)
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Welcome to Elzi 2.0!",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowVideoCalls: true,
      maxCallMinutes: 30,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowVoiceNotes: false,
      allowMediaUploads: true,
      maintenanceMode: false,
      suspendedUids: [BOB_UID],
      slowModeSeconds: 15,
      latestVersionCode: 3,
      minRequiredVersionCode: 2,
      updateWarningMessage: "Please update Elzi to v2.0 for new security fixes.",
      updateUrl: "https://elzi.manisoft.app/download",
      appKillSwitch: false,
      killSwitchMessage: "",
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: ts,
    })
  );

  // Invalid type for allowVoiceNotes is rejected server-side
  await assertFails(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Bad voice flag",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowVoiceNotes: "yes",
      allowMediaUploads: true,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: ts,
    })
  );

  // Non-HTTPS updateUrl (e.g., javascript: or http:) is rejected server-side
  await assertFails(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Bad link",
      bannerSeverity: "alert",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      maintenanceMode: false,
      updateUrl: "javascript:alert(1)",
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: ts,
    })
  );

  // Invalid slowModeSeconds interval is rejected
  await assertFails(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Invalid slow mode",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      maintenanceMode: false,
      suspendedUids: [],
      slowModeSeconds: 999,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: ts,
    })
  );

  // Regular signed-in user can read /platform_config/global (cannot list collection or delete)
  await assertSucceeds(aliceDb.collection("platform_config").doc("global").get());
  await assertFails(aliceDb.collection("platform_config").get());
  await assertFails(adminDb.collection("platform_config").doc("global").delete());
});

// 8. Immutable Mani$oft Owner Audit Trail (/admin_audit_logs)
test("AdminAuditLogs: strictly verified Mani$oft Admin read/create/delete, immutable (no updates), regular users denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminUid = "manisoft_owner_uid";
  const adminDb = testEnv.authenticatedContext(adminUid, {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(1500);

  const validAudit = {
    action: "UPDATE_PLATFORM_CONFIG",
    category: "controls",
    severity: "info",
    actorUid: adminUid,
    actorName: "ELZI| • |MANI$OFT",
    targetLabel: "Global Config",
    summary: "Published global announcement banner.",
    createdAt: ts,
  };

  // Unauth and regular user denied
  await assertFails(unauthDb.collection("admin_audit_logs").get());
  await assertFails(aliceDb.collection("admin_audit_logs").get());
  await assertFails(aliceDb.collection("admin_audit_logs").doc("evt_1").set({ ...validAudit, actorUid: ALICE_UID }));

  // Verified admin creates and reads audit logs
  await assertSucceeds(adminDb.collection("admin_audit_logs").doc("evt_1").set(validAudit));
  await assertSucceeds(adminDb.collection("admin_audit_logs").get());
  await assertSucceeds(adminDb.collection("admin_audit_logs").doc("evt_1").get());

  // Audit entries are strictly immutable (even admin cannot tamper)
  await assertFails(adminDb.collection("admin_audit_logs").doc("evt_1").update({ summary: "Tampered" }));

  // Regular user cannot read or delete; admin can prune
  await assertFails(aliceDb.collection("admin_audit_logs").doc("evt_1").get());
  await assertFails(aliceDb.collection("admin_audit_logs").doc("evt_1").delete());
  await assertSucceeds(adminDb.collection("admin_audit_logs").doc("evt_1").delete());
});

// 9. Group Admin Roles, Announcement Lock, Self-Leave & Mani$oft Owner Group Oversight
test("Group Governance: admins manage settings/roles, announcement lock blocks regular members, and Mani$oft admin oversees groups without reading DMs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(4000);
  const groupId = "grp_governance_1";
  const privateDmId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Seed a private DM to confirm Mani$oft owner still cannot read private 1:1 chats
  await assertSucceeds(
    aliceDb.collection("chats").doc(privateDmId).set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: BOB_UID,
      creatorName: "Alice",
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

  // Alice creates a group with Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: ALICE_UID,
      creatorName: "Alice",
      peerName: "Elzi Builders",
      creatorPublicKey: SAMPLE_PUBKEY,
      peerPublicKey: SAMPLE_PUBKEY,
      chatType: "group",
      groupName: "Elzi Builders",
      groupColor: 2,
      groupDescription: "Official squad chat",
      adminUids: [ALICE_UID],
      adminOnlyPosting: false,
      groupSlowModeSeconds: 0,
      encryptedGroupKeys: {},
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

  // Non-admin Bob cannot lock group or edit group metadata
  await assertFails(
    bobDb.collection("chats").doc(groupId).update({
      adminOnlyPosting: true,
      updatedAt: pastDate(1500),
    })
  );

  // Group Admin Alice enables announcement lock + 15s group slow mode + description
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).update({
      adminOnlyPosting: true,
      groupSlowModeSeconds: 15,
      groupDescription: "Announcements only for now",
      updatedAt: pastDate(1400),
    })
  );

  // Invalid groupSlowModeSeconds rejected
  await assertFails(
    aliceDb.collection("chats").doc(groupId).update({
      groupSlowModeSeconds: 45,
      updatedAt: pastDate(1300),
    })
  );

  // While adminOnlyPosting is true, non-admin Bob is blocked from sending messages; Admin Alice succeeds
  await assertFails(
    bobDb.collection("chats").doc(groupId).collection("messages").doc("msg_bob_blocked").set({
      chatId: groupId,
      senderUid: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      ciphertext: "YWJjZGVmMTIzNDU2",
      iv: "MTIzNDU2Nzg5MDEy",
      senderPublicKey: SAMPLE_PUBKEY,
      readBy: [BOB_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).collection("messages").doc("msg_alice_ok").set({
      chatId: groupId,
      senderUid: ALICE_UID,
      senderName: "Alice",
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

  // Alice adds Eve and promotes Bob to group admin; Bob can now post in locked group
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).update({
      participantUids: [ALICE_UID, BOB_UID, EVE_UID],
      adminUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(groupId).collection("messages").doc("msg_bob_admin").set({
      chatId: groupId,
      senderUid: BOB_UID,
      senderName: "Bob",
      participantUids: [ALICE_UID, BOB_UID, EVE_UID],
      messageType: "text",
      ciphertext: "YWJjZGVmMTIzNDU2",
      iv: "MTIzNDU2Nzg5MDEy",
      senderPublicKey: SAMPLE_PUBKEY,
      readBy: [BOB_UID],
      deleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Eve can voluntarily leave the group
  await assertSucceeds(
    eveDb.collection("chats").doc(groupId).update({
      participantUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Mani$oft owner admin can list/moderate groups, but still CANNOT read private 1:1 DMs
  await assertSucceeds(adminDb.collection("chats").where("chatType", "==", "group").get());
  await assertFails(adminDb.collection("chats").doc(privateDmId).get());
  await assertSucceeds(
    adminDb.collection("chats").doc(groupId).update({
      adminOnlyPosting: false,
      groupSlowModeSeconds: 30,
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(adminDb.collection("chats").doc(groupId).delete());
});

// 10. Public vs Private Accounts & Zero-Enumeration SHA-256 Phone Directory (/phone_directory/{phoneHash})
test("PhoneDirectory & Account Privacy: private accounts hidden from public directory, discoverable ONLY via exact SHA-256 hash get, list denied for regular users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(3000);
  const alicePhoneHash = "a".repeat(64);
  const aliceShortHash = "b".repeat(64);

  // Alice saves her private phone number + privacyPromptDone in owner-only /users/{uid}
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@gmail.com",
      phoneNumber: "+15551234567",
      privacyPromptDone: true,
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

  // Alice sets her account to PRIVATE (discoverable: false) and stores SHA-256 phone hashes
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Private",
      handle: "alice_priv",
      statusBio: "Contacts only!",
      avatarColor: 1,
      publicKey: SAMPLE_PUBKEY,
      keyFingerprint: "1122 3344",
      discoverable: false,
      phoneHash: alicePhoneHash,
      phoneShortHash: aliceShortHash,
      online: true,
      lastSeenAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice writes her exact-hash lookup entries into /phone_directory/{hash}
  const phoneEntry = {
    userId: ALICE_UID,
    displayName: "Alice Private",
    handle: "alice_priv",
    statusBio: "Contacts only!",
    avatarColor: 1,
    publicKey: SAMPLE_PUBKEY,
    keyFingerprint: "1122 3344",
    discoverable: false,
    online: true,
    updatedAt: ts,
  };
  await assertSucceeds(aliceDb.collection("phone_directory").doc(alicePhoneHash).set(phoneEntry));
  await assertSucceeds(aliceDb.collection("phone_directory").doc(aliceShortHash).set(phoneEntry));

  // Invalid non-64-hex hash doc ID rejected
  await assertFails(aliceDb.collection("phone_directory").doc("not_a_sha256_hash").set(phoneEntry));

  // Stranger Eve CANNOT read Alice's private /directory doc or her private /users doc
  await assertFails(eveDb.collection("directory").doc(ALICE_UID).get());
  await assertFails(eveDb.collection("users").doc(ALICE_UID).get());

  // Stranger Eve CANNOT enumerate/list /phone_directory (zero phonebook scraping!)
  await assertFails(eveDb.collection("phone_directory").get());
  await assertFails(unauthDb.collection("phone_directory").doc(alicePhoneHash).get());

  // Friend Bob who has Alice's phone number saved locally derives the exact SHA-256 hash and CAN resolve her profile via exact GET
  await assertSucceeds(bobDb.collection("phone_directory").doc(alicePhoneHash).get());
  await assertSucceeds(bobDb.collection("phone_directory").doc(aliceShortHash).get());

  // Bob CANNOT hijack/overwrite or delete Alice's phone hash entry
  await assertFails(
    bobDb.collection("phone_directory").doc(alicePhoneHash).set({
      ...phoneEntry,
      userId: BOB_UID,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("phone_directory").doc(alicePhoneHash).delete());

  // Verified Mani$oft admin can audit /phone_directory and toggle allowContactDiscovery in /platform_config/global
  await assertSucceeds(adminDb.collection("phone_directory").get());
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowContactDiscovery: false,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: ts,
    })
  );

  // Alice can cleanly delete her own old hash entry when changing phone number
  await assertSucceeds(aliceDb.collection("phone_directory").doc(aliceShortHash).delete());
});

// 11. Interactive Stories: Custom 6h/24h/48h TTL, Font Styles, Audience & Live Emoji Reactions
test("Stories v2: custom TTL (6h/24h/48h), font styles, audience, and viewer reactions enforce strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(3000);

  // Alice creates a 48-hour bold contacts-only story with empty reactions map
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_v2_ok").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorColor: 2,
      statusType: "text",
      text: "Weekend road trip!",
      bgColorIndex: 4,
      discoverable: true,
      viewerUids: [],
      reactions: {},
      durationHours: 48,
      fontStyle: "bold",
      audience: "contacts",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid durationHours (e.g., 999) or invalid fontStyle is rejected server-side
  await assertFails(
    aliceDb.collection("statuses").doc("st_v2_bad_ttl").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorColor: 2,
      statusType: "text",
      text: "Bad TTL",
      bgColorIndex: 1,
      discoverable: true,
      viewerUids: [],
      durationHours: 999,
      fontStyle: "classic",
      audience: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("statuses").doc("st_v2_bad_font").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorColor: 2,
      statusType: "text",
      text: "Bad font",
      bgColorIndex: 1,
      discoverable: true,
      viewerUids: [],
      durationHours: 6,
      fontStyle: "comic_sans",
      audience: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Viewer Bob can mark viewed AND react with an emoji
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_v2_ok").update({
      viewerUids: [BOB_UID],
      reactions: { [BOB_UID]: "🔥" },
      updatedAt: pastDate(800),
    })
  );

  // Viewer Bob CANNOT tamper with story text or durationHours while reacting
  await assertFails(
    bobDb.collection("statuses").doc("st_v2_ok").update({
      text: "Tampered text!",
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("statuses").doc("st_v2_ok").update({
      durationHours: 6,
      updatedAt: pastDate(400),
    })
  );
});

// 12. Contact Blocking (blockedUids), Stranger Call Shield (silenceUnknownCallers), and Global Anti-Spam Shield
test("Safety Shield: owner-only blockedUids & silenceUnknownCallers validated; admin controls enforceAntiSpamShield", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(3000);

  // Alice creates her account and updates blockedUids + silenceUnknownCallers
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      secretPin: "$$manisoft11",
      stealthMode: false,
      dataSaverEnabled: false,
      readReceiptsEnabled: true,
      pinnedChatIds: [],
      mutedChatIds: [],
      blockedUids: [],
      silenceUnknownCallers: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice blocks Bob and enables Stranger Call Shield
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      blockedUids: [BOB_UID],
      silenceUnknownCallers: true,
      updatedAt: pastDate(1500),
    })
  );

  // Invalid types for blockedUids or silenceUnknownCallers are rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      blockedUids: "not-a-list",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      silenceUnknownCallers: "yes",
      updatedAt: pastDate(900),
    })
  );

  // Bob CANNOT read or tamper with Alice's private blocklist
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      blockedUids: [],
      updatedAt: pastDate(800),
    })
  );

  // Verified Mani$oft Admin toggles global enforceAntiSpamShield = true; non-bool rejected
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Anti-Spam Shield active",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowVideoCalls: true,
      maxCallMinutes: 0,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowVoiceNotes: true,
      allowMediaUploads: true,
      allowContactDiscovery: true,
      enforceAntiSpamShield: true,
      maintenanceMode: false,
      suspendedUids: [],
      slowModeSeconds: 0,
      latestVersionCode: 1,
      minRequiredVersionCode: 1,
      updateWarningMessage: "",
      updateUrl: "",
      appKillSwitch: false,
      killSwitchMessage: "",
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Bad shield type",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      enforceAntiSpamShield: "strict",
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(400),
    })
  );
});

// 13. Chunked Video Status Stories & Mani$oft Video Story Governance
test("Video Status Stories: owner creates video + immutable chunks, peers can read, strangers cannot tamper, admin can purge & govern", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(2000);

  // Alice creates a video status story
  await assertSucceeds(
    aliceDb.collection("statuses").doc("vid_story_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorColor: 1,
      statusType: "video",
      text: "Sunset timelapse!",
      bgColorIndex: 0,
      imageBase64: "dGh1bWJuYWlsX2pwZWc=",
      videoDurationSec: 24,
      videoChunkCount: 2,
      videoMimeType: "video/mp4",
      videoSizeBytes: 820000,
      discoverable: true,
      viewerUids: [],
      reactions: {},
      durationHours: 24,
      audience: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid video duration (> 60s) or invalid chunkCount (> 20) is rejected
  await assertFails(
    aliceDb.collection("statuses").doc("vid_story_bad_dur").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorColor: 1,
      statusType: "video",
      text: "",
      bgColorIndex: 0,
      videoDurationSec: 120,
      videoChunkCount: 2,
      discoverable: true,
      viewerUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice uploads ordered MP4 chunks under statuses/vid_story_1/chunks
  await assertSucceeds(
    aliceDb.collection("statuses").doc("vid_story_1").collection("chunks").doc("c_00").set({
      chunkIndex: 0,
      dataBase64: "AAAAIGZ0eXBpc29tAAACAGlzb20=",
      ownerUid: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("statuses").doc("vid_story_1").collection("chunks").doc("c_01").set({
      chunkIndex: 1,
      dataBase64: "bW9vdgAAAGxtdmhkAAAAAAAAAA==",
      ownerUid: ALICE_UID,
      createdAt: ts,
    })
  );

  // Chunks are immutable (even owner cannot overwrite a published chunk)
  await assertFails(
    aliceDb.collection("statuses").doc("vid_story_1").collection("chunks").doc("c_00").update({
      dataBase64: "dGFtcGVyZWQ=",
    })
  );

  // Bob can read/list chunks of Alice's discoverable video story, but CANNOT inject or delete chunks
  await assertSucceeds(bobDb.collection("statuses").doc("vid_story_1").collection("chunks").get());
  await assertFails(
    bobDb.collection("statuses").doc("vid_story_1").collection("chunks").doc("c_02").set({
      chunkIndex: 2,
      dataBase64: "aW5qZWN0ZWQ=",
      ownerUid: BOB_UID,
      createdAt: ts,
    })
  );
  await assertFails(bobDb.collection("statuses").doc("vid_story_1").collection("chunks").doc("c_00").delete());

  // Verified Mani$oft Admin can moderate/delete video chunks + parent story
  await assertSucceeds(adminDb.collection("statuses").doc("vid_story_1").collection("chunks").doc("c_00").delete());
  await assertSucceeds(adminDb.collection("statuses").doc("vid_story_1").collection("chunks").doc("c_01").delete());
  await assertSucceeds(adminDb.collection("statuses").doc("vid_story_1").delete());

  // Verified Mani$oft Admin configures allowVideoStories & maxVideoStorySeconds (15/30/60); invalid duration rejected
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Video Stories Live",
      bannerSeverity: "info",
      allowStories: true,
      allowVideoStories: true,
      maxVideoStorySeconds: 60,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Invalid Video Cap",
      bannerSeverity: "info",
      allowStories: true,
      allowVideoStories: true,
      maxVideoStorySeconds: 45,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(300),
    })
  );
});

test("14. E2EE in-chat video messages & chunks enforce zero-knowledge participant isolation (admin denied) + PlatformConfig video message controls", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore();
  const bobDb = testEnv.authenticatedContext("bob").firestore();
  const eveDb = testEnv.authenticatedContext("eve").firestore();
  const adminDb = testEnv.authenticatedContext("admin_owner", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();

  const chatId = "dm_alice_bob_vid";
  const msgId = "vid_msg_001";

  // Seed direct chat between Alice and Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantUids: ["alice", "bob"],
      creatorUid: "alice",
      peerUid: "bob",
      creatorName: "Alice",
      peerName: "Bob",
      creatorPublicKey: "ALICE_PUBKEY_BASE64_1234567890",
      peerPublicKey: "BOB_PUBKEY_BASE64_123456789012",
      chatType: "direct",
      disappearingSeconds: 0,
      lastCiphertext: "c2VlZA==",
      lastIv: "MTIzNDU2Nzg5MDEy",
      lastMessageType: "none",
      lastSenderUid: "alice",
      lastMessageAt: pastDate(2000),
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Alice posts an E2EE video message header with chunk metadata
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc(msgId).set({
      chatId,
      senderUid: "alice",
      senderName: "Alice",
      participantUids: ["alice", "bob"],
      messageType: "video",
      ciphertext: "ZW5jcnlwdGVkX2NhcHRpb24=",
      iv: "MTIzNDU2Nzg5MDEy",
      mediaCiphertext: "ZW5jcnlwdGVkX3Bvc3Rlcl9qcGVn",
      mediaIv: "MjM0NTY3ODkwMTIz",
      mediaWidth: 720,
      mediaHeight: 1280,
      mediaMimeType: "video/mp4",
      mediaFileName: "clip_01.mp4",
      mediaDurationSec: 18,
      mediaChunkCount: 2,
      mediaSizeBytes: 780000,
      senderPublicKey: "ALICE_PUBKEY_BASE64_1234567890",
      readBy: ["alice"],
      deleted: false,
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );

  // Alice writes encrypted video chunk 0
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc(msgId)
      .collection("chunks")
      .doc("chunk_000")
      .set({
        chatId,
        messageId: msgId,
        senderUid: "alice",
        participantUids: ["alice", "bob"],
        chunkIndex: 0,
        ciphertext: "QUVTXzI1Nl9HQ01fQ0hVTktfMA==",
        iv: "MzQ1Njc4OTAxMjM0",
        createdAt: pastDate(1400),
      })
  );

  // Bob (participant) can read the encrypted video chunk
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc(msgId)
      .collection("chunks")
      .doc("chunk_000")
      .get()
  );

  // Eve (non-participant) cannot read or write chunks
  await assertFails(
    eveDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc(msgId)
      .collection("chunks")
      .doc("chunk_000")
      .get()
  );

  // Zero-Knowledge guarantee: EVEN Mani$oft Owner Admin CANNOT read private chat video chunks
  await assertFails(
    adminDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc(msgId)
      .collection("chunks")
      .doc("chunk_000")
      .get()
  );

  // Bob cannot spoof a chunk on Alice's message or update/delete Alice's chunk
  await assertFails(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc(msgId)
      .collection("chunks")
      .doc("chunk_001")
      .set({
        chatId,
        messageId: msgId,
        senderUid: "bob",
        participantUids: ["alice", "bob"],
        chunkIndex: 1,
        ciphertext: "c3Bvb2ZlZA==",
        iv: "NDU2Nzg5MDEyMzQ1",
        createdAt: pastDate(1300),
      })
  );
  await assertFails(
    bobDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc(msgId)
      .collection("chunks")
      .doc("chunk_000")
      .delete()
  );

  // Alice can update thread preview with lastMessageType = "video" and star the video message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).update({
      lastCiphertext: "dmlkZW9fcHJldmlldw==",
      lastIv: "NTY3ODkwMTIzNDU2",
      lastMessageType: "video",
      lastSenderUid: "alice",
      lastMessageAt: pastDate(1200),
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc("alice").collection("starred").doc(msgId).set({
      chatId,
      chatTitle: "Bob",
      senderName: "Alice",
      messageType: "video",
      preview: "🎬 Video (0:18)",
      createdAt: pastDate(1100),
      updatedAt: pastDate(1100),
    })
  );

  // Alice can purge her own video chunk on recall
  await assertSucceeds(
    aliceDb
      .collection("chats")
      .doc(chatId)
      .collection("messages")
      .doc(msgId)
      .collection("chunks")
      .doc("chunk_000")
      .delete()
  );

  // Mani$oft Owner Admin can configure allowVideoMessages + maxVideoMessageSeconds (15/30/60 only)
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "E2EE Video Messages Live",
      bannerSeverity: "info",
      allowStories: true,
      allowVideoStories: true,
      maxVideoStorySeconds: 30,
      allowVideoMessages: true,
      maxVideoMessageSeconds: 60,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Invalid Video Message Cap",
      bannerSeverity: "info",
      allowStories: true,
      allowVideoMessages: true,
      maxVideoMessageSeconds: 90,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(300),
    })
  );
});

// 15. Shared Real-Time E2EE Pinned Messages & Mani$oft Shared Pin Controls
test("Shared E2EE Pinned Messages: participant-synced pins, announcement-lock admin enforcement, DM isolation, and platform config bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(3000);

  const dmId = `dm_${ALICE_UID}_${BOB_UID}_pins`;
  const groupId = "grp_pins_governance";

  const makePin = (msgId, pinnedByUid = ALICE_UID, pinnedByName = "Alice") => ({
    messageId: msgId,
    senderName: "Alice",
    pinnedByUid,
    pinnedByName,
    ciphertext: "ZW5jcnlwdGVkX3NoYXJlZF9waW4=",
    iv: "MTIzNDU2Nzg5MDEy",
    pinnedAtMs: Date.now() - 5000,
    expiresAtMs: Date.now() + 86400000,
  });

  // Seed private DM between Alice & Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: BOB_UID,
      creatorName: "Alice",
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

  // Both DM participants (Alice & Bob) can pin/unpin E2EE messages
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).update({
      pinnedMessages: [makePin("m_1")],
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(dmId).update({
      pinnedMessages: [makePin("m_1"), makePin("m_2", BOB_UID, "Bob")],
      updatedAt: pastDate(1900),
    })
  );

  // More than 5 pins rejected server-side
  await assertFails(
    aliceDb.collection("chats").doc(dmId).update({
      pinnedMessages: [
        makePin("m_1"),
        makePin("m_2"),
        makePin("m_3"),
        makePin("m_4"),
        makePin("m_5"),
        makePin("m_6"),
      ],
      updatedAt: pastDate(1800),
    })
  );

  // Outsider Eve AND Mani$oft Owner Admin CANNOT modify private DM pins
  await assertFails(
    eveDb.collection("chats").doc(dmId).update({
      pinnedMessages: [],
      updatedAt: pastDate(1700),
    })
  );
  await assertFails(
    adminDb.collection("chats").doc(dmId).update({
      pinnedMessages: [],
      updatedAt: pastDate(1600),
    })
  );

  // Seed announcement-locked Group (Alice = admin, Bob = regular member)
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: groupId,
      creatorName: "Alice",
      peerName: "Pin Squad",
      creatorPublicKey: SAMPLE_PUBKEY,
      peerPublicKey: SAMPLE_PUBKEY,
      chatType: "group",
      groupName: "Pin Squad",
      groupColor: 1,
      adminUids: [ALICE_UID],
      adminOnlyPosting: true,
      groupSlowModeSeconds: 0,
      encryptedGroupKeys: {},
      pinnedMessages: [],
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

  // Regular member Bob is BLOCKED from pinning in an announcement-locked group; Group Admin Alice SUCCEEDS
  await assertFails(
    bobDb.collection("chats").doc(groupId).update({
      pinnedMessages: [makePin("g_1", BOB_UID, "Bob")],
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).update({
      pinnedMessages: [makePin("g_1", ALICE_UID, "Alice")],
      updatedAt: pastDate(1400),
    })
  );

  // Mani$oft Owner Admin configures allowSharedPins & maxPinnedMessagesPerChat (1/3/5 only)
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Shared E2EE Pins Active",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowSharedPins: true,
      maxPinnedMessagesPerChat: 5,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Invalid Pin Cap",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowSharedPins: true,
      maxPinnedMessagesPerChat: 9,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(900),
    })
  );
});

// 16. Smart Expiring & Seat-Capped Group Invite Passes + Atomic Self-Join + Mani$oft Governance
test("Group Invite Passes: zero-enumeration exact GET, admin mint/revoke, atomic self-join, expired/capped blocks, and owner controls", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_uid").firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(3000);
  const groupId = "grp_invite_pass_test";
  const activeCode = "AB23CD45";
  const cappedCode = "EF67GH89";
  const expiredCode = "JK23MN45";

  // Seed E2EE Group with Alice as admin and Bob as regular member
  await assertSucceeds(
    aliceDb.collection("chats").doc(groupId).set({
      participantUids: [ALICE_UID, BOB_UID],
      creatorUid: ALICE_UID,
      peerUid: groupId,
      creatorName: "Alice",
      peerName: "Elzi Builders",
      creatorPublicKey: SAMPLE_PUBKEY,
      peerPublicKey: SAMPLE_PUBKEY,
      chatType: "group",
      groupName: "Elzi Builders",
      groupColor: 2,
      groupDescription: "Zero-knowledge engineering group",
      adminUids: [ALICE_UID],
      adminOnlyPosting: false,
      groupSlowModeSeconds: 0,
      encryptedGroupKeys: {},
      pinnedMessages: [],
      inviteCode: "",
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

  // Outsider Eve CANNOT self-join a group that has NO active invite pass
  await assertFails(
    eveDb.collection("chats").doc(groupId).update({
      participantUids: [ALICE_UID, BOB_UID, EVE_UID],
      updatedAt: pastDate(2500),
    })
  );

  // Regular member Bob CANNOT mint a Group Invite Pass
  await assertFails(
    bobDb.collection("group_invites").doc(activeCode).set({
      chatId: groupId,
      groupName: "Elzi Builders",
      groupColor: 2,
      groupDescription: "Zero-knowledge engineering group",
      createdByUid: BOB_UID,
      createdByName: "Bob",
      memberCount: 2,
      usesCount: 0,
      maxUses: 5,
      expiresAtMs: Date.now() + 86400000,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Group Admin Alice mints an active invite pass and links it to chats/{groupId} in an atomic WriteBatch
  const mintBatch = aliceDb.batch();
  mintBatch.set(aliceDb.collection("group_invites").doc(activeCode), {
    chatId: groupId,
    groupName: "Elzi Builders",
    groupColor: 2,
    groupDescription: "Zero-knowledge engineering group",
    createdByUid: ALICE_UID,
    createdByName: "Alice",
    memberCount: 2,
    usesCount: 0,
    maxUses: 5,
    expiresAtMs: Date.now() + 86400000,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  });
  mintBatch.update(aliceDb.collection("chats").doc(groupId), {
    inviteCode: activeCode,
    updatedAt: pastDate(2000),
  });
  await assertSucceeds(mintBatch.commit());

  // Zero-enumeration: Eve CAN exact-GET the invite code she was given, but CANNOT list /group_invites
  await assertSucceeds(eveDb.collection("group_invites").doc(activeCode).get());
  await assertFails(eveDb.collection("group_invites").get());
  // Mani$oft Owner Admin CAN list /group_invites for governance oversight
  await assertSucceeds(adminDb.collection("group_invites").get());

  // Eve CANNOT increment usesCount alone without actually joining the group
  await assertFails(
    eveDb.collection("group_invites").doc(activeCode).update({
      usesCount: 1,
      memberCount: 3,
      updatedAt: pastDate(1800),
    })
  );

  // Eve atomically joins the group via active invite pass (WriteBatch: chats.participantUids + group_invites.usesCount/memberCount)
  const joinBatch = eveDb.batch();
  joinBatch.update(eveDb.collection("chats").doc(groupId), {
    participantUids: [ALICE_UID, BOB_UID, EVE_UID],
    updatedAt: pastDate(1500),
  });
  joinBatch.update(eveDb.collection("group_invites").doc(activeCode), {
    usesCount: 1,
    memberCount: 3,
    updatedAt: pastDate(1500),
  });
  await assertSucceeds(joinBatch.commit());

  // Mani$oft Owner Admin revokes the invite pass and clears chats.inviteCode
  await assertSucceeds(
    adminDb.collection("group_invites").doc(activeCode).update({
      active: false,
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    adminDb.collection("chats").doc(groupId).update({
      inviteCode: "",
      updatedAt: pastDate(1200),
    })
  );

  // Carol is BLOCKED from joining after revocation
  const blockedJoin = carolDb.batch();
  blockedJoin.update(carolDb.collection("chats").doc(groupId), {
    participantUids: [ALICE_UID, BOB_UID, EVE_UID, "carol_uid"],
    updatedAt: pastDate(1000),
  });
  blockedJoin.update(carolDb.collection("group_invites").doc(activeCode), {
    usesCount: 2,
    memberCount: 4,
    updatedAt: pastDate(1000),
  });
  await assertFails(blockedJoin.commit());

  // Seed an expired invite pass & link it — Carol MUST be blocked from joining
  const expiredBatch = aliceDb.batch();
  expiredBatch.set(aliceDb.collection("group_invites").doc(expiredCode), {
    chatId: groupId,
    groupName: "Elzi Builders",
    groupColor: 2,
    groupDescription: "Expired pass",
    createdByUid: ALICE_UID,
    createdByName: "Alice",
    memberCount: 3,
    usesCount: 0,
    maxUses: 5,
    expiresAtMs: Date.now() - 60000,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  });
  expiredBatch.update(aliceDb.collection("chats").doc(groupId), {
    inviteCode: expiredCode,
    updatedAt: pastDate(900),
  });
  await assertSucceeds(expiredBatch.commit());

  const expiredJoin = carolDb.batch();
  expiredJoin.update(carolDb.collection("chats").doc(groupId), {
    participantUids: [ALICE_UID, BOB_UID, EVE_UID, "carol_uid"],
    updatedAt: pastDate(800),
  });
  expiredJoin.update(carolDb.collection("group_invites").doc(expiredCode), {
    usesCount: 1,
    memberCount: 4,
    updatedAt: pastDate(800),
  });
  await assertFails(expiredJoin.commit());

  // Invalid maxUses value (e.g. 99) is rejected server-side
  await assertFails(
    aliceDb.collection("group_invites").doc(cappedCode).set({
      chatId: groupId,
      groupName: "Elzi Builders",
      groupColor: 2,
      groupDescription: "Invalid cap",
      createdByUid: ALICE_UID,
      createdByName: "Alice",
      memberCount: 3,
      usesCount: 0,
      maxUses: 99,
      expiresAtMs: 0,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Mani$oft Owner Admin can toggle allowGroupInvites in platform_config
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Group Invite Passes Ready",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowGroupInvites: false,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(500),
    })
  );
});

// 17. Privacy-First Verified Broadcast Channels & Mani$oft Channel Governance (/channels/{channelId})
test("BroadcastChannels: blocks self-verification forgery, isolates follow/unfollow, allows owner posts & follower reactions, and enforces Mani$oft governance", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(3000);
  const channelId = "ch_tech_pulse_01";
  const postId = "post_launch_01";

  // Unauthenticated cannot read or write channels
  await assertFails(unauthDb.collection("channels").get());

  // Regular user Alice CANNOT forge verified=true or official=true on channel creation
  await assertFails(
    aliceDb.collection("channels").doc(channelId).set({
      name: "Fake Official",
      handle: "fake_official",
      description: "Trying to spoof verified badge",
      category: "Official",
      accentColor: 1,
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      verified: true,
      official: false,
      suspended: false,
      followerUids: [ALICE_UID],
      pinnedPostId: null,
      pinnedPostPreview: null,
      lastPostPreview: "",
      postCount: 0,
      lastPostAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user Alice CAN create an unverified community channel
  await assertSucceeds(
    aliceDb.collection("channels").doc(channelId).set({
      name: "Tech Pulse",
      handle: "tech_pulse",
      description: "Daily engineering notes",
      category: "Tech",
      accentColor: 2,
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      verified: false,
      official: false,
      suspended: false,
      followerUids: [ALICE_UID],
      pinnedPostId: null,
      pinnedPostPreview: null,
      lastPostPreview: "",
      postCount: 0,
      lastPostAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read channels and atomically follow himself ONLY
  await assertSucceeds(bobDb.collection("channels").doc(channelId).get());
  await assertSucceeds(
    bobDb.collection("channels").doc(channelId).update({
      followerUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(2500),
    })
  );

  // Eve CANNOT remove Bob or add Bob/Alice arbitrarily — only herself
  await assertFails(
    eveDb.collection("channels").doc(channelId).update({
      followerUids: [ALICE_UID, EVE_UID],
      updatedAt: pastDate(2400),
    })
  );
  // Bob CANNOT verify his own or Alice's channel
  await assertFails(
    bobDb.collection("channels").doc(channelId).update({
      verified: true,
      updatedAt: pastDate(2300),
    })
  );
  // Bob CANNOT publish a post in Alice's channel
  await assertFails(
    bobDb.collection("channels").doc(channelId).collection("posts").doc("spoof_post").set({
      channelId,
      authorUid: BOB_UID,
      authorName: "Bob",
      text: "Unauthorized broadcast!",
      imageBase64: null,
      reactions: {},
      viewerUids: [BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice atomically publishes a broadcast post + updates channel preview/postCount
  const pubBatch = aliceDb.batch();
  pubBatch.set(aliceDb.collection("channels").doc(channelId).collection("posts").doc(postId), {
    channelId,
    authorUid: ALICE_UID,
    authorName: "Alice",
    text: "Welcome to Tech Pulse on Elzi!",
    imageBase64: null,
    reactions: {},
    viewerUids: [ALICE_UID],
    createdAt: ts,
    updatedAt: ts,
  });
  pubBatch.update(aliceDb.collection("channels").doc(channelId), {
    lastPostPreview: "Welcome to Tech Pulse on Elzi!",
    lastPostAt: pastDate(2100),
    postCount: 1,
    updatedAt: pastDate(2100),
  });
  await assertSucceeds(pubBatch.commit());

  // Alice pins the post on her channel
  await assertSucceeds(
    aliceDb.collection("channels").doc(channelId).update({
      pinnedPostId: postId,
      pinnedPostPreview: "Welcome to Tech Pulse on Elzi!",
      updatedAt: pastDate(2000),
    })
  );

  // Follower Bob can react and record a view on Alice's post, but CANNOT alter post text or delete it
  await assertSucceeds(
    bobDb.collection("channels").doc(channelId).collection("posts").doc(postId).update({
      reactions: { [BOB_UID]: "🔥" },
      updatedAt: pastDate(1900),
    })
  );
  await assertSucceeds(
    bobDb.collection("channels").doc(channelId).collection("posts").doc(postId).update({
      viewerUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1800),
    })
  );
  await assertFails(
    bobDb.collection("channels").doc(channelId).collection("posts").doc(postId).update({
      text: "Tampered post text",
      updatedAt: pastDate(1700),
    })
  );
  await assertFails(
    bobDb.collection("channels").doc(channelId).collection("posts").doc(postId).delete()
  );

  // Bob can cleanly unfollow himself
  await assertSucceeds(
    bobDb.collection("channels").doc(channelId).update({
      followerUids: [ALICE_UID],
      updatedAt: pastDate(1600),
    })
  );

  // Mani$oft Owner Admin can verify and later suspend Alice's channel
  await assertSucceeds(
    adminDb.collection("channels").doc(channelId).update({
      verified: true,
      suspended: false,
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    adminDb.collection("channels").doc(channelId).update({
      verified: true,
      suspended: true,
      updatedAt: pastDate(1400),
    })
  );

  // Once suspended, Alice is BLOCKED from publishing new posts
  await assertFails(
    aliceDb.collection("channels").doc(channelId).collection("posts").doc("blocked_post").set({
      channelId,
      authorUid: ALICE_UID,
      authorName: "Alice",
      text: "Should be blocked while suspended",
      imageBase64: null,
      reactions: {},
      viewerUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Mani$oft Owner Admin CAN launch an Official Verified Channel and toggle allowChannels globally
  await assertSucceeds(
    adminDb.collection("channels").doc("ch_elzi_official").set({
      name: "Elzi Official",
      handle: "elzi_official",
      description: "Verified releases & security advisories.",
      category: "Official",
      accentColor: 0,
      ownerUid: "manisoft_owner_uid",
      ownerName: "ELZI| • |MANI$OFT",
      verified: true,
      official: true,
      suspended: false,
      followerUids: ["manisoft_owner_uid"],
      pinnedPostId: null,
      pinnedPostPreview: null,
      lastPostPreview: "",
      postCount: 0,
      lastPostAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Elzi v2.3 Channels Live",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowGroupInvites: true,
      allowChannels: true,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(500),
    })
  );

  // Mani$oft Owner Admin can delete a moderated channel
  await assertSucceeds(adminDb.collection("channels").doc(channelId).delete());
});

test("18. Expiring Zero-Enumeration E2EE Call Invite Links (/call_invites/{code}) enforce exact-code get, anti-enumeration list, safe redemption, expiry, and Mani$oft governance", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("manisoft_owner_uid", {
    email: "manifestsubeno@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(2000);
  const code = "CALL7K9M";
  const futureExpiryMs = Date.now() + 24 * 3600 * 1000;

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("call_invites").doc(code).get());
  await assertFails(unauthDb.collection("call_invites").get());

  // Invalid code format rejected on create
  await assertFails(
    aliceDb.collection("call_invites").doc("bad-code").set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      hostColor: 1,
      callType: "video",
      topic: "Design Sync",
      usesCount: 0,
      expiresAtMs: futureExpiryMs,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice creates a valid active E2EE Video Call Invite Link
  await assertSucceeds(
    aliceDb.collection("call_invites").doc(code).set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      hostColor: 1,
      callType: "video",
      topic: "Design Sync",
      usesCount: 0,
      expiresAtMs: futureExpiryMs,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob CAN exact-get the link by code to preview host/topic/type
  await assertSucceeds(bobDb.collection("call_invites").doc(code).get());

  // Zero-enumeration: Bob CANNOT list /call_invites globally or query Alice's links
  await assertFails(bobDb.collection("call_invites").get());
  await assertFails(
    bobDb.collection("call_invites").where("hostUid", "==", ALICE_UID).get()
  );

  // Alice CAN list her own call links, and Mani$oft Admin CAN list all call links
  await assertSucceeds(
    aliceDb.collection("call_invites").where("hostUid", "==", ALICE_UID).get()
  );
  await assertSucceeds(adminDb.collection("call_invites").get());

  // Alice CANNOT self-redeem her own call link
  await assertFails(
    aliceDb.collection("call_invites").doc(code).update({
      usesCount: 1,
      updatedAt: pastDate(1900),
    })
  );

  // Bob CAN redeem the active call link (usesCount 0 -> 1)
  await assertSucceeds(
    bobDb.collection("call_invites").doc(code).update({
      usesCount: 1,
      updatedAt: pastDate(1800),
    })
  );

  // Bob CANNOT jump usesCount by >1 or tamper with topic/active/hostUid
  await assertFails(
    bobDb.collection("call_invites").doc(code).update({
      usesCount: 5,
      updatedAt: pastDate(1700),
    })
  );
  await assertFails(
    bobDb.collection("call_invites").doc(code).update({
      active: false,
      updatedAt: pastDate(1700),
    })
  );
  await assertFails(
    bobDb.collection("call_invites").doc(code).update({
      topic: "Hijacked",
      updatedAt: pastDate(1700),
    })
  );

  // Expired link cannot be redeemed
  const expiredCode = "EXPD9K2P";
  await assertSucceeds(
    aliceDb.collection("call_invites").doc(expiredCode).set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      hostColor: 1,
      callType: "voice",
      topic: "Old Standup",
      usesCount: 0,
      expiresAtMs: Date.now() - 60_000,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("call_invites").doc(expiredCode).update({
      usesCount: 1,
      updatedAt: pastDate(1600),
    })
  );

  // Mani$oft Owner Admin revokes Alice's active call link; Eve is then blocked from redeeming
  await assertSucceeds(
    adminDb.collection("call_invites").doc(code).update({
      active: false,
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    eveDb.collection("call_invites").doc(code).update({
      usesCount: 2,
      updatedAt: pastDate(1400),
    })
  );

  // Mani$oft Owner Admin toggles allowCallLinks globally in /platform_config/global
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerText: "Elzi v2.4 Call Links Live",
      bannerSeverity: "info",
      allowStories: true,
      allowCalls: true,
      allowVideoCalls: true,
      allowCallLinks: true,
      allowBurnMessages: true,
      allowBroadcasts: true,
      allowGroupInvites: true,
      allowChannels: true,
      maintenanceMode: false,
      updatedBy: "ELZI| • |MANI$OFT",
      updatedAt: pastDate(400),
    })
  );

  // Host or Mani$oft Admin can delete a call invite; Eve cannot
  await assertFails(eveDb.collection("call_invites").doc(code).delete());
  await assertSucceeds(adminDb.collection("call_invites").doc(code).delete());
});









