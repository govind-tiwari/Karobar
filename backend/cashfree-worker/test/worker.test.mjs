import assert from "node:assert/strict";
import test from "node:test";
import {
  computeNextEntitlement,
  computeWebhookSignature,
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

test("computeNextEntitlement extends from active expiry, marks founderUsed, and never downgrades higher tier", () => {
  const now = 1_750_000_000_000;
  const fresh = computeNextEntitlement(
    null,
    { orderId: "kb_1", planTier: "PLUS", billingCycle: "FOUNDER_YEAR1", durationDays: 365 },
    "999001",
    now,
  );
  assert.equal(fresh.planTier, "PLUS");
  assert.equal(fresh.founderUsed, true);
  assert.equal(fresh.billingEnforcementEnabled, true);
  assert.equal(fresh.expiresAtMs, now + 365 * 86_400_000);
  assert.equal(fresh.lastPaymentUtr, "999001");

  const extended = computeNextEntitlement(
    { planTier: "BUSINESS", expiresAtMs: now + 30 * 86_400_000, founderUsed: false },
    { orderId: "kb_2", planTier: "PLUS", billingCycle: "MONTHLY", durationDays: 30 },
    "999002",
    now,
  );
  assert.equal(extended.planTier, "BUSINESS");
  assert.equal(extended.expiresAtMs, now + 60 * 86_400_000);
});
