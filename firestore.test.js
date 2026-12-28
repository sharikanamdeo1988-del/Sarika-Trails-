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

function validGarmentPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Linen Overshirt",
    category: "TOPS",
    fabricNote: "Washed European linen",
    colorName: "Stone",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validLookPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Wool Blazer Look",
    garmentName: "Double-Breasted Wool Blazer",
    recommendedSize: "M",
    fitStyle: "Regular",
    fitVerdict: "Balanced Atelier Fit",
    fitScore: 93,
    notes: "Rendered cleanly with soft studio shadows.",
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

test("Unauthenticated user cannot read or write user profiles, garments, or looks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("garments").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("looks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID)));
});

test("Owner can manage own profile, garments, and looks subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userDoc.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(userDoc.get());
  await assertSucceeds(userDoc.update({ chestCm: 98, preferredFit: "RELAXED", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").get());

  const garmentRef = userDoc.collection("garments").doc("user_garment_1");
  await assertSucceeds(garmentRef.set(validGarmentPayload(ALICE_UID)));
  await assertSucceeds(userDoc.collection("garments").get());
  await assertSucceeds(garmentRef.delete());

  const lookRef = userDoc.collection("looks").doc("look_1");
  await assertSucceeds(lookRef.set(validLookPayload(ALICE_UID)));
  await assertSucceeds(userDoc.collection("looks").get());
  await assertSucceeds(lookRef.delete());
});

test("Cross-user access is denied across profile and subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobRef = ctx.firestore().collection("users").doc(BOB_UID);
    await bobRef.set(validProfilePayload(BOB_UID));
    await bobRef.collection("garments").doc("g1").set(validGarmentPayload(BOB_UID));
    await bobRef.collection("looks").doc("l1").set(validLookPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRef = aliceDb.collection("users").doc(BOB_UID);
  await assertFails(bobRef.get());
  await assertFails(bobRef.collection("garments").get());
  await assertFails(bobRef.collection("looks").get());
  await assertFails(bobRef.collection("garments").doc("g1").delete());
  await assertFails(bobRef.collection("looks").doc("l1").delete());
});

test("Validation rejects spoofed owners, bad enums, out-of-range values, and ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userDoc = aliceDb.collection("users").doc(ALICE_UID);

  await assertFails(userDoc.set(validProfilePayload(BOB_UID)));
  await assertFails(userDoc.set(validProfilePayload(ALICE_UID, { heightCm: 300 })));
  await assertFails(userDoc.set(validProfilePayload(ALICE_UID, { preferredFit: "regular" })));
  await assertFails(userDoc.set(validProfilePayload(ALICE_UID, { isAdmin: true })));
  await assertFails(userDoc.collection("garments").doc("bad_1").set(validGarmentPayload(ALICE_UID, { category: "SHOES" })));
  await assertFails(userDoc.collection("looks").doc("bad_2").set(validLookPayload(ALICE_UID, { fitScore: 150 })));
});
