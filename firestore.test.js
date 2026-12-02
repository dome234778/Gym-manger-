const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_101";
const STAFF_UID = "staff_202";
const STRANGER_UID = "stranger_303";

const OWNER_EMAIL = "owner@ironpulse.in";
const STAFF_EMAIL = "staff@ironpulse.in";
const STRANGER_EMAIL = "stranger@other.in";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(msAgo = 2000) {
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

async function seedWorkspace(staffEmails = [STAFF_EMAIL]) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const ts = pastTime(10000);
    await db.collection("gyms").doc(OWNER_UID).set({
      ownerId: OWNER_UID,
      ownerEmail: OWNER_EMAIL,
      gymName: "IronPulse Fitness",
      gymPhone: "9876543210",
      gymAddress: "Indiranagar, Bengaluru",
      whatsappMode: "MANUAL",
      whatsappPhoneNumberId: "",
      staffEmails,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated user: denied all reads and writes", async () => {
  await seedWorkspace();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("gyms").doc(OWNER_UID).get());
  await assertFails(
    unauthDb.collection("gyms").doc(OWNER_UID).collection("members").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Owner",
      activeGymId: OWNER_UID,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("User profile: owner can CRUD own profile; cross-user and ghost fields rejected", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const strangerDb = testEnv
    .authenticatedContext(STRANGER_UID, { email: STRANGER_EMAIL, email_verified: true })
    .firestore();

  const ts = pastTime(5000);
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Raj Owner",
      activeGymId: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Shadow update test (ghost field)
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isSuperAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Cross-user PII read rejected
  await assertFails(strangerDb.collection("users").doc(OWNER_UID).get());
});

test("Gym workspace & query alignment: owner and verified staff queries succeed; unverified/unfiltered fail", async () => {
  await seedWorkspace([STAFF_EMAIL]);
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true })
    .firestore();
  const spoofedStaffDb = testEnv
    .authenticatedContext(STRANGER_UID, { email: STAFF_EMAIL, email_verified: false })
    .firestore();
  const strangerDb = testEnv
    .authenticatedContext(STRANGER_UID, { email: STRANGER_EMAIL, email_verified: true })
    .firestore();

  // Owner query
  await assertSucceeds(
    ownerDb.collection("gyms").where("ownerId", "==", OWNER_UID).get()
  );

  // Verified staff query
  await assertSucceeds(
    staffDb.collection("gyms").where("staffEmails", "array-contains", STAFF_EMAIL).get()
  );

  // Spoofed email (email_verified: false) fails
  await assertFails(
    spoofedStaffDb.collection("gyms").where("staffEmails", "array-contains", STAFF_EMAIL).get()
  );

  // Unfiltered gyms list fails
  await assertFails(strangerDb.collection("gyms").get());
  await assertFails(strangerDb.collection("gyms").doc(OWNER_UID).get());
});

test("Members CRUD & RBAC: Owner full CRUD, Staff create/update only, Stranger denied", async () => {
  await seedWorkspace([STAFF_EMAIL]);
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true })
    .firestore();
  const strangerDb = testEnv
    .authenticatedContext(STRANGER_UID, { email: STRANGER_EMAIL, email_verified: true })
    .firestore();

  const ts = pastTime(5000);
  const memberPayload = {
    ownerId: OWNER_UID,
    staffEmails: [STAFF_EMAIL],
    memberCode: "GM-1001",
    fullName: "Aarav Sharma",
    phone: "9876501234",
    age: 27,
    gender: "MALE",
    address: "Koramangala, Bengaluru",
    emergencyContactName: "Priya Sharma",
    emergencyContactPhone: "9876509999",
    planId: "plan_monthly",
    planName: "Monthly Pro",
    planPriceInr: 1500.0,
    joiningDate: "2026-12-01",
    startDate: "2026-12-01",
    expiryDate: "2026-12-31",
    membershipStatus: "ACTIVE",
    pendingBalanceInr: 0.0,
    whatsappConsent: true,
    createdByUid: STAFF_UID,
    createdAt: ts,
    updatedAt: ts,
  };

  // Staff registers member
  await assertSucceeds(
    staffDb.collection("gyms").doc(OWNER_UID).collection("members").doc("m_1001").set(memberPayload)
  );

  // Reject @DocumentId `id` field injection
  await assertFails(
    ownerDb.collection("gyms").doc(OWNER_UID).collection("members").doc("m_bad").set({
      ...memberPayload,
      id: "m_bad",
      createdByUid: OWNER_UID,
    })
  );

  // Staff filtered list succeeds; unfiltered list fails for staff
  await assertSucceeds(
    staffDb
      .collection("gyms")
      .doc(OWNER_UID)
      .collection("members")
      .where("staffEmails", "array-contains", STAFF_EMAIL)
      .get()
  );
  await assertFails(
    staffDb.collection("gyms").doc(OWNER_UID).collection("members").get()
  );

  // Owner unfiltered list succeeds
  await assertSucceeds(
    ownerDb.collection("gyms").doc(OWNER_UID).collection("members").get()
  );

  // Staff partial update succeeds
  await assertSucceeds(
    staffDb.collection("gyms").doc(OWNER_UID).collection("members").doc("m_1001").update({
      phone: "9876504321",
      updatedAt: pastTime(500),
    })
  );

  // Staff CANNOT delete member
  await assertFails(
    staffDb.collection("gyms").doc(OWNER_UID).collection("members").doc("m_1001").delete()
  );

  // Stranger CANNOT read member PII
  await assertFails(
    strangerDb.collection("gyms").doc(OWNER_UID).collection("members").doc("m_1001").get()
  );

  // Owner CAN delete member
  await assertSucceeds(
    ownerDb.collection("gyms").doc(OWNER_UID).collection("members").doc("m_1001").delete()
  );
});

test("Payments: verified PAID rule invariant & Staff lock on finalized payments", async () => {
  await seedWorkspace([STAFF_EMAIL]);
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true })
    .firestore();

  const ts = pastTime(5000);
  const unpaidVerifiedAttempt = {
    ownerId: OWNER_UID,
    staffEmails: [STAFF_EMAIL],
    memberId: "m_1001",
    memberCode: "GM-1001",
    memberName: "Aarav Sharma",
    planId: "plan_monthly",
    planName: "Monthly Pro",
    amountPaidInr: 0.0,
    planTotalInr: 1500.0,
    pendingBalanceInr: 1500.0,
    paymentMode: "UPI",
    transactionId: "PENDING-1",
    paymentDate: "2026-12-02",
    receiptNumber: "RCP-20261202-001",
    paymentStatus: "UNPAID",
    verified: true,
    recordedByUid: STAFF_UID,
    createdAt: ts,
    updatedAt: ts,
  };

  // Cannot mark UNPAID as verified: true
  await assertFails(
    staffDb.collection("gyms").doc(OWNER_UID).collection("payments").doc("pay_bad").set(unpaidVerifiedAttempt)
  );

  const validPaid = {
    ...unpaidVerifiedAttempt,
    amountPaidInr: 1500.0,
    pendingBalanceInr: 0.0,
    transactionId: "UPI-99887766",
    paymentStatus: "PAID",
    verified: true,
  };
  await assertSucceeds(
    staffDb.collection("gyms").doc(OWNER_UID).collection("payments").doc("pay_1").set(validPaid)
  );

  // Staff cannot tamper with a finalized PAID payment
  await assertFails(
    staffDb.collection("gyms").doc(OWNER_UID).collection("payments").doc("pay_1").update({
      amountPaidInr: 500.0,
      updatedAt: pastTime(500),
    })
  );

  // Owner can edit if needed
  await assertSucceeds(
    ownerDb.collection("gyms").doc(OWNER_UID).collection("payments").doc("pay_1").update({
      notes: "Verified via bank statement",
      updatedAt: pastTime(400),
    })
  );
});

test("Expenses & Staff Roles: strictly Owner-only", async () => {
  await seedWorkspace([STAFF_EMAIL]);
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const staffDb = testEnv
    .authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true })
    .firestore();

  const ts = pastTime(5000);
  await assertFails(
    staffDb.collection("gyms").doc(OWNER_UID).collection("expenses").doc("exp_1").set({
      ownerId: OWNER_UID,
      staffEmails: [STAFF_EMAIL],
      title: "Electricity",
      category: "UTILITIES",
      amountInr: 4500.0,
      expenseDate: "2026-12-02",
      recordedByUid: STAFF_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("gyms").doc(OWNER_UID).collection("expenses").doc("exp_1").set({
      ownerId: OWNER_UID,
      staffEmails: [STAFF_EMAIL],
      title: "Electricity",
      category: "UTILITIES",
      amountInr: 4500.0,
      expenseDate: "2026-12-02",
      recordedByUid: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff cannot grant themselves ADMIN role
  await assertFails(
    staffDb.collection("gyms").doc(OWNER_UID).collection("staff").doc("st_1").set({
      ownerId: OWNER_UID,
      staffEmails: [STAFF_EMAIL],
      fullName: "Sneaky Staff",
      email: STAFF_EMAIL,
      phone: "9999999999",
      role: "ADMIN",
      canRegisterMembers: true,
      canMarkAttendance: true,
      canRecordPayments: true,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
