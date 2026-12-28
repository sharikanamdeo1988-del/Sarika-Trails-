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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Alice",
    heightCm: 172,
    chestCm: 94,
    waistCm: 76,
    shoulderCm: 43,
    preferredFit: "REGULAR",
    useMetric: true,
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user cannot read or write user profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
});

test("Owner can create, read, partially update, and delete own sizing profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(docRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(docRef.get());

  await assertSucceeds(
    docRef.update({
      chestCm: 98,
      preferredFit: "RELAXED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject listing all users even when signed in
  await assertFails(aliceDb.collection("users").get());

  await assertSucceeds(docRef.delete());
});

test("Rejects cross-user reads and writes", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({ chestCm: 100, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
});

test("Rejects invalid fields, extra keys, future timestamps, and immutable createdAt mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID);

  // Spoofed userId
  await assertFails(docRef.set(validProfilePayload(BOB_UID)));

  // Out-of-bounds measurement
  await assertFails(docRef.set(validProfilePayload(ALICE_UID, { heightCm: 300 })));

  // Invalid enum casing
  await assertFails(docRef.set(validProfilePayload(ALICE_UID, { preferredFit: "regular" })));

  // Extra ghost field
  await assertFails(docRef.set(validProfilePayload(ALICE_UID, { isAdmin: true })));

  // Future timestamp
  await assertFails(
    docRef.set(validProfilePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Valid create, then reject mutating createdAt
  await assertSucceeds(docRef.set(validProfilePayload(ALICE_UID)));
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
