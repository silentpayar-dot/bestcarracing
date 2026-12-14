const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_racer_1";
const BOB_UID = "bob_racer_2";
const ADMIN_UID = "admin_owner";
const ADMIN_EMAIL = "silentpayar@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

function validUserProfile(uid) {
  const ts = nowMinus(2000);
  return {
    userId: uid,
    displayName: "SpeedKing",
    countryCode: "US",
    coins: 2500,
    xp: 0,
    level: 1,
    wins: 0,
    racesCompleted: 0,
    selectedCarId: "apex_gt",
    selectedColorHex: "#FF2A4B",
    underglowHex: "#00E5FF",
    spoilerStyle: "GT_WING",
    vipUnlocked: false,
    adsRemoved: false,
    ownedCarIds: ["apex_gt"],
    speedLevel: 1,
    accelLevel: 1,
    handlingLevel: 1,
    nitroLevel: 1,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("leaderboards").where("publicEntry", "==", true).get());
  await assertFails(unauthDb.collection("race_rooms").where("publicRoom", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
});

test("Owner can create and partially update profile; cross-user & ghost-field writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));

  // Partial update including premium car customization succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 3000,
      speedLevel: 2,
      underglowHex: "#18D860",
      spoilerStyle: "HYPER_CARBON",
      updatedAt: nowMinus(500),
    })
  );

  // Invalid spoiler enum fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      spoilerStyle: "INVALID_WING",
      updatedAt: nowMinus(400),
    })
  );

  // Immutable createdAt change fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: nowMinus(100),
      updatedAt: nowMinus(100),
    })
  );

  // Ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: nowMinus(100),
    })
  );

  // Cross-user read/write/list fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 0, updatedAt: nowMinus(100) }));
  await assertFails(bobDb.collection("users").get());
});

test("Spoofed admin email without email_verified fails; verified admin succeeds", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("users").get());

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("telemetry_events").get());
});

test("Leaderboard filtered query succeeds and unfiltered query fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "SpeedKing",
      countryCode: "US",
      level: 5,
      wins: 12,
      racesCompleted: 20,
      rating: 1450,
      bestLapMs: 42670,
      publicEntry: true,
      updatedAt: nowMinus(500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("leaderboards").where("publicEntry", "==", true).get()
  );
  await assertFails(aliceDb.collection("leaderboards").get());
});

test("Multiplayer room create, join, racer telemetry, host start, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const roomId = "ROOM_AB12CD";
  const created = nowMinus(5000);

  await assertSucceeds(
    aliceDb.collection("race_rooms").doc(roomId).set({
      roomCode: "AB12CD",
      hostUid: ALICE_UID,
      trackId: "city_highway",
      weather: "DAY",
      laps: 3,
      maxPlayers: 8,
      status: "WAITING",
      publicRoom: true,
      memberUids: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob joins WAITING room
  await assertSucceeds(
    bobDb.collection("race_rooms").doc(roomId).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: nowMinus(1000),
    })
  );

  // Bob writes his own racer telemetry doc
  await assertSucceeds(
    bobDb.collection("race_rooms").doc(roomId).collection("racers").doc(BOB_UID).set({
      racerUid: BOB_UID,
      roomId: roomId,
      displayName: "TurboBob",
      countryCode: "GB",
      carId: "vortex_v8",
      colorHex: "#00E5FF",
      ready: true,
      activeInRoom: true,
      lap: 1,
      trackProgress: 0.0,
      lateralOffset: 0.25,
      speedKmh: 0,
      nitroActive: false,
      finished: false,
      finishTimeMs: 0,
      pingMs: 32,
      updatedAt: nowMinus(800),
    })
  );

  // Alice cannot hijack Bob's racer doc
  await assertFails(
    aliceDb.collection("race_rooms").doc(roomId).collection("racers").doc(BOB_UID).update({
      speedKmh: 400,
      updatedAt: nowMinus(500),
    })
  );

  // Non-host Bob cannot start race
  await assertFails(
    bobDb.collection("race_rooms").doc(roomId).update({
      status: "RACING",
      updatedAt: nowMinus(500),
    })
  );

  // Host Alice starts & finishes race, then terminal state locks
  await assertSucceeds(
    aliceDb.collection("race_rooms").doc(roomId).update({
      status: "FINISHED",
      updatedAt: nowMinus(300),
    })
  );
  await assertFails(
    aliceDb.collection("race_rooms").doc(roomId).update({
      status: "WAITING",
      updatedAt: nowMinus(100),
    })
  );
});

test("Telemetry events enforce anti-cheat bounds and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("telemetry_events").doc("evt_1").set({
      userId: ALICE_UID,
      eventType: "RACE_FINISH",
      trackId: "city_highway",
      raceTimeMs: 45670,
      position: 1,
      coinsEarned: 600,
      createdAt: nowMinus(500),
    })
  );

  // Anti-cheat: impossible 100ms race time fails
  await assertFails(
    aliceDb.collection("telemetry_events").doc("evt_cheat").set({
      userId: ALICE_UID,
      eventType: "RACE_FINISH",
      trackId: "city_highway",
      raceTimeMs: 100,
      position: 1,
      coinsEarned: 600,
      createdAt: nowMinus(500),
    })
  );

  // Bob cannot list Alice's telemetry or unfiltered telemetry
  await assertFails(bobDb.collection("telemetry_events").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("telemetry_events").get());
  await assertSucceeds(bobDb.collection("telemetry_events").where("userId", "==", BOB_UID).get());
});
