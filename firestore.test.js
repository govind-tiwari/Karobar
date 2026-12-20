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

test("Party lastRemindedAtMs: accepts valid timestamp and rejects negative values", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = validPastDate();
  const bizRef = db.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);

  await assertSucceeds(
    bizRef.set({
      userId: ALICE_UID,
      legalName: "Asha Enterprises",
      gstRegistered: false,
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

  const partyRef = bizRef.collection("parties").doc(PARTY_ID);
  await assertSucceeds(
    partyRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Mehta Sons",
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

  await assertSucceeds(
    partyRef.update({
      lastRemindedAtMs: Date.now(),
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    partyRef.update({
      lastRemindedAtMs: -50,
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Multi-phone staff sync: invite redemption, verified-email check, cashier RBAC, and instant revocation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "owner@example.com",
    email_verified: true,
  }).firestore();
  const bobUnverifiedDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: false,
  }).firestore();
  const bobWrongEmailDb = testEnv.authenticatedContext(BOB_UID, {
    email: "intruder@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  const ts = validPastDate();
  const bizRef = aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);
  await assertSucceeds(
    bizRef.set({
      userId: ALICE_UID,
      legalName: "Asha Wholesale",
      gstRegistered: true,
      stateCode: "27",
      stateName: "Maharashtra",
      invoicePrefix: "AW-",
      nextInvoiceNumber: 1,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bizRef.collection("parties").doc(PARTY_ID).set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Kiran Kirana",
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
  await assertSucceeds(
    bizRef.collection("staffMembers").doc("staff_bob").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Bob Counter",
      role: "CASHIER",
      email: "bob@example.com",
      inviteCode: "AW-BOB01",
      active: true,
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice creates invite restricted to bob@example.com as CASHIER
  const inviteRef = aliceDb.collection("businessInvites").doc("AW-BOB01");
  await assertSucceeds(
    inviteRef.set({
      ownerUid: ALICE_UID,
      businessId: BIZ_ID,
      businessName: "Asha Wholesale",
      staffId: "staff_bob",
      staffName: "Bob Counter",
      role: "CASHIER",
      targetEmail: "bob@example.com",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Email spoofing / mismatch checks
  const grantRefForBobUnverified = bobUnverifiedDb
    .collection("users").doc(ALICE_UID)
    .collection("businesses").doc(BIZ_ID)
    .collection("staffGrants").doc(BOB_UID);
  await assertFails(
    grantRefForBobUnverified.set({
      ownerUid: ALICE_UID,
      businessId: BIZ_ID,
      staffUid: BOB_UID,
      staffId: "staff_bob",
      staffName: "Bob Counter",
      role: "CASHIER",
      inviteCode: "AW-BOB01",
      email: "bob@example.com",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const grantRefForWrongEmail = bobWrongEmailDb
    .collection("users").doc(ALICE_UID)
    .collection("businesses").doc(BIZ_ID)
    .collection("staffGrants").doc(BOB_UID);
  await assertFails(
    grantRefForWrongEmail.set({
      ownerUid: ALICE_UID,
      businessId: BIZ_ID,
      staffUid: BOB_UID,
      staffId: "staff_bob",
      staffName: "Bob Counter",
      role: "CASHIER",
      inviteCode: "AW-BOB01",
      email: "intruder@example.com",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Role escalation on claim must fail (trying ADMIN for CASHIER invite)
  const bobGrantRef = bobDb
    .collection("users").doc(ALICE_UID)
    .collection("businesses").doc(BIZ_ID)
    .collection("staffGrants").doc(BOB_UID);
  await assertFails(
    bobGrantRef.set({
      ownerUid: ALICE_UID,
      businessId: BIZ_ID,
      staffUid: BOB_UID,
      staffId: "staff_bob",
      staffName: "Bob Counter",
      role: "ADMIN",
      inviteCode: "AW-BOB01",
      email: "bob@example.com",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid claim: step 1 write staffGrants/{bobUid}, step 2 mark invite redeemed, step 3 write joinedBusinesses/{bizId}
  await assertSucceeds(
    bobGrantRef.set({
      ownerUid: ALICE_UID,
      businessId: BIZ_ID,
      staffUid: BOB_UID,
      staffId: "staff_bob",
      staffName: "Bob Counter",
      role: "CASHIER",
      inviteCode: "AW-BOB01",
      email: "bob@example.com",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("businessInvites").doc("AW-BOB01").update({
      active: false,
      redeemedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("joinedBusinesses").doc(BIZ_ID).set({
      staffUid: BOB_UID,
      ownerUid: ALICE_UID,
      businessId: BIZ_ID,
      businessName: "Asha Wholesale",
      staffId: "staff_bob",
      staffName: "Bob Counter",
      role: "CASHIER",
      inviteCode: "AW-BOB01",
      active: true,
      joinedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Joined CASHIER can read business & parties, create invoices, bump nextInvoiceNumber
  const bobAliceBiz = bobDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);
  await assertSucceeds(bobAliceBiz.get());
  await assertSucceeds(bobAliceBiz.collection("parties").get());
  await assertSucceeds(
    bobAliceBiz.collection("invoices").doc("bob_inv_1").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      partyId: PARTY_ID,
      partyName: "Kiran Kirana",
      partyStateCode: "27",
      invoiceNumber: "AW-0001",
      invoiceSeq: 1,
      invoiceDateMs: Date.now(),
      supplyType: "INTRA_STATE",
      gstInvoice: true,
      subtotalPaise: 5000,
      discountPaise: 0,
      additionalChargesPaise: 0,
      cgstPaise: 450,
      sgstPaise: 450,
      igstPaise: 0,
      roundOffPaise: 0,
      grandTotalPaise: 5900,
      paidPaise: 5900,
      status: "PAID",
      createdByStaffId: "staff_bob",
      createdByStaffName: "Bob Counter",
      lineItems: [{ itemId: ITEM_ID, name: "Oil", qtyMilli: 1000, totalPaise: 5900 }],
      deleted: false,
      clientUpdatedAtMs: Date.now(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobAliceBiz.update({
      nextInvoiceNumber: 2,
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertSucceeds(
    bobAliceBiz.collection("invoices").doc("bob_inv_1").update({
      notes: "Counter paid",
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 40),
    })
  );

  // Cashier CANNOT edit business profile name, CANNOT edit staffMembers, CANNOT hard delete
  await assertFails(
    bobAliceBiz.update({
      legalName: "Hijacked Co",
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertFails(
    bobAliceBiz.collection("staffMembers").doc("staff_bob").update({
      role: "ADMIN",
      clientUpdatedAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertFails(bobAliceBiz.collection("parties").doc(PARTY_ID).delete());

  // Alice revokes Bob's grant -> immediate denial
  await assertSucceeds(
    bizRef.collection("staffGrants").doc(BOB_UID).update({
      active: false,
      updatedAt: new Date(Date.now() - 50),
    })
  );
  await assertFails(bobAliceBiz.collection("parties").get());
  await assertFails(bobAliceBiz.get());
});

function makeBizData(userId, overrides = {}) {
  const ts = validPastDate();
  return {
    userId,
    legalName: "Asha Enterprises",
    gstRegistered: false,
    stateCode: "27",
    stateName: "Maharashtra",
    invoicePrefix: "LB-",
    nextInvoiceNumber: 1,
    deleted: false,
    clientUpdatedAtMs: Date.now(),
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makePartyData(userId, businessId, overrides = {}) {
  const ts = validPastDate();
  return {
    userId,
    businessId,
    name: "Sharma Retail",
    partyType: "CUSTOMER",
    stateCode: "27",
    stateName: "Maharashtra",
    openingBalancePaise: 0,
    creditLimitPaise: 0,
    deleted: false,
    clientUpdatedAtMs: Date.now(),
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

async function seedEntitlement(userId, data) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("entitlements").doc(userId).set(data);
  });
}

async function seedBusinessAndParty(userId, bizId = BIZ_ID, partyId = PARTY_ID) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const bizRef = db.collection("users").doc(userId).collection("businesses").doc(bizId);
    await bizRef.set(makeBizData(userId));
    await bizRef.collection("parties").doc(partyId).set(makePartyData(userId, bizId));
  });
}

test("Entitlements: owner read-only, non-owner denied, all client writes denied", async () => {
  await seedEntitlement(ALICE_UID, {
    planTier: "PLUS",
    billingCycle: "ANNUAL",
    expiresAtMs: Date.now() + 86_400_000,
    trialUsed: true,
    trialEndsAtMs: 0,
    founderUsed: false,
    referralBonusDays: 0,
    referralCount: 0,
    billingEnforcementEnabled: true,
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Read access
  await assertFails(unauthDb.collection("entitlements").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("entitlements").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("entitlements").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("entitlements").get());
  await assertFails(bobDb.collection("entitlements").get());

  // Writes strictly denied for owner, non-owner, and unauthenticated
  await assertFails(
    aliceDb.collection("entitlements").doc(ALICE_UID).update({ planTier: "BUSINESS", expiresAtMs: 0 })
  );
  await assertFails(
    aliceDb.collection("entitlements").doc(ALICE_UID).set({
      planTier: "BUSINESS",
      expiresAtMs: 0,
      billingEnforcementEnabled: false,
    })
  );
  await assertFails(aliceDb.collection("entitlements").doc(ALICE_UID).delete());
  await assertFails(
    bobDb.collection("entitlements").doc(BOB_UID).set({
      planTier: "BUSINESS",
      expiresAtMs: 0,
      billingEnforcementEnabled: false,
    })
  );
  await assertFails(bobDb.collection("entitlements").doc(ALICE_UID).delete());
  await assertFails(
    unauthDb.collection("entitlements").doc(ALICE_UID).set({ planTier: "BUSINESS" })
  );
});

test("paymentOrders: strictly server-only (all client reads and writes denied)", async () => {
  const orderId = "order_test_001";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("paymentOrders").doc(orderId).set({
      orderId,
      uid: ALICE_UID,
      planTier: "PLUS",
      billingCycle: "ANNUAL",
      expectedAmountInr: 299,
      durationDays: 365,
      status: "ACTIVE",
      fulfilled: false,
      createdAtMs: Date.now(),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  for (const db of [unauthDb, aliceDb, bobDb]) {
    const orderRef = db.collection("paymentOrders").doc(orderId);
    await assertFails(orderRef.get());
    await assertFails(db.collection("paymentOrders").get());
    await assertFails(orderRef.update({ status: "PAID", fulfilled: true }));
    await assertFails(orderRef.delete());
    await assertFails(
      db.collection("paymentOrders").doc("order_forged").set({
        orderId: "order_forged",
        uid: ALICE_UID,
        planTier: "BUSINESS",
        status: "PAID",
        fulfilled: true,
      })
    );
  }
});

test("canSyncCloud: allows missing entitlement, disabled enforcement, active paid, lifetime paid, and active trial", async () => {
  const now = Date.now();
  const future = now + 86_400_000;
  const past = now - 86_400_000;

  // 1. No entitlement doc -> allowed
  const db1 = testEnv.authenticatedContext("u_no_ent").firestore();
  await assertSucceeds(
    db1.collection("users").doc("u_no_ent").collection("businesses").doc(BIZ_ID).set(makeBizData("u_no_ent"))
  );

  // 2. billingEnforcementEnabled: false -> allowed even on FREE with expired trial
  await seedEntitlement("u_disabled", {
    planTier: "FREE",
    expiresAtMs: 0,
    trialEndsAtMs: past,
    billingEnforcementEnabled: false,
  });
  const db2 = testEnv.authenticatedContext("u_disabled").firestore();
  await assertSucceeds(
    db2.collection("users").doc("u_disabled").collection("businesses").doc(BIZ_ID).set(makeBizData("u_disabled"))
  );

  // 3. Active PLUS (expiresAtMs > now) -> allowed
  await seedEntitlement("u_plus_active", {
    planTier: "PLUS",
    expiresAtMs: future,
    trialEndsAtMs: 0,
    billingEnforcementEnabled: true,
  });
  const db3 = testEnv.authenticatedContext("u_plus_active").firestore();
  await assertSucceeds(
    db3.collection("users").doc("u_plus_active").collection("businesses").doc(BIZ_ID).set(makeBizData("u_plus_active"))
  );

  // 4. Active BUSINESS (expiresAtMs > now) -> allowed
  await seedEntitlement("u_biz_active", {
    planTier: "BUSINESS",
    expiresAtMs: future,
    trialEndsAtMs: 0,
    billingEnforcementEnabled: true,
  });
  const db4 = testEnv.authenticatedContext("u_biz_active").firestore();
  await assertSucceeds(
    db4.collection("users").doc("u_biz_active").collection("businesses").doc(BIZ_ID).set(makeBizData("u_biz_active"))
  );

  // 5. Lifetime/manual PLUS (expiresAtMs == 0) -> allowed
  await seedEntitlement("u_plus_zero", {
    planTier: "PLUS",
    expiresAtMs: 0,
    trialEndsAtMs: 0,
    billingEnforcementEnabled: true,
  });
  const db5 = testEnv.authenticatedContext("u_plus_zero").firestore();
  await assertSucceeds(
    db5.collection("users").doc("u_plus_zero").collection("businesses").doc(BIZ_ID).set(makeBizData("u_plus_zero"))
  );

  // 6. Lifetime/manual BUSINESS (expiresAtMs == 0) -> allowed
  await seedEntitlement("u_biz_zero", {
    planTier: "BUSINESS",
    expiresAtMs: 0,
    trialEndsAtMs: 0,
    billingEnforcementEnabled: true,
  });
  const db6 = testEnv.authenticatedContext("u_biz_zero").firestore();
  await assertSucceeds(
    db6.collection("users").doc("u_biz_zero").collection("businesses").doc(BIZ_ID).set(makeBizData("u_biz_zero"))
  );

  // 7. FREE with active trial (trialEndsAtMs > now) -> allowed
  await seedEntitlement("u_trial_active", {
    planTier: "FREE",
    expiresAtMs: 0,
    trialEndsAtMs: future,
    billingEnforcementEnabled: true,
  });
  const db7 = testEnv.authenticatedContext("u_trial_active").firestore();
  await assertSucceeds(
    db7.collection("users").doc("u_trial_active").collection("businesses").doc(BIZ_ID).set(makeBizData("u_trial_active"))
  );

  // 8. Expired PLUS with still-active trial -> allowed via active trial
  await seedEntitlement("u_exp_plus_trial", {
    planTier: "PLUS",
    expiresAtMs: past,
    trialEndsAtMs: future,
    billingEnforcementEnabled: true,
  });
  const db8 = testEnv.authenticatedContext("u_exp_plus_trial").firestore();
  await assertSucceeds(
    db8.collection("users").doc("u_exp_plus_trial").collection("businesses").doc(BIZ_ID).set(makeBizData("u_exp_plus_trial"))
  );
});

test("canSyncCloud: denies writes for expired paid, expired/missing FREE trial, and malformed types, while keeping read & delete allowed", async () => {
  const now = Date.now();
  const future = now + 86_400_000;
  const past = now - 86_400_000;

  const blockedCases = [
    ["u_plus_expired", { planTier: "PLUS", expiresAtMs: past, trialEndsAtMs: 0, billingEnforcementEnabled: true }],
    ["u_biz_expired", { planTier: "BUSINESS", expiresAtMs: past, trialEndsAtMs: past, billingEnforcementEnabled: true }],
    ["u_free_no_trial", { planTier: "FREE", billingEnforcementEnabled: true }],
    ["u_free_expired_trial", { planTier: "FREE", expiresAtMs: 0, trialEndsAtMs: past, billingEnforcementEnabled: true }],
    ["u_free_future_exp", { planTier: "FREE", expiresAtMs: future, trialEndsAtMs: 0, billingEnforcementEnabled: true }],
    ["u_bad_exp_str", { planTier: "PLUS", expiresAtMs: String(future), trialEndsAtMs: 0, billingEnforcementEnabled: true }],
    ["u_bad_exp_null", { planTier: "PLUS", expiresAtMs: null, trialEndsAtMs: 0, billingEnforcementEnabled: true }],
    ["u_bad_exp_neg", { planTier: "BUSINESS", expiresAtMs: -1, trialEndsAtMs: 0, billingEnforcementEnabled: true }],
    ["u_bad_tier_type", { planTier: 123, expiresAtMs: 0, trialEndsAtMs: 0, billingEnforcementEnabled: true }],
    ["u_bad_trial_str", { planTier: "FREE", expiresAtMs: 0, trialEndsAtMs: String(future), billingEnforcementEnabled: true }],
  ];

  for (const [uid, ent] of blockedCases) {
    await seedEntitlement(uid, ent);
    await seedBusinessAndParty(uid, BIZ_ID, PARTY_ID);

    const db = testEnv.authenticatedContext(uid).firestore();
    const bizRef = db.collection("users").doc(uid).collection("businesses").doc(BIZ_ID);
    const partyRef = bizRef.collection("parties").doc(PARTY_ID);

    // Writes (create & update) MUST be denied
    await assertFails(
      db.collection("users").doc(uid).collection("businesses").doc("new_biz").set(makeBizData(uid))
    );
    await assertFails(
      bizRef.update({
        legalName: "Blocked Edit",
        clientUpdatedAtMs: Date.now(),
        updatedAt: new Date(Date.now() - 100),
      })
    );
    await assertFails(
      bizRef.collection("parties").doc("new_party").set(makePartyData(uid, BIZ_ID))
    );
    await assertFails(
      partyRef.update({
        name: "Blocked Edit",
        clientUpdatedAtMs: Date.now(),
        updatedAt: new Date(Date.now() - 100),
      })
    );

    // Reads & deletes MUST remain allowed so users can always export/delete their data
    await assertSucceeds(bizRef.get());
    await assertSucceeds(db.collection("users").doc(uid).collection("businesses").get());
    await assertSucceeds(partyRef.get());
    await assertSucceeds(bizRef.collection("parties").get());
    await assertSucceeds(partyRef.delete());
    await assertSucceeds(bizRef.delete());
  }
});

test("fcmTokens: strict owner-only CRUD and schema validation", async () => {
  const tokenId = "tok_android_001";
  const validToken = "fcm_valid_token_1234567890";
  const ts = validPastDate();

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const aliceTokenRef = aliceDb.collection("users").doc(ALICE_UID).collection("fcmTokens").doc(tokenId);
  const bobTokenRef = bobDb.collection("users").doc(ALICE_UID).collection("fcmTokens").doc(tokenId);
  const unauthTokenRef = unauthDb.collection("users").doc(ALICE_UID).collection("fcmTokens").doc(tokenId);

  // Owner create, read, list, update
  await assertSucceeds(
    aliceTokenRef.set({
      token: validToken,
      platform: "android",
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceTokenRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("fcmTokens").get());
  await assertSucceeds(
    aliceTokenRef.update({
      token: "fcm_updated_token_9876543210",
      platform: "web",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Schema & constraint validation on create/update
  await assertFails(
    aliceTokenRef.update({
      token: "short",
      platform: "android",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceTokenRef.update({
      token: "x".repeat(4097),
      platform: "android",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceTokenRef.update({
      token: validToken,
      platform: "desktop",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceTokenRef.update({
      token: validToken,
      platform: "android",
      updatedAt: new Date(Date.now() - 100),
      extraField: true,
    })
  );
  await assertFails(
    aliceTokenRef.update({
      token: validToken,
      platform: "android",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_missing_ts").set({
      token: validToken,
      platform: "ios",
    })
  );

  // Non-owner and unauthenticated users strictly denied
  for (const [db, ref] of [
    [bobDb, bobTokenRef],
    [unauthDb, unauthTokenRef],
  ]) {
    await assertFails(ref.get());
    await assertFails(db.collection("users").doc(ALICE_UID).collection("fcmTokens").get());
    await assertFails(
      ref.set({
        token: validToken,
        platform: "android",
        updatedAt: ts,
      })
    );
    await assertFails(
      ref.update({
        token: "fcm_hijacked_token_1234567890",
        platform: "android",
        updatedAt: ts,
      })
    );
    await assertFails(ref.delete());
  }

  // Owner delete
  await assertSucceeds(aliceTokenRef.delete());
});

