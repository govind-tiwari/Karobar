import assert from "node:assert/strict";
import test from "node:test";
import {
  buildVerifyOrderResponse,
  computeNextEntitlement,
  computeNextTrialEntitlement,
  computeReferralBonusEntitlement,
  computeWebhookSignature,
  isWebhookTimestampFresh,
  normalizeReferralCode,
  resolvePlanOffer,
  verifyWebhookSignature,
} from "../src/index.js";

test("resolvePlanOffer returns authoritative server-side prices and rejects invalid inputs", () => {
  assert.deepEqual(resolvePlanOffer("PLUS", "ANNUAL"), {
    planTier: "PLUS",
    billingCycle: "ANNUAL",
    amountInr: 299,
    durationDays: 365,
  });
  assert.deepEqual(resolvePlanOffer("BUSINESS", "FOUNDER_YEAR1"), {
    planTier: "BUSINESS",
    billingCycle: "FOUNDER_YEAR1",
    amountInr: 299,
    durationDays: 365,
  });
  assert.equal(resolvePlanOffer("FREE", "ANNUAL"), null);
  assert.equal(resolvePlanOffer("PLUS", "LIFETIME"), null);
});

test("verifyWebhookSignature validates raw body HMAC-SHA256 and rejects tampered payloads", async () => {
  const secret = "test_secret_12345";
  const ts = "1735000000000";
  const rawBody = '{"type":"PAYMENT_SUCCESS_WEBHOOK","data":{"order":{"order_amount":299.00}}}';
  const sig = await computeWebhookSignature(ts, rawBody, secret);

  assert.equal(await verifyWebhookSignature(ts, rawBody, sig, secret), true);
  // Re-formatted JSON (299.00 -> 299) MUST fail verification!
  assert.equal(
    await verifyWebhookSignature(ts, rawBody.replace("299.00", "299"), sig, secret),
    false,
  );
  assert.equal(await verifyWebhookSignature(ts, rawBody, "bad_sig", secret), false);
  assert.equal(await verifyWebhookSignature(ts, rawBody, sig, "wrong_secret"), false);
});

test("isWebhookTimestampFresh accepts ms/s epoch within ±10 min and rejects skewed or invalid timestamps", () => {
  const now = 1_750_000_000_000;
  const nowSec = Math.floor(now / 1000);

  assert.equal(isWebhookTimestampFresh(String(now), now), true);
  assert.equal(isWebhookTimestampFresh(String(now - 9 * 60_000), now), true);
  assert.equal(isWebhookTimestampFresh(String(now + 9 * 60_000), now), true);
  assert.equal(isWebhookTimestampFresh(String(nowSec), now), true);
  assert.equal(isWebhookTimestampFresh(String(nowSec - 599), now), true);

  assert.equal(isWebhookTimestampFresh(String(now - 10 * 60_000 - 1), now), false);
  assert.equal(isWebhookTimestampFresh(String(now + 10 * 60_000 + 1), now), false);
  assert.equal(isWebhookTimestampFresh(String(nowSec - 601), now), false);
  assert.equal(isWebhookTimestampFresh("", now), false);
  assert.equal(isWebhookTimestampFresh("not-a-timestamp", now), false);
  assert.equal(isWebhookTimestampFresh("0", now), false);
});

test("computeNextEntitlement extends from active expiry, marks founderUsed, and preserves higher tier and billingCycle", () => {
  const now = 1_750_000_000_000;
  const fresh = computeNextEntitlement(
    null,
    { orderId: "kb_1", planTier: "PLUS", billingCycle: "FOUNDER_YEAR1", durationDays: 365 },
    "999001",
    now,
  );
  assert.equal(fresh.planTier, "PLUS");
  assert.equal(fresh.billingCycle, "FOUNDER_YEAR1");
  assert.equal(fresh.founderUsed, true);
  assert.equal(fresh.billingEnforcementEnabled, true);
  assert.equal(fresh.expiresAtMs, now + 365 * 86_400_000);
  assert.equal(fresh.lastPaymentUtr, "999001");
  assert.equal(fresh.lastOrderId, "kb_1");

  const extended = computeNextEntitlement(
    { planTier: "BUSINESS", billingCycle: "ANNUAL", expiresAtMs: now + 30 * 86_400_000, founderUsed: false },
    { orderId: "kb_2", planTier: "PLUS", billingCycle: "MONTHLY", durationDays: 30 },
    "999002",
    now,
  );
  assert.equal(extended.planTier, "BUSINESS");
  assert.equal(extended.billingCycle, "ANNUAL");
  assert.equal(extended.expiresAtMs, now + 60 * 86_400_000);
});

test("computeNextEntitlement is idempotent when lastOrderId matches incoming order", () => {
  const now = 1_750_000_000_000;
  const existing = {
    planTier: "BUSINESS",
    billingCycle: "ANNUAL",
    expiresAtMs: now + 365 * 86_400_000,
    trialUsed: true,
    trialEndsAtMs: 0,
    founderUsed: false,
    referralBonusDays: 30,
    referralCount: 1,
    lastPaymentUtr: "utr_orig",
    lastOrderId: "kb_same_1",
    billingEnforcementEnabled: true,
    updatedAtMs: now - 5_000,
  };

  const replayed = computeNextEntitlement(
    existing,
    { orderId: "kb_same_1", planTier: "PLUS", billingCycle: "MONTHLY", durationDays: 30 },
    "utr_orig",
    now,
  );

  assert.equal(replayed.planTier, "BUSINESS");
  assert.equal(replayed.billingCycle, "ANNUAL");
  assert.equal(replayed.expiresAtMs, existing.expiresAtMs);
  assert.equal(replayed.lastOrderId, "kb_same_1");
  assert.equal(replayed.referralBonusDays, 30);
  assert.equal(replayed.updatedAtMs, existing.updatedAtMs);
});

test("buildVerifyOrderResponse includes reason for unfulfilled and fulfilled results", () => {
  assert.deepEqual(
    buildVerifyOrderResponse("kb_1", "PAID", {
      fulfilled: false,
      reason: "amount_or_currency_mismatch",
    }),
    {
      orderId: "kb_1",
      orderStatus: "PAID",
      fulfilled: false,
      planTier: "",
      expiresAtMs: 0,
      reason: "amount_or_currency_mismatch",
    },
  );
  assert.deepEqual(
    buildVerifyOrderResponse("kb_2", "PAID", {
      fulfilled: false,
      reason: "founder_already_used",
    }),
    {
      orderId: "kb_2",
      orderStatus: "PAID",
      fulfilled: false,
      planTier: "",
      expiresAtMs: 0,
      reason: "founder_already_used",
    },
  );
  assert.deepEqual(
    buildVerifyOrderResponse("kb_3", "PAID", {
      fulfilled: true,
      planTier: "PLUS",
      expiresAtMs: 1_800_000_000_000,
    }),
    {
      orderId: "kb_3",
      orderStatus: "PAID",
      fulfilled: true,
      planTier: "PLUS",
      expiresAtMs: 1_800_000_000_000,
      reason: "",
    },
  );
});

test("computeNextTrialEntitlement handles fresh user, existing FREE doc, alreadyUsed, and active paid plan", () => {
  const now = 1_750_000_000_000;
  const fourteenDaysMs = 14 * 86_400_000;

  // Fresh user (null doc)
  const fresh = computeNextTrialEntitlement(null, now, 14);
  assert.equal(fresh.alreadyUsed, false);
  assert.deepEqual(fresh.nextEntitlement, {
    planTier: "FREE",
    billingCycle: "ANNUAL",
    expiresAtMs: 0,
    trialUsed: true,
    trialEndsAtMs: now + fourteenDaysMs,
    founderUsed: false,
    referralBonusDays: 0,
    referralCount: 0,
    lastPaymentUtr: "",
    billingEnforcementEnabled: true,
    updatedAtMs: now,
  });

  // Existing FREE doc with referral bonus fields
  const freeDoc = {
    planTier: "FREE",
    billingCycle: "MONTHLY",
    expiresAtMs: 0,
    trialUsed: false,
    trialEndsAtMs: 0,
    founderUsed: false,
    referralBonusDays: 15,
    referralCount: 2,
    lastPaymentUtr: "",
    customField: "keep-me",
  };
  const fromFree = computeNextTrialEntitlement(freeDoc, now, 14);
  assert.equal(fromFree.alreadyUsed, false);
  assert.equal(fromFree.nextEntitlement.planTier, "FREE");
  assert.equal(fromFree.nextEntitlement.billingCycle, "MONTHLY");
  assert.equal(fromFree.nextEntitlement.trialUsed, true);
  assert.equal(fromFree.nextEntitlement.trialEndsAtMs, now + fourteenDaysMs);
  assert.equal(fromFree.nextEntitlement.referralBonusDays, 15);
  assert.equal(fromFree.nextEntitlement.referralCount, 2);
  assert.equal(fromFree.nextEntitlement.customField, "keep-me");
  assert.equal(fromFree.nextEntitlement.billingEnforcementEnabled, true);
  assert.equal(fromFree.nextEntitlement.updatedAtMs, now);

  // Already used trial
  const used = computeNextTrialEntitlement(
    { planTier: "FREE", trialUsed: true, trialEndsAtMs: now - 1000 },
    now,
    14,
  );
  assert.deepEqual(used, { alreadyUsed: true, nextEntitlement: null });

  // Active paid plan preserves planTier, expiresAtMs, founderUsed, lastPaymentUtr
  const paidExpiry = now + 300 * 86_400_000;
  const fromPaid = computeNextTrialEntitlement(
    {
      planTier: "BUSINESS",
      billingCycle: "FOUNDER_YEAR1",
      expiresAtMs: paidExpiry,
      founderUsed: true,
      referralBonusDays: 30,
      referralCount: 1,
      lastPaymentUtr: "utr_paid_1",
      lastOrderId: "kb_paid_1",
      trialUsed: false,
    },
    now,
    14,
  );
  assert.equal(fromPaid.alreadyUsed, false);
  assert.equal(fromPaid.nextEntitlement.planTier, "BUSINESS");
  assert.equal(fromPaid.nextEntitlement.billingCycle, "FOUNDER_YEAR1");
  assert.equal(fromPaid.nextEntitlement.expiresAtMs, paidExpiry);
  assert.equal(fromPaid.nextEntitlement.founderUsed, true);
  assert.equal(fromPaid.nextEntitlement.referralBonusDays, 30);
  assert.equal(fromPaid.nextEntitlement.referralCount, 1);
  assert.equal(fromPaid.nextEntitlement.lastPaymentUtr, "utr_paid_1");
  assert.equal(fromPaid.nextEntitlement.lastOrderId, "kb_paid_1");
  assert.equal(fromPaid.nextEntitlement.trialUsed, true);
  assert.equal(fromPaid.nextEntitlement.trialEndsAtMs, now + fourteenDaysMs);
  assert.equal(fromPaid.nextEntitlement.billingEnforcementEnabled, true);
});

test("normalizeReferralCode trims, uppercases, and validates length and allowed characters", () => {
  assert.equal(normalizeReferralCode("  karobar-2026  "), "KAROBAR-2026");
  assert.equal(normalizeReferralCode("ab12"), "AB12");
  assert.equal(normalizeReferralCode("a".repeat(24)), "A".repeat(24));
  assert.equal(normalizeReferralCode("abc"), "");
  assert.equal(normalizeReferralCode("a".repeat(25)), "");
  assert.equal(normalizeReferralCode("bad code!"), "");
  assert.equal(normalizeReferralCode("code_underscore"), "");
  assert.equal(normalizeReferralCode(null), "");
  assert.equal(normalizeReferralCode(""), "");
});

test("computeReferralBonusEntitlement upgrades FREE to PLUS, keeps active BUSINESS, and enforces yearly cap", () => {
  const now = 1_750_000_000_000;
  const thirtyDaysMs = 30 * 86_400_000;

  // FREE -> PLUS (+30 days from now)
  const fromFree = computeReferralBonusEntitlement(
    {
      planTier: "FREE",
      billingCycle: "ANNUAL",
      expiresAtMs: 0,
      trialUsed: true,
      referralCount: 0,
      referralBonusDays: 0,
      customField: "keep",
    },
    30,
    now,
    12,
  );
  assert.equal(fromFree.capped, false);
  assert.equal(fromFree.nextEntitlement.planTier, "PLUS");
  assert.equal(fromFree.nextEntitlement.expiresAtMs, now + thirtyDaysMs);
  assert.equal(fromFree.nextEntitlement.referralCount, 1);
  assert.equal(fromFree.nextEntitlement.referralBonusDays, 30);
  assert.equal(fromFree.nextEntitlement.trialUsed, true);
  assert.equal(fromFree.nextEntitlement.customField, "keep");
  assert.equal(fromFree.nextEntitlement.billingEnforcementEnabled, true);
  assert.equal(fromFree.nextEntitlement.updatedAtMs, now);

  // Active BUSINESS stays BUSINESS and extends from existing expiresAtMs
  const activeExpiry = now + 60 * 86_400_000;
  const fromBusiness = computeReferralBonusEntitlement(
    {
      planTier: "BUSINESS",
      billingCycle: "ANNUAL",
      expiresAtMs: activeExpiry,
      referralCount: 2,
      referralBonusDays: 60,
      founderUsed: true,
    },
    30,
    now,
    12,
  );
  assert.equal(fromBusiness.capped, false);
  assert.equal(fromBusiness.nextEntitlement.planTier, "BUSINESS");
  assert.equal(fromBusiness.nextEntitlement.expiresAtMs, activeExpiry + thirtyDaysMs);
  assert.equal(fromBusiness.nextEntitlement.referralCount, 3);
  assert.equal(fromBusiness.nextEntitlement.referralBonusDays, 90);
  assert.equal(fromBusiness.nextEntitlement.founderUsed, true);

  // Yearly cap reached (referralCount === 12)
  const capped = computeReferralBonusEntitlement(
    {
      planTier: "PLUS",
      expiresAtMs: activeExpiry,
      referralCount: 12,
      referralBonusDays: 360,
    },
    30,
    now,
    12,
  );
  assert.deepEqual(capped, { capped: true, nextEntitlement: null });
});
