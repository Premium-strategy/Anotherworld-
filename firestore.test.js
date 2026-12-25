const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_resident_01";
const BOB_UID = "bob_other_02";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/apartments`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/vehicle_plates`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/gate_requests`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/guest_passes`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/entry_logs`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/apartments/apt_1`).set({
      userId: ALICE_UID,
      unitLabel: "A-12",
      residentName: "Ali Yilmaz",
      blockName: "A Blok",
      contactLabel: "Interkom 12",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's workspace", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${ALICE_UID}/vehicle_plates/plate_1`).set({
      userId: ALICE_UID,
      plateNumber: "34ABC123",
      apartmentUnit: "A-12",
      vehicleLabel: "Gri Sedan",
      autoOpen: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/vehicle_plates`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/vehicle_plates/plate_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/vehicle_plates/plate_1`).update({
      autoOpen: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can CRUD apartments and vehicle_plates with strict schema enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/apartments/apt_1`).set({
      userId: ALICE_UID,
      unitLabel: "A-12",
      residentName: "Ayse Kaya",
      blockName: "A Blok",
      contactLabel: "Daire 12",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost field / @DocumentId id field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/apartments/apt_2`).set({
      id: "apt_2",
      userId: ALICE_UID,
      unitLabel: "A-13",
      residentName: "Ghost",
      blockName: "A Blok",
      contactLabel: "",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/apartments/apt_1`).update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/vehicle_plates/plate_future`).set({
      userId: ALICE_UID,
      plateNumber: "34XYZ99",
      apartmentUnit: "A-12",
      vehicleLabel: "SUV",
      autoOpen: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid vehicle plate create & list
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/vehicle_plates/plate_1`).set({
      userId: ALICE_UID,
      plateNumber: "34AKP001",
      apartmentUnit: "A-12",
      vehicleLabel: "Siyah Elektrikli SUV",
      autoOpen: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/vehicle_plates`).get());
});

test("GateRequest lifecycle enforces PENDING creation and terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Must start as PENDING
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/gate_requests/req_bad`).set({
      userId: ALICE_UID,
      apartmentUnit: "A-12",
      visitorCategory: "COURIER",
      aiSummary: "Kargo teslimati",
      riskLevel: "LOW",
      status: "APPROVED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/gate_requests/req_1`).set({
      userId: ALICE_UID,
      apartmentUnit: "A-12",
      visitorCategory: "COURIER",
      aiSummary: "Kapi onunde paket tasiyan kurye tespit edildi.",
      courierNote: "Hizli Kargo",
      riskLevel: "LOW",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Approve pending request
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/gate_requests/req_1`).update({
      status: "APPROVED",
      residentNote: "Girebilirsiniz",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot update once APPROVED
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/gate_requests/req_1`).update({
      status: "DENIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("GuestPass lifecycle enforces 6-digit PIN and single-use terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Invalid PIN format rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/guest_passes/pass_bad`).set({
      userId: ALICE_UID,
      pinCode: "ABC123",
      qrToken: "AKP-TOKEN-001",
      guestName: "Mehmet",
      apartmentUnit: "B-4",
      passType: "GUEST",
      validHours: 6,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/guest_passes/pass_1`).set({
      userId: ALICE_UID,
      pinCode: "482910",
      qrToken: "AKP-482910-B4",
      guestName: "Mehmet Demir",
      apartmentUnit: "B-4",
      passType: "GUEST",
      validHours: 6,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Consume pass
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/guest_passes/pass_1`).update({
      status: "USED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot re-use or mutate USED pass
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/guest_passes/pass_1`).update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("EntryLog is append-only (no updates) and readable only by owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/entry_logs/log_1`).set({
      userId: ALICE_UID,
      eventType: "AUTO_PLATE",
      apartmentUnit: "A-12",
      summary: "Kayitli plaka 34AKP001 otomatik gecis yapti.",
      plateOrCode: "34AKP001",
      riskLevel: "LOW",
      createdAt: created,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/entry_logs/log_1`).update({
      summary: "Tampered audit log",
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/entry_logs`).get());
});
