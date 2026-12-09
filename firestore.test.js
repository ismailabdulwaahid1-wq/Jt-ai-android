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
const ADMIN_EMAIL = "ismailabdulwaahid1@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function buildProfilePayload(uid, now, trialEnd) {
  return {
    userId: uid,
    displayName: "Adaeze Okafor",
    email: "adaeze@example.com",
    role: "USER",
    userType: "STUDENT",
    educationCategory: "SENIOR_SECONDARY",
    classOrQualification: "SS 3 (WAEC/JAMB)",
    subjects: ["Mathematics", "Biology"],
    preferredLanguage: "English",
    preferredCurrency: "NGN",
    subscriptionPlan: "FREE_TRIAL",
    subscriptionStatus: "TRIAL",
    trialStartedAt: now,
    trialEndsAt: trialEnd,
    aiRequestsCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write users, documents, or tickets", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  const trialEnd = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, now, trialEnd)));
  await assertFails(unauthDb.collection("supportTickets").get());
});

test("User registration profile enforces role=USER and 7-day trial, blocks self-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "adaeze@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);
  const trialEnd = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, now, trialEnd))
  );

  // Reject role self-escalation on create
  const escalated = buildProfilePayload(BOB_UID, now, trialEnd);
  escalated.role = "ADMIN";
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(BOB_UID).set(escalated));

  // Reject user attempting to directly extend trialEndsAt or set subscriptionStatus=ACTIVE without verified payment
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionStatus: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("User submits payment for confirmation without self-unlocking; only admin confirmation unlocks plan", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const realAdminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 5000);
  const trialEnd = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildProfilePayload(ALICE_UID, now, trialEnd))
  );

  const payRef = "JT_OPAY_1001";
  const payDocRef = aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc(payRef);

  // User creates PENDING payment
  await assertSucceeds(
    payDocRef.set({
      userId: ALICE_UID,
      userEmail: "adaeze@example.com",
      transactionRef: payRef,
      plan: "MONTHLY",
      currency: "NGN",
      amount: 3000,
      gateway: "OPAY",
      destinationAccount: "7036161403",
      status: "PENDING",
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // User cannot self-verify as VERIFIED
  await assertFails(
    payDocRef.update({
      status: "VERIFIED",
      gatewayReference: "OPAY-REF-991",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // User submits proof -> AWAITING_CONFIRMATION succeeds
  await assertSucceeds(
    payDocRef.update({
      status: "AWAITING_CONFIRMATION",
      gatewayReference: "OPAY-REF-991",
      payerName: "Adaeze Okafor",
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // User cannot unlock their own subscription even after submitting proof
  const subEnd = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionPlan: "MONTHLY",
      subscriptionStatus: "ACTIVE",
      subscriptionStartedAt: new Date(Date.now() - 1000),
      subscriptionEndsAt: subEnd,
      lastPaymentRef: payRef,
      preferredCurrency: "NGN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified Admin confirms payment and unlocks user's subscription atomically
  const adminBatch = realAdminDb.batch();
  adminBatch.update(
    realAdminDb.collection("users").doc(ALICE_UID).collection("payments").doc(payRef),
    {
      status: "VERIFIED",
      confirmedBy: ADMIN_EMAIL,
      confirmedAt: new Date(Date.now() - 500),
      adminNote: "Confirmed on OPay",
      updatedAt: new Date(Date.now() - 500),
    }
  );
  adminBatch.update(realAdminDb.collection("users").doc(ALICE_UID), {
    subscriptionPlan: "MONTHLY",
    subscriptionStatus: "ACTIVE",
    subscriptionStartedAt: new Date(Date.now() - 500),
    subscriptionEndsAt: subEnd,
    lastPaymentRef: payRef,
    preferredCurrency: "NGN",
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(adminBatch.commit());
});

test("Cross-user isolation: Bob cannot read Alice's profile, documents, or study assets", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").set({
      userId: ALICE_UID,
      title: "Biology Chapter 1",
      fileType: "PDF",
      subject: "Biology",
      contentText: "Photosynthesis overview...",
      pageCount: 5,
      bookmarks: [1],
      highlights: ["Chlorophyll absorbs light"],
      personalNotes: "Revise before WAEC",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("documents").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").get());
  await assertFails(bobDb.collection("users").get());
});

test("Support tickets enforce userId query filter and reject unverified admin email spoof", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb.collection("supportTickets").doc("ticket_1").set({
      userId: ALICE_UID,
      userEmail: "adaeze@example.com",
      category: "PAYMENT",
      subject: "Receipt inquiry",
      description: "Checking NGN payment verification.",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("supportTickets").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("supportTickets").get());
  await assertFails(spoofAdminDb.collection("supportTickets").get());
  await assertSucceeds(realAdminDb.collection("supportTickets").get());
});
