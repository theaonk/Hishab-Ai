const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const BIZ_ID = "biz_main_001";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

async function seedAliceBusiness(db) {
  const now = new Date(Date.now() - 10000);
  await db.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    name: "করিম মিয়া",
    preferredLanguage: "bn",
    activeBusinessId: BIZ_ID,
    createdAt: now,
    updatedAt: now,
  });
  await db
    .collection("users")
    .doc(ALICE_UID)
    .collection("businesses")
    .doc(BIZ_ID)
    .set({
      userId: ALICE_UID,
      businessName: "বিসমিল্লাহ স্টোর",
      category: "Grocery",
      preferredLanguage: "bn",
      openingCash: 15000,
      createdAt: now,
      updatedAt: now,
    });
}

test("Unauthenticated user cannot read or write any Hishab AI data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("transactions")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Intruder",
      preferredLanguage: "bn",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create profile, business, product, party, transaction, and immutable audit log", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "আব্দুল করিম",
      phoneNumber: "01711000000",
      email: "karim@example.com",
      preferredLanguage: "bn",
      activeBusinessId: BIZ_ID,
      createdAt: now,
      updatedAt: now,
    })
  );

  const bizRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("businesses")
    .doc(BIZ_ID);

  await assertSucceeds(
    bizRef.set({
      userId: ALICE_UID,
      businessName: "করিম এন্টারপ্রাইজ",
      category: "মুদি দোকান",
      address: "মিরপুর ১০, ঢাকা",
      preferredLanguage: "bn",
      openingCash: 25000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bizRef.collection("products").doc("prod_oil").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      nameBn: "সয়াবিন তেল",
      nameEn: "Soybean Oil",
      unit: "লিটার",
      purchasePrice: 165,
      sellingPrice: 180,
      stockQuantity: 40,
      lowStockThreshold: 5,
      openingStock: 40,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bizRef.collection("parties").doc("party_rahim").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "রহিম উদ্দিন",
      phone: "01811000000",
      partyType: "CUSTOMER",
      balanceDue: 500,
      totalVolume: 2500,
      createdAt: now,
      updatedAt: now,
    })
  );

  const txRef = bizRef.collection("transactions").doc("tx_001");
  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      clientTxId: "client_tx_001",
      txType: "SALE",
      amount: 180,
      cogsAmount: 165,
      quantity: 1,
      unitPrice: 180,
      paidAmount: 180,
      dueAmount: 0,
      paymentMethod: "CASH",
      txDateMillis: Date.now() - 2000,
      voided: false,
      productId: "prod_oil",
      productName: "সয়াবিন তেল",
      note: "১ লিটার তেল বিক্রি",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds; immutable fields rejected
  await assertSucceeds(
    txRef.update({
      note: "১ লিটার সয়াবিন তেল নগদে বিক্রি",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    txRef.update({
      clientTxId: "tampered_id",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Audit log create succeeds, update/delete rejected
  const auditRef = bizRef.collection("auditLogs").doc("audit_001");
  await assertSucceeds(
    auditRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      transactionId: "tx_001",
      action: "CREATE",
      summary: "সয়াবিন তেল বিক্রি ১৮০ টাকা",
      previousAmount: 0,
      newAmount: 180,
      createdAt: now,
    })
  );
  await assertFails(auditRef.update({ summary: "Edited audit" }));
  await assertFails(auditRef.delete());
});

test("Cross-user isolation: Bob cannot access or modify Alice's business records", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedAliceBusiness(ctx.firestore());
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("transactions")
      .doc("tx_secret")
      .set({
        userId: ALICE_UID,
        businessId: BIZ_ID,
        clientTxId: "c1",
        txType: "SALE",
        amount: 1200,
        cogsAmount: 900,
        quantity: 2,
        unitPrice: 600,
        paidAmount: 1200,
        dueAmount: 0,
        paymentMethod: "CASH",
        txDateMillis: Date.now() - 2000,
        voided: false,
        createdAt: new Date(Date.now() - 5000),
        updatedAt: new Date(Date.now() - 5000),
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("transactions")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("businesses")
      .doc(BIZ_ID)
      .collection("transactions")
      .doc("tx_secret")
      .delete()
  );
});

test("Validation rejects ghost fields, future timestamps, and @DocumentId id injection", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await seedAliceBusiness(ctx.firestore());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bizRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("businesses")
    .doc(BIZ_ID);
  const now = new Date(Date.now() - 5000);

  // Ghost field rejected
  await assertFails(
    bizRef.collection("products").doc("prod_ghost").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      nameBn: "চাল",
      unit: "কেজি",
      purchasePrice: 60,
      sellingPrice: 70,
      stockQuantity: 50,
      lowStockThreshold: 10,
      openingStock: 50,
      isAdminOverride: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // @DocumentId `id` field rejected
  await assertFails(
    bizRef.collection("products").doc("prod_with_id").set({
      id: "prod_with_id",
      userId: ALICE_UID,
      businessId: BIZ_ID,
      nameBn: "চাল",
      unit: "কেজি",
      purchasePrice: 60,
      sellingPrice: 70,
      stockQuantity: 50,
      lowStockThreshold: 10,
      openingStock: 50,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bizRef.collection("transactions").doc("tx_future").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      clientTxId: "c_future",
      txType: "EXPENSE",
      amount: 300,
      cogsAmount: 0,
      quantity: 0,
      unitPrice: 0,
      paidAmount: 300,
      dueAmount: 0,
      paymentMethod: "CASH",
      txDateMillis: Date.now(),
      voided: false,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: now,
    })
  );
});
