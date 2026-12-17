const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_hill_123";
const BOB_UID = "bob_hill_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, now) {
  return {
    userId: uid,
    driverName: "Ace Driver",
    coins: 2500,
    totalDistanceMeters: 0,
    totalCoinsEarned: 0,
    bestDistanceCountryside: 0,
    bestDistanceCanyon: 0,
    bestDistanceArctic: 0,
    bestDistanceMoon: 0,
    selectedVehicleId: "buggy",
    selectedTrackId: "countryside",
    unlockedVehicles: ["buggy"],
    unlockedTracks: ["countryside"],
    createdAt: now,
    updatedAt: now,
  };
}

function validVehiclePayload(vehicleId, now) {
  return {
    vehicleId,
    engineLevel: 1,
    suspensionLevel: 1,
    tiresLevel: 1,
    fuelTankLevel: 1,
    nitroLevel: 1,
    paintHex: "#FF6B1A",
    wheelStyle: "classic",
    spoilerEquipped: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validRunPayload(now) {
  return {
    vehicleId: "buggy",
    trackId: "countryside",
    distanceMeters: 420,
    coinsCollected: 650,
    airTimeBonus: 120,
    flipsCount: 2,
    endReason: "out_of_fuel",
    createdAt: now,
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

test("Unauthenticated context: cannot read or write profile, vehicles, or runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vehicles").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("runs").get());
});

test("Owner can create and partially update PlayerProfile; rejects cross-user & ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Partial update on coins & track best
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 3150,
      bestDistanceCountryside: 420,
      totalDistanceMeters: 420,
      totalCoinsEarned: 650,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject changing immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID, new Date(Date.now() + 60000)))
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 0, updatedAt: new Date(Date.now() - 500) }));
  // List on /users blocked
  await assertFails(aliceDb.collection("users").get());
});

test("Owner can manage VehicleConfig subcollection with strict bounds & cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("buggy")
      .set(validVehiclePayload("buggy", created))
  );

  // Empty or populated subcollection list succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );

  // Upgrade engineLevel & paintHex
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("buggy").update({
      engineLevel: 2,
      paintHex: "#00E5FF",
      wheelStyle: "neon",
      spoilerEquipped: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject engineLevel > 10
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("buggy").update({
      engineLevel: 11,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mismatched vehicleId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("monster")
      .set(validVehiclePayload("buggy", created))
  );

  // Cross-user list/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vehicles").get());
});

test("Owner can create and list immutable RaceRun logs; updates & deletes blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1")
      .set(validRunPayload(created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").orderBy("createdAt", "desc").limit(20).get()
  );

  // Immutable: update and delete must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").update({ distanceMeters: 99999 })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").doc("run_1").delete()
  );

  // Cross-user blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("runs").get());
});
