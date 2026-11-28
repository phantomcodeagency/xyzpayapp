const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const DEVICE_ID = "dev_pixel_8_abc";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validDevicePayload(uid, offsetMs = 2000) {
  const ts = new Date(Date.now() - offsetMs);
  return {
    userId: uid,
    deviceName: "Pixel 8",
    simNumber: "+919876543210",
    simLabel: "Primary SIM",
    relayState: "ACTIVE",
    onlineStatus: "ONLINE",
    forwardedCount: 12,
    networkType: "Wi-Fi",
    batteryLevel: 85,
    lastHeartbeatAt: ts,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRevokedPayload(uid, deviceId, offsetMs = 2000) {
  return {
    userId: uid,
    deviceId,
    simNumber: "+919876543210",
    revokedAt: new Date(Date.now() - offsetMs),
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

test("Unauthenticated user cannot list, read, or write devices or revoked_devices", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("devices").doc(DEVICE_ID)
      .set(validDevicePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("revoked_devices").doc(DEVICE_ID)
      .set(validRevokedPayload(ALICE_UID, DEVICE_ID))
  );
});

test("Authenticated owner can create, list, heartbeat update, and delete own device", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const deviceRef = aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(DEVICE_ID);

  // Create device
  await assertSucceeds(deviceRef.set(validDevicePayload(ALICE_UID, 10000)));

  // List devices (matches Kotlin repository query)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").get()
  );

  // Heartbeat partial update (preserving createdAt and userId)
  const nowTs = new Date(Date.now() - 1000);
  await assertSucceeds(
    deviceRef.update({
      onlineStatus: "OFFLINE",
      relayState: "STANDBY",
      forwardedCount: 15,
      batteryLevel: 82,
      lastHeartbeatAt: nowTs,
      updatedAt: nowTs,
    })
  );

  // Delete device
  await assertSucceeds(deviceRef.delete());
});

test("Cross-user access is strictly denied on devices and revoked_devices", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore()
      .collection("users").doc(BOB_UID).collection("devices").doc(DEVICE_ID)
      .set(validDevicePayload(BOB_UID, 10000));
    await context.firestore()
      .collection("users").doc(BOB_UID).collection("revoked_devices").doc(DEVICE_ID)
      .set(validRevokedPayload(BOB_UID, DEVICE_ID, 10000));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("devices").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("devices").doc(DEVICE_ID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("devices").doc(DEVICE_ID)
      .update({ onlineStatus: "OFFLINE" })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("devices").doc(DEVICE_ID).delete()
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("revoked_devices").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("revoked_devices").doc(DEVICE_ID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("revoked_devices").doc(DEVICE_ID).delete()
  );
});

test("Rejects ghost fields, @DocumentId id field, invalid enums, and immutable createdAt mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const devicesCol = aliceDb.collection("users").doc(ALICE_UID).collection("devices");

  // Reject extra `id` field
  await assertFails(
    devicesCol.doc("dev_extra").set({
      id: "dev_extra",
      ...validDevicePayload(ALICE_UID),
    })
  );

  // Reject invalid onlineStatus enum
  await assertFails(
    devicesCol.doc("dev_bad_enum").set({
      ...validDevicePayload(ALICE_UID),
      onlineStatus: "online",
    })
  );

  // Reject battery out of bounds
  await assertFails(
    devicesCol.doc("dev_bad_batt").set({
      ...validDevicePayload(ALICE_UID),
      batteryLevel: 150,
    })
  );

  // Reject future timestamp
  await assertFails(
    devicesCol.doc("dev_future_ts").set({
      ...validDevicePayload(ALICE_UID),
      createdAt: new Date(Date.now() + 120000),
    })
  );

  // Create valid, then reject immutable createdAt mutation
  await assertSucceeds(devicesCol.doc(DEVICE_ID).set(validDevicePayload(ALICE_UID, 10000)));
  await assertFails(
    devicesCol.doc(DEVICE_ID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can revoke a device atomically with batch write and cannot mutate immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const deviceRef = aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc(DEVICE_ID);
  const revokedRef = aliceDb.collection("users").doc(ALICE_UID).collection("revoked_devices").doc(DEVICE_ID);

  await assertSucceeds(deviceRef.set(validDevicePayload(ALICE_UID, 10000)));

  const batch = aliceDb.batch();
  batch.set(revokedRef, validRevokedPayload(ALICE_UID, DEVICE_ID, 2000));
  batch.delete(deviceRef);
  await assertSucceeds(batch.commit());

  await assertSucceeds(revokedRef.get());
  await assertSucceeds(revokedRef.set(validRevokedPayload(ALICE_UID, DEVICE_ID, 1000)));

  // Reject changing immutable deviceId
  await assertFails(
    revokedRef.update({
      deviceId: "other_device",
      revokedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("revoked_devices").doc("bad_rev").set({
      ...validRevokedPayload(ALICE_UID, "bad_rev", 1000),
      extra: true,
    })
  );
});
