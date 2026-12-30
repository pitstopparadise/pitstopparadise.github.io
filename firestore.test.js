const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver_01";
const BOB_UID = "bob_driver_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validReportPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 1000);
  return {
    userId,
    reporterName: "Marko P.",
    type: "RADAR",
    zone: "Barič",
    direction: "Ka Beogradu",
    note: "Mobilni radar kod pumpe",
    speedLimit: 50,
    latitude: 44.6502,
    longitude: 20.2588,
    status: "ACTIVE",
    confirmCount: 1,
    clearedCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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

test("Unauthenticated user cannot read or write reports or profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb
      .collection("reports")
      .where("createdAt", ">=", new Date(Date.now() - 2 * 60 * 60 * 1000))
      .get()
  );
  await assertFails(
    unauthDb
      .collection("reports")
      .doc("rep_unauth")
      .set(validReportPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Driver can create valid active report, query active feed, and reject invalid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid create matching Kotlin TrafficReport payload (no `id` field)
  await assertSucceeds(
    aliceDb
      .collection("reports")
      .doc("rep_001")
      .set(validReportPayload(ALICE_UID))
  );

  // Filtered live query matching Kotlin RadarRepository.observeActiveReports() (last 2 hours)
  await assertSucceeds(
    aliceDb
      .collection("reports")
      .where("createdAt", ">=", new Date(Date.now() - 2 * 60 * 60 * 1000))
      .get()
  );

  // Query older than 180m skew window denied
  await assertFails(
    aliceDb
      .collection("reports")
      .where("createdAt", ">=", new Date(Date.now() - 4 * 60 * 60 * 1000))
      .get()
  );

  // Reject report with spoofed userId
  await assertFails(
    aliceDb
      .collection("reports")
      .doc("rep_spoof")
      .set(validReportPayload(BOB_UID))
  );

  // Reject report with ghost field (`id` forbidden when @DocumentId is used)
  await assertFails(
    aliceDb
      .collection("reports")
      .doc("rep_id_field")
      .set(validReportPayload(ALICE_UID, { id: "rep_id_field" }))
  );

  // Reject coordinates outside Obrenovac region
  await assertFails(
    aliceDb
      .collection("reports")
      .doc("rep_far")
      .set(validReportPayload(ALICE_UID, { latitude: 40.0, longitude: 20.2 }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("reports")
      .doc("rep_future")
      .set(
        validReportPayload(ALICE_UID, {
          createdAt: new Date(Date.now() + 60000),
          updatedAt: new Date(Date.now() + 60000),
        })
      )
  );
});

test("Owner can edit own active report or delete it; other driver cannot overwrite or delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("reports")
      .doc("rep_own")
      .set(validReportPayload(ALICE_UID))
  );

  // Owner edit succeeds
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_own").update({
      note: "Pomerili su se 200m napred",
      speedLimit: 60,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner cannot mutate createdAt
  await assertFails(
    aliceDb.collection("reports").doc("rep_own").update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Other driver cannot edit note or delete
  await assertFails(
    bobDb.collection("reports").doc("rep_own").update({
      note: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("reports").doc("rep_own").delete());

  // Unfiltered query on top-level collection fails
  await assertFails(bobDb.collection("reports").get());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("reports").doc("rep_own").delete());
});

test("Community atomic voting works once per driver and auto-clears at 3 CLEAR votes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_driver_03").firestore();
  const daveDb = testEnv.authenticatedContext("dave_driver_04").firestore();

  const repRef = aliceDb.collection("reports").doc("rep_vote");
  await assertSucceeds(repRef.set(validReportPayload(ALICE_UID)));

  // Bob cannot increment confirmCount WITHOUT creating a vote doc
  await assertFails(
    bobDb.collection("reports").doc("rep_vote").update({
      confirmCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob atomically votes CONFIRM
  const bobBatch = bobDb.batch();
  bobBatch.set(
    bobDb.collection("reports").doc("rep_vote").collection("votes").doc(BOB_UID),
    {
      userId: BOB_UID,
      voteType: "CONFIRM",
      createdAt: new Date(Date.now() - 500),
    }
  );
  bobBatch.update(bobDb.collection("reports").doc("rep_vote"), {
    confirmCount: 2,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(bobBatch.commit());

  // Bob cannot vote a second time
  await assertFails(
    bobDb
      .collection("reports")
      .doc("rep_vote")
      .collection("votes")
      .doc(BOB_UID)
      .set({
        userId: BOB_UID,
        voteType: "CLEAR",
        createdAt: new Date(Date.now() - 300),
      })
  );

  // 3 distinct drivers vote CLEAR -> transitions status to CLEARED
  for (const [uid, db, nextCleared, nextStatus] of [
    ["eve_05", testEnv.authenticatedContext("eve_05").firestore(), 1, "ACTIVE"],
    ["carol_driver_03", carolDb, 2, "ACTIVE"],
    ["dave_driver_04", daveDb, 3, "CLEARED"],
  ]) {
    const b = db.batch();
    b.set(db.collection("reports").doc("rep_vote").collection("votes").doc(uid), {
      userId: uid,
      voteType: "CLEAR",
      createdAt: new Date(Date.now() - 200),
    });
    b.update(db.collection("reports").doc("rep_vote"), {
      clearedCount: nextCleared,
      status: nextStatus,
      updatedAt: new Date(Date.now() - 200),
    });
    await assertSucceeds(b.commit());
  }

  // Once CLEARED, terminal state locks further updates
  await assertFails(
    aliceDb.collection("reports").doc("rep_vote").update({
      note: "Trying to reopen",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("User profiles are strictly isolated to owner for PII protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Marko",
      email: "marko@example.com",
      preferredZone: "Centar",
      reportsSubmitted: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner can read own profile
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Another driver cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Spoof",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Ephemeral chat messages enforce auth, text bounds, 30m window, and immutability", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const nowTs = new Date(Date.now() - 1000);
  const oldTs = new Date(Date.now() - 75 * 60 * 1000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("msg_001").set({
      userId: ALICE_UID,
      senderName: "Marko",
      text: "Gužva kod mosta na Savi",
      createdAt: nowTs,
    })
  );

  // Unauth cannot read or write
  await assertFails(
    unauthDb
      .collection("chat_messages")
      .where("createdAt", ">=", new Date(Date.now() - 30 * 60 * 1000))
      .get()
  );

  // Reject attachments / extra fields
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_img").set({
      userId: ALICE_UID,
      senderName: "Marko",
      text: "Slika",
      imageUrl: "https://example.com/a.jpg",
      createdAt: nowTs,
    })
  );

  // Reject spoofed sender
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_spoof").set({
      userId: BOB_UID,
      senderName: "Bob",
      text: "Fake",
      createdAt: nowTs,
    })
  );

  // Reject text > 300 chars or empty
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_long").set({
      userId: ALICE_UID,
      senderName: "Marko",
      text: "a".repeat(301),
      createdAt: nowTs,
    })
  );
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_empty").set({
      userId: ALICE_UID,
      senderName: "Marko",
      text: "",
      createdAt: nowTs,
    })
  );

  // Filtered recent query succeeds
  await assertSucceeds(
    bobDb
      .collection("chat_messages")
      .where("createdAt", ">=", new Date(Date.now() - 30 * 60 * 1000))
      .get()
  );

  // Unfiltered query denied
  await assertFails(bobDb.collection("chat_messages").get());

  // Expired query denied
  await assertFails(
    bobDb.collection("chat_messages").where("createdAt", ">=", oldTs).get()
  );

  // Immutable: no updates allowed, only owner can delete
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_001").update({ text: "Izmena" })
  );
  await assertFails(bobDb.collection("chat_messages").doc("msg_001").delete());
  await assertSucceeds(aliceDb.collection("chat_messages").doc("msg_001").delete());
});

test("Presence heartbeat tracks online count and approximate location safely without PII", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const nowTs = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      lastSeenAt: nowTs,
      lat: 44.655,
      lon: 20.200,
    })
  );

  // Backward-compatible without coords
  await assertSucceeds(
    bobDb.collection("presence").doc(BOB_UID).set({
      userId: BOB_UID,
      lastSeenAt: nowTs,
    })
  );

  // Reject coordinates outside Obrenovac region
  await assertFails(
    aliceDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      lastSeenAt: nowTs,
      lat: 40.0,
      lon: 20.2,
    })
  );

  // Reject PII fields
  await assertFails(
    aliceDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "leak@example.com",
      lastSeenAt: nowTs,
    })
  );

  // Cannot spoof another user's presence
  await assertFails(
    bobDb.collection("presence").doc(ALICE_UID).set({
      userId: ALICE_UID,
      lastSeenAt: nowTs,
    })
  );

  // Unauth cannot read count
  await assertFails(
    unauthDb
      .collection("presence")
      .where("lastSeenAt", ">=", new Date(Date.now() - 5 * 60 * 1000))
      .get()
  );

  // Signed-in driver can query active presence within 5m window
  await assertSucceeds(
    bobDb
      .collection("presence")
      .where("lastSeenAt", ">=", new Date(Date.now() - 5 * 60 * 1000))
      .get()
  );

  // Unfiltered presence query denied
  await assertFails(bobDb.collection("presence").get());

  // Only owner can delete own heartbeat
  await assertFails(bobDb.collection("presence").doc(ALICE_UID).delete());
  await assertSucceeds(aliceDb.collection("presence").doc(ALICE_UID).delete());
});

test("Verified Admin account can edit or delete any report and delete any chat message", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_uid_01", {
      email: "pitstopparadise@gmail.com",
      email_verified: true,
    })
    .firestore();
  const fakeAdminDb = testEnv
    .authenticatedContext("fake_admin_uid", {
      email: "pitstopparadise@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertSucceeds(
    aliceDb
      .collection("reports")
      .doc("rep_mod")
      .set(validReportPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("msg_mod").set({
      userId: ALICE_UID,
      senderName: "Marko",
      text: "Test poruka",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Unverified matching email CANNOT moderate
  await assertFails(
    fakeAdminDb.collection("reports").doc("rep_mod").delete()
  );
  await assertFails(
    fakeAdminDb.collection("chat_messages").doc("msg_mod").delete()
  );

  // Verified admin CAN edit and delete Alice's report & chat message
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_mod").update({
      note: "Admin izmena",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("reports").doc("rep_mod").delete());
  await assertSucceeds(adminDb.collection("chat_messages").doc("msg_mod").delete());
});
