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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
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
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Basmati Rice 1 kg",
      cat: "Groceries",
      cost: 6.2,
      price: 8.5,
      stock: 45,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("config").doc("main").get());
});

test("StoreConfig: owner create, partial updates, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  const validConfig = {
    userId: ALICE_UID,
    storeName: "Trust Market",
    address: "Main Street",
    phone: "0595108052",
    currency: "₪",
    invoiceSeq: 0,
    trialUsed: false,
    subActive: false,
    subDays: 0,
    subExpiresAt: 0,
    subPlan: "",
    subNote: "Subscription inactive",
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("config").doc("main").set(validConfig)
  );

  // Partial update: settings
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      storeName: "Trust Superstore",
      address: "2nd Avenue",
      phone: "0599999999",
      currency: "$",
      updatedAt: pastDate(1000),
    })
  );

  // Partial update: subscription activation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      trialUsed: true,
      subActive: true,
      subDays: 7,
      subExpiresAt: Date.now() + 7 * 86400000,
      subPlan: "trial",
      subNote: "7-day free trial",
      updatedAt: pastDate(500),
    })
  );

  // Partial update: invoiceSeq increment
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      invoiceSeq: 1,
      updatedAt: pastDate(300),
    })
  );

  // Reject ghost field / unexpected key
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      isAdmin: true,
      updatedAt: pastDate(200),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("config").doc("main").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("config").doc("main").update({
    subActive: false,
    updatedAt: pastDate(100),
  }));
});

test("Products: owner CRUD, stock update, rejects @DocumentId id key and negative numbers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_1").set({
      userId: ALICE_UID,
      name: "Basmati Rice 1 kg",
      cat: "Groceries",
      cost: 6.2,
      price: 8.5,
      stock: 45,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List query succeeds even on owner collection
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("products").get());

  // Stock update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_1").update({
      stock: 40,
      updatedAt: pastDate(1000),
    })
  );

  // Reject @DocumentId `id` field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_2").set({
      id: "p_2",
      userId: ALICE_UID,
      name: "Milk",
      cat: "Groceries",
      cost: 4.8,
      price: 6.5,
      stock: 20,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative stock
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_1").update({
      stock: -1,
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_3").set({
      userId: ALICE_UID,
      name: "Future Item",
      cat: "Groceries",
      cost: 1.0,
      price: 2.0,
      stock: 5,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("p_1").delete());
});

test("Invoices, Expenses, and Debts: owner operations succeed; cross-user & invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  // Invoice create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set({
      userId: ALICE_UID,
      no: 1,
      dateStr: "12/17/2026",
      ts: Date.now() - 1000,
      items: [{ id: "p_1", name: "Basmati Rice 1 kg", price: 8.5, cost: 6.2, qty: 2 }],
      subtotal: 17.0,
      discount: 1.0,
      total: 16.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invoices are immutable once issued (update denied)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").update({
      total: 0.0,
    })
  );

  // Invoice delete allowed (for Reset Sales)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").delete()
  );

  // Expense create & delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "Electricity",
      amount: 120.5,
      ts: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").get());

  // Debt create & delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("debts").doc("debt_1").set({
      userId: ALICE_UID,
      name: "Omar Khalil",
      amount: 55.0,
      ts: Date.now() - 1000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("debts").doc("debt_1").delete());
});
