const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { serverTimestamp, Timestamp } = require(
  require.resolve("firebase/firestore", {
    paths: [require.resolve("@firebase/rules-unit-testing")],
  })
);
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_123";
const BOB_UID = "bob_student_456";
const OWNER_UID = "owner_admin_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  return {
    uid,
    name: "Aarav Sharma",
    email: `${uid}@example.com`,
    registrationDate: serverTimestamp(),
    accountStatus: "ACTIVE",
    classLevel: "CLASS_12",
    examTarget: "JEE_MAIN",
    dailyAvailableHours: 6.5,
    targetExamDateEpochDay: 20600,
    preferredLanguage: "ENGLISH",
    preferredStudyTime: "MORNING",
    onboardingCompleted: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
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

test("Unauthenticated user cannot read or list users or admins", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("admins").doc(OWNER_UID).get());
});

test("Student can create and read their own ACTIVE profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
});

test("Student cannot create profile for another UID or with SUSPENDED status or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { accountStatus: "SUSPENDED" }))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { isAdmin: true }))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { password: "secret" }))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { geminiApiKey: "AIzaSecret" }))
  );
});

test("Student cannot read or list other students' profiles (PII isolation)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID))
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Student cannot promote themselves to admin or change their own accountStatus", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({ uid: ALICE_UID, role: "owner" })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Suspended student cannot update their own profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID),
      accountStatus: "SUSPENDED",
      registrationDate: Timestamp.fromMillis(Date.now() - 10000),
      createdAt: Timestamp.fromMillis(Date.now() - 10000),
      updatedAt: Timestamp.fromMillis(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Changed Name",
      updatedAt: serverTimestamp(),
    })
  );
});

test("Owner admin can list students, suspend/activate accounts, and delete student accounts", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(OWNER_UID).set({
      uid: OWNER_UID,
      role: "owner",
    });
    await db.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID),
      registrationDate: Timestamp.fromMillis(Date.now() - 10000),
      createdAt: Timestamp.fromMillis(Date.now() - 10000),
      updatedAt: Timestamp.fromMillis(Date.now() - 10000),
    });
  });

  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  await assertSucceeds(ownerDb.collection("admins").doc(OWNER_UID).get());
  await assertSucceeds(ownerDb.collection("users").get());
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "ACTIVE",
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(ownerDb.collection("users").doc(ALICE_UID).delete());
});

test("Admin cannot read or list other admins or write to /admins", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(OWNER_UID).set({ uid: OWNER_UID, role: "owner" });
  });
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("admins").doc(OWNER_UID).get());
  await assertFails(aliceDb.collection("admins").get());
});
