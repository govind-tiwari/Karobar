/**
 * Karobar Cashfree Payment Gateway Worker (Cloudflare Workers, zero runtime deps).
 *
 * Endpoints:
 *   POST /create-order  (Auth: Firebase ID token) -> creates server-priced Cashfree PG order
 *   POST /verify-order  (Auth: Firebase ID token) -> re-verifies order status via Cashfree API and fulfills
 *   POST /webhook       (Auth: HMAC-SHA256 x-webhook-signature on raw body) -> verifies & fulfills idempotently
 *   GET  /health        -> lightweight health check
 *
 * Required secrets (via `wrangler secret put`):
 *   CASHFREE_APP_ID
 *   CASHFREE_SECRET_KEY
 *   FIREBASE_SERVICE_ACCOUNT_JSON
 */

export const PLAN_CATALOG = Object.freeze({
  PLUS: Object.freeze({
    MONTHLY: Object.freeze({ amountInr: 49, durationDays: 30 }),
    ANNUAL: Object.freeze({ amountInr: 299, durationDays: 365 }),
    THREE_YEAR: Object.freeze({ amountInr: 699, durationDays: 1095 }),
    FOUNDER_YEAR1: Object.freeze({ amountInr: 99, durationDays: 365 }),
  }),
  BUSINESS: Object.freeze({
    MONTHLY: Object.freeze({ amountInr: 99, durationDays: 30 }),
    ANNUAL: Object.freeze({ amountInr: 699, durationDays: 365 }),
    THREE_YEAR: Object.freeze({ amountInr: 1599, durationDays: 1095 }),
    FOUNDER_YEAR1: Object.freeze({ amountInr: 299, durationDays: 365 }),
  }),
});

const TIER_RANK = Object.freeze({ FREE: 0, PLUS: 1, BUSINESS: 2 });
const DAY_MS = 86_400_000;

const GOOGLE_JWK_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

let cachedJwks = { keys: [], expiresAtMs: 0 };
let cachedSaToken = { token: "", expiresAtMs: 0 };

function cashfreeBaseUrl(env) {
  return String(env.CASHFREE_ENV || "SANDBOX").toUpperCase() === "PRODUCTION"
    ? "https://api.cashfree.com/pg"
    : "https://sandbox.cashfree.com/pg";
}

function firestoreDocsBase(env) {
  const projectId = env.FIREBASE_PROJECT_ID;
  const dbId = env.FIREBASE_DATABASE_ID || "(default)";
  return `https://firestore.googleapis.com/v1/projects/${projectId}/databases/${dbId}/documents`;
}

export function resolvePlanOffer(planTier, billingCycle) {
  const tier = String(planTier || "").toUpperCase();
  const cycle = String(billingCycle || "").toUpperCase();
  const entry = PLAN_CATALOG[tier]?.[cycle];
  if (!entry) return null;
  return { planTier: tier, billingCycle: cycle, amountInr: entry.amountInr, durationDays: entry.durationDays };
}

export function computeNextEntitlement(existing, order, cfPaymentId, nowMs = Date.now()) {
  const prevTier = String(existing?.planTier || "FREE").toUpperCase();
  const prevExpiresAt = Number(existing?.expiresAtMs || 0);
  const prevActive = prevTier !== "FREE" && prevExpiresAt > nowMs;

  const newTierRank = TIER_RANK[order.planTier] ?? 0;
  const prevTierRank = TIER_RANK[prevTier] ?? 0;
  const effectiveTier = prevActive && prevTierRank > newTierRank ? prevTier : order.planTier;

  const baseMs = prevActive ? prevExpiresAt : nowMs;
  const expiresAtMs = baseMs + order.durationDays * DAY_MS;
  const founderUsed = Boolean(existing?.founderUsed) || order.billingCycle === "FOUNDER_YEAR1";

  return {
    planTier: effectiveTier,
    billingCycle: order.billingCycle,
    expiresAtMs,
    trialUsed: Boolean(existing?.trialUsed),
    trialEndsAtMs: Number(existing?.trialEndsAtMs || 0),
    founderUsed,
    referralBonusDays: Number(existing?.referralBonusDays || 0),
    referralCount: Number(existing?.referralCount || 0),
    lastPaymentUtr: String(cfPaymentId || existing?.lastPaymentUtr || ""),
    lastOrderId: String(order.orderId || ""),
    billingEnforcementEnabled: true,
    updatedAtMs: nowMs,
  };
}

export async function computeWebhookSignature(timestamp, rawBody, secretKey) {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secretKey),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sigBuf = await crypto.subtle.sign("HMAC", key, enc.encode(`${timestamp}${rawBody}`));
  return bytesToBase64(new Uint8Array(sigBuf));
}

export function timingSafeEqualStr(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  const enc = new TextEncoder();
  const ab = enc.encode(a);
  const bb = enc.encode(b);
  if (ab.length !== bb.length) return false;
  let diff = 0;
  for (let i = 0; i < ab.length; i++) {
    diff |= ab[i] ^ bb[i];
  }
  return diff === 0;
}

export async function verifyWebhookSignature(timestamp, rawBody, providedSignature, secretKey) {
  if (!timestamp || !providedSignature || !secretKey) return false;
  const expected = await computeWebhookSignature(timestamp, rawBody, secretKey);
  return timingSafeEqualStr(expected, providedSignature);
}

function bytesToBase64(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
  return btoa(binary);
}

function base64UrlDecode(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/").padEnd(Math.ceil(str.length / 4) * 4, "=");
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function base64UrlEncode(input) {
  const bytes = input instanceof Uint8Array ? input : new TextEncoder().encode(input);
  return bytesToBase64(bytes).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json",
      "Cache-Control": "no-store",
    },
  });
}

function sanitizePhone(raw) {
  const digits = String(raw || "").replace(/\D/g, "");
  if (digits.length === 12 && digits.startsWith("91")) return digits.slice(2);
  if (digits.length === 10) return digits;
  return "";
}

function sanitizeOrderId(raw) {
  const clean = String(raw || "").trim();
  if (!/^[a-zA-Z0-9_-]{6,64}$/.test(clean)) return "";
  return clean;
}

async function getGoogleJwks() {
  const now = Date.now();
  if (cachedJwks.keys.length > 0 && now < cachedJwks.expiresAtMs) {
    return cachedJwks.keys;
  }
  const res = await fetch(GOOGLE_JWK_URL);
  if (!res.ok) throw new Error("Failed to fetch Firebase public keys.");
  const cc = res.headers.get("cache-control") || "";
  const maxAgeMatch = cc.match(/max-age=(\d+)/);
  const ttlMs = (maxAgeMatch ? Number(maxAgeMatch[1]) : 3600) * 1000;
  const data = await res.json();
  cachedJwks = { keys: Array.isArray(data.keys) ? data.keys : [], expiresAtMs: now + ttlMs };
  return cachedJwks.keys;
}

async function verifyFirebaseIdToken(authHeader, projectId) {
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw new Error("Missing Bearer token.");
  }
  const token = authHeader.slice(7).trim();
  const parts = token.split(".");
  if (parts.length !== 3) throw new Error("Malformed ID token.");

  const [headerB64, payloadB64, sigB64] = parts;
  const header = JSON.parse(new TextDecoder().decode(base64UrlDecode(headerB64)));
  const payload = JSON.parse(new TextDecoder().decode(base64UrlDecode(payloadB64)));
  if (header.alg !== "RS256" || !header.kid) throw new Error("Unsupported token algorithm.");

  const nowSec = Math.floor(Date.now() / 1000);
  if (payload.aud !== projectId) throw new Error("Invalid token audience.");
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) throw new Error("Invalid token issuer.");
  if (!payload.sub || typeof payload.sub !== "string") throw new Error("Missing token subject.");
  if (typeof payload.exp !== "number" || payload.exp <= nowSec) throw new Error("Token expired.");
  if (typeof payload.iat !== "number" || payload.iat > nowSec + 60) throw new Error("Invalid token issued-at.");

  const jwks = await getGoogleJwks();
  const jwk = jwks.find((k) => k.kid === header.kid);
  if (!jwk) throw new Error("Unknown token signing key.");

  const key = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"],
  );
  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    key,
    base64UrlDecode(sigB64),
    new TextEncoder().encode(`${headerB64}.${payloadB64}`),
  );
  if (!valid) throw new Error("Invalid token signature.");

  return {
    uid: payload.sub,
    email: typeof payload.email === "string" ? payload.email : "",
    name: typeof payload.name === "string" ? payload.name : "",
  };
}

function pemToArrayBuffer(pem) {
  const clean = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes.buffer;
}

async function getFirestoreAccessToken(env) {
  const now = Date.now();
  if (cachedSaToken.token && now < cachedSaToken.expiresAtMs - 60_000) {
    return cachedSaToken.token;
  }
  const saRaw = env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (!saRaw) throw new Error("Missing FIREBASE_SERVICE_ACCOUNT_JSON secret.");
  const sa = JSON.parse(saRaw);

  const nowSec = Math.floor(now / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64UrlEncode(
    JSON.stringify({
      iss: sa.client_email,
      scope: "https://www.googleapis.com/auth/datastore",
      aud: "https://oauth2.googleapis.com/token",
      iat: nowSec,
      exp: nowSec + 3600,
    }),
  );
  const privateKey = await crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sigBuf = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    privateKey,
    new TextEncoder().encode(`${header}.${claim}`),
  );
  const jwt = `${header}.${claim}.${base64UrlEncode(new Uint8Array(sigBuf))}`;

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  });
  if (!tokenRes.ok) {
    throw new Error(`Failed to obtain Firestore access token (HTTP ${tokenRes.status}).`);
  }
  const data = await tokenRes.json();
  cachedSaToken = { token: data.access_token, expiresAtMs: now + (data.expires_in || 3600) * 1000 };
  return cachedSaToken.token;
}

function toFsValue(val) {
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    return Number.isInteger(val) ? { integerValue: String(val) } : { doubleValue: val };
  }
  return { stringValue: String(val ?? "") };
}

function fromFsFields(fields = {}) {
  const out = {};
  for (const [k, v] of Object.entries(fields)) {
    if ("stringValue" in v) out[k] = v.stringValue;
    else if ("integerValue" in v) out[k] = Number(v.integerValue);
    else if ("doubleValue" in v) out[k] = Number(v.doubleValue);
    else if ("booleanValue" in v) out[k] = Boolean(v.booleanValue);
  }
  return out;
}

async function fsGetDoc(env, path) {
  const token = await getFirestoreAccessToken(env);
  const res = await fetch(`${firestoreDocsBase(env)}/${path}`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`Firestore GET ${path} failed (HTTP ${res.status}).`);
  const doc = await res.json();
  return fromFsFields(doc.fields);
}

async function fsSetDoc(env, path, obj) {
  const token = await getFirestoreAccessToken(env);
  const fields = {};
  for (const [k, v] of Object.entries(obj)) fields[k] = toFsValue(v);
  const res = await fetch(`${firestoreDocsBase(env)}/${path}`, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ fields }),
  });
  if (!res.ok) throw new Error(`Firestore PATCH ${path} failed (HTTP ${res.status}).`);
}

async function fsUpdateFields(env, path, obj) {
  const token = await getFirestoreAccessToken(env);
  const fields = {};
  const maskParams = new URLSearchParams();
  for (const [k, v] of Object.entries(obj)) {
    fields[k] = toFsValue(v);
    maskParams.append("updateMask.fieldPaths", k);
  }
  const res = await fetch(`${firestoreDocsBase(env)}/${path}?${maskParams.toString()}`, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ fields }),
  });
  if (!res.ok) throw new Error(`Firestore update ${path} failed (HTTP ${res.status}).`);
}

function cashfreeHeaders(env) {
  return {
    "Content-Type": "application/json",
    "x-api-version": env.CASHFREE_API_VERSION || "2026-01-01",
    "x-client-id": env.CASHFREE_APP_ID,
    "x-client-secret": env.CASHFREE_SECRET_KEY,
  };
}

async function fetchCashfreeOrder(env, orderId) {
  const res = await fetch(`${cashfreeBaseUrl(env)}/orders/${encodeURIComponent(orderId)}`, {
    headers: cashfreeHeaders(env),
  });
  if (!res.ok) {
    throw new Error(`Cashfree GET order failed (HTTP ${res.status}).`);
  }
  return res.json();
}

async function fetchCashfreePayments(env, orderId) {
  const res = await fetch(`${cashfreeBaseUrl(env)}/orders/${encodeURIComponent(orderId)}/payments`, {
    headers: cashfreeHeaders(env),
  });
  if (!res.ok) return [];
  const data = await res.json();
  return Array.isArray(data) ? data : [];
}

async function fulfillPaidOrder(env, orderId, cfOrder, cfPaymentIdHint = "") {
  const orderDoc = await fsGetDoc(env, `paymentOrders/${orderId}`);
  if (!orderDoc) {
    return { fulfilled: false, reason: "order_not_found" };
  }
  if (orderDoc.fulfilled === true) {
    const ent = await fsGetDoc(env, `entitlements/${orderDoc.uid}`);
    return {
      fulfilled: true,
      alreadyFulfilled: true,
      planTier: ent?.planTier || orderDoc.planTier,
      expiresAtMs: ent?.expiresAtMs || 0,
    };
  }

  const orderStatus = String(cfOrder?.order_status || "").toUpperCase();
  const orderCurrency = String(cfOrder?.order_currency || "").toUpperCase();
  const paidAmount = Number(cfOrder?.order_amount);
  const expectedAmount = Number(orderDoc.expectedAmountInr);

  if (orderStatus !== "PAID") {
    return { fulfilled: false, reason: `order_status_${orderStatus || "unknown"}` };
  }
  if (orderCurrency !== "INR" || !Number.isFinite(paidAmount) || Math.abs(paidAmount - expectedAmount) > 0.01) {
    await fsUpdateFields(env, `paymentOrders/${orderId}`, {
      status: "AMOUNT_MISMATCH",
      updatedAtMs: Date.now(),
    });
    return { fulfilled: false, reason: "amount_or_currency_mismatch" };
  }

  let cfPaymentId = cfPaymentIdHint;
  if (!cfPaymentId) {
    const payments = await fetchCashfreePayments(env, orderId);
    const success = payments.find((p) => String(p.payment_status || "").toUpperCase() === "SUCCESS");
    cfPaymentId = String(success?.cf_payment_id || "");
  }

  const existingEnt = await fsGetDoc(env, `entitlements/${orderDoc.uid}`);
  const nextEnt = computeNextEntitlement(
    existingEnt,
    {
      orderId,
      planTier: orderDoc.planTier,
      billingCycle: orderDoc.billingCycle,
      durationDays: Number(orderDoc.durationDays || 365),
    },
    cfPaymentId,
  );

  await fsSetDoc(env, `entitlements/${orderDoc.uid}`, nextEnt);
  await fsUpdateFields(env, `paymentOrders/${orderId}`, {
    status: "PAID",
    fulfilled: true,
    cfPaymentId,
    fulfilledAtMs: Date.now(),
  });

  return {
    fulfilled: true,
    alreadyFulfilled: false,
    planTier: nextEnt.planTier,
    expiresAtMs: nextEnt.expiresAtMs,
  };
}

async function handleCreateOrder(request, env, url) {
  let auth;
  try {
    auth = await verifyFirebaseIdToken(request.headers.get("Authorization"), env.FIREBASE_PROJECT_ID);
  } catch (err) {
    return jsonResponse({ error: err.message || "Unauthorized" }, 401);
  }

  let body;
  try {
    body = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400);
  }

  const offer = resolvePlanOffer(body?.planTier, body?.billingCycle);
  if (!offer) {
    return jsonResponse({ error: "Invalid planTier or billingCycle" }, 400);
  }

  const customerPhone = sanitizePhone(body?.customerPhone);
  if (!customerPhone) {
    return jsonResponse({ error: "A valid 10-digit mobile number is required for payment receipt." }, 400);
  }

  const existingEnt = await fsGetDoc(env, `entitlements/${auth.uid}`);
  if (offer.billingCycle === "FOUNDER_YEAR1" && existingEnt?.founderUsed === true) {
    return jsonResponse({ error: "Founder Year 1 offer has already been used on this account." }, 409);
  }

  const randomHex = Array.from(crypto.getRandomValues(new Uint8Array(4)))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
  const orderId = `kb_${Date.now()}_${randomHex}`;
  const notifyUrl = `${url.origin}/webhook`;

  const cfPayload = {
    order_id: orderId,
    order_amount: offer.amountInr,
    order_currency: "INR",
    customer_details: {
      customer_id: auth.uid.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48),
      customer_phone: customerPhone,
      customer_email: auth.email || String(body?.customerEmail || "").trim() || undefined,
      customer_name: auth.name || String(body?.customerName || "").trim() || "Karobar User",
    },
    order_meta: {
      notify_url: notifyUrl,
    },
    order_note: `Karobar ${offer.planTier} ${offer.billingCycle}`,
    order_tags: {
      uid: auth.uid.slice(0, 120),
      planTier: offer.planTier,
      billingCycle: offer.billingCycle,
    },
  };

  const cfRes = await fetch(`${cashfreeBaseUrl(env)}/orders`, {
    method: "POST",
    headers: {
      ...cashfreeHeaders(env),
      "x-request-id": orderId,
    },
    body: JSON.stringify(cfPayload),
  });

  const cfText = await cfRes.text();
  let cfData = {};
  try {
    cfData = JSON.parse(cfText);
  } catch {
    cfData = {};
  }

  if (!cfRes.ok || !cfData.payment_session_id) {
    return jsonResponse(
      {
        error: cfData.message || `Cashfree Create Order failed (HTTP ${cfRes.status}).`,
        code: cfData.code || "cashfree_order_error",
      },
      502,
    );
  }

  await fsSetDoc(env, `paymentOrders/${orderId}`, {
    orderId,
    cfOrderId: String(cfData.cf_order_id || ""),
    uid: auth.uid,
    planTier: offer.planTier,
    billingCycle: offer.billingCycle,
    expectedAmountInr: offer.amountInr,
    durationDays: offer.durationDays,
    status: String(cfData.order_status || "ACTIVE"),
    fulfilled: false,
    cfPaymentId: "",
    createdAtMs: Date.now(),
  });

  return jsonResponse({
    orderId,
    paymentSessionId: cfData.payment_session_id,
    environment: String(env.CASHFREE_ENV || "SANDBOX").toUpperCase() === "PRODUCTION" ? "PRODUCTION" : "SANDBOX",
    amountInr: offer.amountInr,
    currency: "INR",
  });
}

async function handleVerifyOrder(request, env) {
  let auth;
  try {
    auth = await verifyFirebaseIdToken(request.headers.get("Authorization"), env.FIREBASE_PROJECT_ID);
  } catch (err) {
    return jsonResponse({ error: err.message || "Unauthorized" }, 401);
  }

  let body;
  try {
    body = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400);
  }

  const orderId = sanitizeOrderId(body?.orderId);
  if (!orderId) return jsonResponse({ error: "Invalid orderId" }, 400);

  const orderDoc = await fsGetDoc(env, `paymentOrders/${orderId}`);
  if (!orderDoc) return jsonResponse({ error: "Order not found" }, 404);
  if (orderDoc.uid !== auth.uid) return jsonResponse({ error: "Forbidden" }, 403);

  const cfOrder = await fetchCashfreeOrder(env, orderId);
  const status = String(cfOrder?.order_status || "ACTIVE").toUpperCase();
  if (status !== "PAID") {
    return jsonResponse({
      orderId,
      orderStatus: status,
      fulfilled: false,
      planTier: "",
      expiresAtMs: 0,
    });
  }

  const result = await fulfillPaidOrder(env, orderId, cfOrder);
  return jsonResponse({
    orderId,
    orderStatus: status,
    fulfilled: result.fulfilled,
    planTier: result.planTier || "",
    expiresAtMs: result.expiresAtMs || 0,
  });
}

async function handleWebhook(request, env) {
  const rawBody = await request.text();
  const signature = request.headers.get("x-webhook-signature") || "";
  const timestamp = request.headers.get("x-webhook-timestamp") || "";

  const isValid = await verifyWebhookSignature(
    timestamp,
    rawBody,
    signature,
    env.CASHFREE_SECRET_KEY,
  );
  if (!isValid) {
    return jsonResponse({ error: "Invalid signature" }, 400);
  }

  let payload;
  try {
    payload = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ error: "Malformed JSON" }, 400);
  }

  const type = String(payload?.type || "");
  const data = payload?.data || {};
  const orderId = sanitizeOrderId(data?.order?.order_id);
  const paymentStatus = String(data?.payment?.payment_status || "").toUpperCase();
  const cfPaymentId = String(data?.payment?.cf_payment_id || "");

  if (orderId) {
    if (type === "PAYMENT_SUCCESS_WEBHOOK") {
      if (paymentStatus === "SUCCESS") {
        // Always re-verify via GET /orders/{order_id} before unlocking entitlement.
        const cfOrder = await fetchCashfreeOrder(env, orderId);
        await fulfillPaidOrder(env, orderId, cfOrder, cfPaymentId);
      } else if (paymentStatus === "PENDING") {
        await fsUpdateFields(env, `paymentOrders/${orderId}`, {
          status: "PENDING",
          updatedAtMs: Date.now(),
        });
      }
    } else if (type === "PAYMENT_FAILED_WEBHOOK") {
      await fsUpdateFields(env, `paymentOrders/${orderId}`, {
        status: "FAILED",
        lastErrorCode: String(data?.error_details?.error_code || ""),
        lastErrorReason: String(data?.error_details?.error_reason || ""),
        updatedAtMs: Date.now(),
      });
    } else if (type === "PAYMENT_USER_DROPPED_WEBHOOK") {
      await fsUpdateFields(env, `paymentOrders/${orderId}`, {
        status: "USER_DROPPED",
        updatedAtMs: Date.now(),
      });
    }
  }

  return new Response("OK", { status: 200 });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "GET" && url.pathname === "/health") {
      return jsonResponse({
        ok: true,
        env: String(env.CASHFREE_ENV || "SANDBOX").toUpperCase(),
        apiVersion: env.CASHFREE_API_VERSION || "2026-01-01",
      });
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }

    if (!env.CASHFREE_APP_ID || !env.CASHFREE_SECRET_KEY) {
      return jsonResponse({ error: "Server payment credentials not configured." }, 500);
    }

    try {
      if (url.pathname === "/create-order") return await handleCreateOrder(request, env, url);
      if (url.pathname === "/verify-order") return await handleVerifyOrder(request, env);
      if (url.pathname === "/webhook") return await handleWebhook(request, env);
      return jsonResponse({ error: "Not found" }, 404);
    } catch (err) {
      return jsonResponse({ error: err?.message || "Internal server error" }, 500);
    }
  },
};
