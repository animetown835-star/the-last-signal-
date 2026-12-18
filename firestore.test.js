const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_signal_123";
const BOB_UID = "bob_signal_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCheckpointPayload(uid, timestamp = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    zoneName: "Forest Outpost",
    playerX: 1.5,
    playerY: 0.0,
    playerZ: 14.2,
    yaw: 0.45,
    battery: 87.5,
    flashlightActive: true,
    collectedIdsCsv: "batt_forest_1,doc_forest_log",
    unlockedDoorIdsCsv: "door_facility_entry",
    missionIndex: 2,
    elapsedSeconds: 184,
    difficulty: "STANDARD",
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validExpeditionPayload(uid, timestamp = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    endingType: "BROADCAST_TRUTH",
    difficulty: "NIGHTMARE",
    cluesFound: 4,
    elapsedSeconds: 612,
    createdAt: timestamp,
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

test("Unauthenticated user cannot read, list, or write checkpoints or expeditions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("checkpoints").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkpoints")
      .doc("latest")
      .set(validCheckpointPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expeditions").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expeditions")
      .doc("run_1")
      .set(validExpeditionPayload(ALICE_UID))
  );
});

test("Owner can create, update, get, and list their own checkpoint matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cpRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("checkpoints")
    .doc("latest");

  const created = new Date(Date.now() - 10000);
  await assertSucceeds(cpRef.set(validCheckpointPayload(ALICE_UID, created)));

  // Partial update payload mirrored from CloudProgressRepository.saveCheckpoint()
  await assertSucceeds(
    cpRef.update({
      zoneName: "Underground Lab",
      playerX: -4.2,
      playerY: -2.0,
      playerZ: -18.5,
      yaw: 1.2,
      battery: 64.0,
      flashlightActive: false,
      collectedIdsCsv: "batt_forest_1,doc_forest_log,key_lab_core",
      unlockedDoorIdsCsv: "door_facility_entry,door_lab_keypad",
      missionIndex: 4,
      elapsedSeconds: 410,
      difficulty: "STANDARD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List query matching CloudProgressRepository.observeLatestCheckpoint()
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkpoints")
      .limit(1)
      .get()
  );

  await assertSucceeds(cpRef.get());
});

test("Cross-user isolation blocks Bob from reading, listing, updating, or deleting Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkpoints")
      .doc("latest")
      .set(validCheckpointPayload(ALICE_UID));
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expeditions")
      .doc("exp_1")
      .set(validExpeditionPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkpoints")
      .doc("latest")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("checkpoints").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkpoints")
      .doc("latest")
      .update({ battery: 10, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("checkpoints")
      .doc("latest")
      .delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expeditions").get()
  );
});

test("Security rules reject @DocumentId 'id', ghost fields, immutable mutation, future timestamps, and out-of-range fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cpCollection = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("checkpoints");

  // Reject @DocumentId 'id' inside payload body
  const withDocId = validCheckpointPayload(ALICE_UID);
  withDocId.id = "latest";
  await assertFails(cpCollection.doc("with_id").set(withDocId));

  // Reject shadow ghost field
  const withGhost = validCheckpointPayload(ALICE_UID);
  withGhost.isAdmin = true;
  await assertFails(cpCollection.doc("ghost").set(withGhost));

  // Reject userId spoofing
  await assertFails(cpCollection.doc("spoof").set(validCheckpointPayload(BOB_UID)));

  // Reject future timestamp
  await assertFails(
    cpCollection.doc("future").set(
      validCheckpointPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Reject out-of-bounds battery (> 100) and invalid difficulty enum casing
  const badBattery = validCheckpointPayload(ALICE_UID);
  badBattery.battery = 150.0;
  await assertFails(cpCollection.doc("bad_batt").set(badBattery));

  const badDifficulty = validCheckpointPayload(ALICE_UID);
  badDifficulty.difficulty = "standard";
  await assertFails(cpCollection.doc("bad_diff").set(badDifficulty));

  // Create valid checkpoint, then reject immutable createdAt/userId update
  await assertSucceeds(
    cpCollection.doc("latest").set(validCheckpointPayload(ALICE_UID))
  );
  await assertFails(
    cpCollection.doc("latest").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    cpCollection.doc("latest").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Expedition records support owner create/list/delete and block client updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const expRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("expeditions")
    .doc("run_001");

  await assertSucceeds(expRef.set(validExpeditionPayload(ALICE_UID)));

  // Exact query mirrored from CloudProgressRepository.observeExpeditions()
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expeditions")
      .orderBy("createdAt", "desc")
      .limit(10)
      .get()
  );

  // Expedition archive is immutable (update blocked)
  await assertFails(expRef.update({ cluesFound: 4 }));

  // Owner can clear expedition log entry
  await assertSucceeds(expRef.delete());
});
