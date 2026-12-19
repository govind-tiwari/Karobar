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
const BIZ_ID = "biz_001";
const PARTY_ID = "party_001";
const ITEM_ID = "item_001";
const INV_ID = "inv_001";
const PAY_ID = "pay_001";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPastDate() {
  return new Date(Date.now() - 2000);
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("businesses").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      createdAt: validPastDate(),
      updatedAt: validPastDate(),
    })
  );
});

test("Owner: full valid lifecycle across UserProfile, Business, Party, Item, Invoice, Payment", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = validPastDate();

  // 1. UserProfile create & partial update
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "owner@example.com",
      displayName: "Asha Traders",
      activeBusinessId: BIZ_ID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("users").doc(ALICE_UID).update({
      activeBusinessId: BIZ_ID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 2. Business create & update
  const bizRef = db.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);
  await assertSucceeds(
    bizRef.set({
      userId: ALICE_UID,
      legalName: "Asha Enterprises",
      gstin: "27ABCDE1234F1Z5",
      gstRegistered: true,
      stateCode: "27",
      stateName: "Maharashtra",
      invoicePrefix: "LB-",
      nextInvoiceNumber: 1,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bizRef.update({
      nextInvoiceNumber: 2,
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 3. Party create, list, & update
  const partyRef = bizRef.collection("parties").doc(PARTY_ID);
  await assertSucceeds(
    partyRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Sharma Retail",
      partyType: "CUSTOMER",
      stateCode: "27",
      stateName: "Maharashtra",
      openingBalancePaise: 0,
      creditLimitPaise: 5000000,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bizRef.collection("parties").get());

  // 4. Item create & list
  const itemRef = bizRef.collection("items").doc(ITEM_ID);
  await assertSucceeds(
    itemRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Basmati Rice 5kg",
      itemType: "PRODUCT",
      hsnSac: "1006",
      unit: "BAG",
      salePricePaise: 50000,
      purchasePricePaise: 42000,
      taxRateBps: 500,
      taxInclusive: false,
      stockQtyMilli: 25000,
      lowStockAlertMilli: 5000,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bizRef.collection("items").get());

  // 5. Invoice create & payment status update
  const invRef = bizRef.collection("invoices").doc(INV_ID);
  await assertSucceeds(
    invRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      partyId: PARTY_ID,
      partyName: "Sharma Retail",
      partyStateCode: "27",
      invoiceNumber: "LB-0001",
      invoiceSeq: 1,
      invoiceDateMs: Date.now(),
      supplyType: "INTRA_STATE",
      gstInvoice: true,
      subtotalPaise: 100000,
      discountPaise: 0,
      additionalChargesPaise: 0,
      cgstPaise: 2500,
      sgstPaise: 2500,
      igstPaise: 0,
      roundOffPaise: 0,
      grandTotalPaise: 105000,
      paidPaise: 50000,
      status: "PARTIAL",
      lineItems: [
        {
          itemId: ITEM_ID,
          name: "Basmati Rice 5kg",
          hsnSac: "1006",
          unit: "BAG",
          qtyMilli: 2000,
          ratePaise: 50000,
          discountPaise: 0,
          taxRateBps: 500,
          taxablePaise: 100000,
          cgstPaise: 2500,
          sgstPaise: 2500,
          igstPaise: 0,
          totalPaise: 105000,
        },
      ],
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    invRef.update({
      paidPaise: 105000,
      status: "PAID",
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // 6. Payment create
  const payRef = bizRef.collection("payments").doc(PAY_ID);
  await assertSucceeds(
    payRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      partyId: PARTY_ID,
      partyName: "Sharma Retail",
      invoiceId: INV_ID,
      direction: "IN",
      paymentMode: "UPI",
      amountPaise: 50000,
      paymentDateMs: Date.now(),
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's businesses, parties, or invoices", async () => {
  const ts = validPastDate();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).set({
      userId: ALICE_UID,
      legalName: "Alice Co",
      gstRegistered: true,
      stateCode: "27",
      stateName: "Maharashtra",
      invoicePrefix: "LB-",
      nextInvoiceNumber: 1,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("businesses").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("businesses").doc("hacked").set({
      userId: BOB_UID,
      legalName: "Hijack",
      gstRegistered: false,
      stateCode: "27",
      stateName: "Maharashtra",
      invoicePrefix: "X-",
      nextInvoiceNumber: 1,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Red-team security checks: shadow fields, future timestamps, orphan parties, cancelled lock", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = validPastDate();
  const bizRef = db.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);

  // Orphan party without existing parent business must fail
  await assertFails(
    bizRef.collection("parties").doc("orphan").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Orphan Party",
      partyType: "CUSTOMER",
      stateCode: "27",
      stateName: "Maharashtra",
      openingBalancePaise: 0,
      creditLimitPaise: 0,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create valid business
  await assertSucceeds(
    bizRef.set({
      userId: ALICE_UID,
      legalName: "Valid Biz",
      gstRegistered: false,
      stateCode: "29",
      stateName: "Karnataka",
      invoicePrefix: "INV-",
      nextInvoiceNumber: 1,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Ghost field + "id" field injection rejected
  await assertFails(
    bizRef.collection("parties").doc(PARTY_ID).set({
      id: PARTY_ID,
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Test",
      partyType: "CUSTOMER",
      stateCode: "29",
      stateName: "Karnataka",
      openingBalancePaise: 0,
      creditLimitPaise: 0,
      isAdmin: true,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bizRef.collection("parties").doc(PARTY_ID).set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Future TS",
      partyType: "CUSTOMER",
      stateCode: "29",
      stateName: "Karnataka",
      openingBalancePaise: 0,
      creditLimitPaise: 0,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );

  // Terminal state lock: CANCELLED invoice cannot be mutated
  const invRef = bizRef.collection("invoices").doc("cancelled_inv");
  await assertSucceeds(
    invRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      partyId: PARTY_ID,
      partyName: "Test",
      partyStateCode: "29",
      invoiceNumber: "INV-0001",
      invoiceSeq: 1,
      invoiceDateMs: Date.now(),
      supplyType: "INTRA_STATE",
      gstInvoice: false,
      subtotalPaise: 1000,
      discountPaise: 0,
      additionalChargesPaise: 0,
      cgstPaise: 0,
      sgstPaise: 0,
      igstPaise: 0,
      roundOffPaise: 0,
      grandTotalPaise: 1000,
      paidPaise: 0,
      status: "CANCELLED",
      lineItems: [{ itemId: ITEM_ID, name: "Pen", qtyMilli: 1000, totalPaise: 1000 }],
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    invRef.update({
      status: "PAID",
      paidPaise: 1000,
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
