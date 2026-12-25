/**
 * Karobar Cashfree Payment Gateway Worker (Cloudflare Workers, zero runtime deps).
 *
 * Endpoints:
 *   POST /create-order  (Auth: Firebase ID token) -> creates server-priced Cashfree PG order
 *   POST /verify-order  (Auth: Firebase ID token) -> re-verifies order status via Cashfree API and fulfills
 *   POST /start-trial   (Auth: Firebase ID token) -> atomically starts one-time 14-day free trial
 *   POST /delete-account (Auth: Firebase ID token) -> deletes server-side account data for the token's uid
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
const DEFAULT_CANONICAL_ORIGIN = "https://karobarpay.whishpertales.store";
const WEBHOOK_MAX_SKEW_MS = 10 * 60 * 1000;

let cachedJwks = { keys: [], expiresAtMs: 0 };
let cachedSaToken = { token: "", expiresAtMs: 0 };

function resolveCanonicalOrigin(env) {
  const raw = String(env.CANONICAL_ORIGIN || DEFAULT_CANONICAL_ORIGIN).trim().replace(/\/+$/, "");
  try {
    const parsed = new URL(raw);
    if (parsed.protocol === "https:" && parsed.hostname) {
      return parsed.origin;
    }
  } catch {
    // Fall back to safe hardcoded production origin
  }
  return DEFAULT_CANONICAL_ORIGIN;
}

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
  const incomingOrderId = String(order?.orderId || "");
  if (incomingOrderId && existing?.lastOrderId && String(existing.lastOrderId) === incomingOrderId) {
    return {
      planTier: String(existing.planTier || order.planTier || "FREE").toUpperCase(),
      billingCycle: String(existing.billingCycle || order.billingCycle || "ANNUAL").toUpperCase(),
      expiresAtMs: Number(existing.expiresAtMs || 0),
      trialUsed: Boolean(existing.trialUsed),
      trialEndsAtMs: Number(existing.trialEndsAtMs || 0),
      founderUsed: Boolean(existing.founderUsed),
      referralBonusDays: Number(existing.referralBonusDays || 0),
      referralCount: Number(existing.referralCount || 0),
      lastPaymentUtr: String(cfPaymentId || existing.lastPaymentUtr || ""),
      lastOrderId: incomingOrderId,
      billingEnforcementEnabled:
        typeof existing.billingEnforcementEnabled === "boolean"
          ? existing.billingEnforcementEnabled
          : true,
      updatedAtMs: Number(existing.updatedAtMs || nowMs),
    };
  }

  const prevTier = String(existing?.planTier || "FREE").toUpperCase();
  const prevExpiresAt = Number(existing?.expiresAtMs || 0);
  const prevActive = prevTier !== "FREE" && prevExpiresAt > nowMs;

  const newTierRank = TIER_RANK[order.planTier] ?? 0;
  const prevTierRank = TIER_RANK[prevTier] ?? 0;
  const keepingHigherTier = prevActive && prevTierRank > newTierRank;
  const effectiveTier = keepingHigherTier ? prevTier : order.planTier;
  const effectiveCycle = keepingHigherTier
    ? String(existing?.billingCycle || order.billingCycle)
    : order.billingCycle;

  const baseMs = prevActive ? prevExpiresAt : nowMs;
  const expiresAtMs = baseMs + order.durationDays * DAY_MS;
  const founderUsed = Boolean(existing?.founderUsed) || order.billingCycle === "FOUNDER_YEAR1";

  return {
    planTier: effectiveTier,
    billingCycle: effectiveCycle,
    expiresAtMs,
    trialUsed: Boolean(existing?.trialUsed),
    trialEndsAtMs: Number(existing?.trialEndsAtMs || 0),
    founderUsed,
    referralBonusDays: Number(existing?.referralBonusDays || 0),
    referralCount: Number(existing?.referralCount || 0),
    lastPaymentUtr: String(cfPaymentId || existing?.lastPaymentUtr || ""),
    lastOrderId: incomingOrderId,
    billingEnforcementEnabled: true,
    updatedAtMs: nowMs,
  };
}

export function computeNextTrialEntitlement(existing, nowMs = Date.now(), trialDays = 14) {
  if (existing?.trialUsed === true) {
    return { alreadyUsed: true, nextEntitlement: null };
  }
  return {
    alreadyUsed: false,
    nextEntitlement: {
      ...(existing && typeof existing === "object" ? existing : {}),
      planTier: existing?.planTier || "FREE",
      billingCycle: existing?.billingCycle || "ANNUAL",
      expiresAtMs: Number(existing?.expiresAtMs || 0),
      trialUsed: true,
      trialEndsAtMs: nowMs + trialDays * DAY_MS,
      founderUsed: Boolean(existing?.founderUsed),
      referralBonusDays: Number(existing?.referralBonusDays || 0),
      referralCount: Number(existing?.referralCount || 0),
      lastPaymentUtr: String(existing?.lastPaymentUtr || ""),
      billingEnforcementEnabled: true,
      updatedAtMs: nowMs,
    },
  };
}

export function normalizeReferralCode(raw) {
  const clean = String(raw ?? "").trim().toUpperCase();
  if (!/^[A-Z0-9-]{4,24}$/.test(clean)) return "";
  return clean;
}

export function computeReferralBonusEntitlement(
  existing,
  bonusDays = 30,
  nowMs = Date.now(),
  maxYearlyReferrals = 12,
) {
  const prevCount = Number(existing?.referralCount || 0);
  const prevBonusDays = Number(existing?.referralBonusDays || 0);
  if (prevCount >= maxYearlyReferrals) {
    return { capped: true, nextEntitlement: null };
  }

  const prevTier = String(existing?.planTier || "FREE").toUpperCase();
  const prevExpiresAt = Number(existing?.expiresAtMs || 0);
  const prevActive = prevTier !== "FREE" && prevExpiresAt > nowMs;
  const prevTierRank = TIER_RANK[prevTier] ?? 0;
  const plusRank = TIER_RANK.PLUS;
  const effectiveTier = prevActive && prevTierRank > plusRank ? prevTier : "PLUS";
  const baseMs = Math.max(prevExpiresAt, nowMs);
  const expiresAtMs = baseMs + bonusDays * DAY_MS;

  return {
    capped: false,
    nextEntitlement: {
      ...(existing && typeof existing === "object" ? existing : {}),
      planTier: effectiveTier,
      billingCycle: existing?.billingCycle || "MONTHLY",
      expiresAtMs,
      trialUsed: Boolean(existing?.trialUsed),
      trialEndsAtMs: Number(existing?.trialEndsAtMs || 0),
      founderUsed: Boolean(existing?.founderUsed),
      referralBonusDays: prevBonusDays + bonusDays,
      referralCount: prevCount + 1,
      lastPaymentUtr: String(existing?.lastPaymentUtr || ""),
      billingEnforcementEnabled: true,
      updatedAtMs: nowMs,
    },
  };
}

export function buildVerifyOrderResponse(orderId, orderStatus, result) {
  return {
    orderId,
    orderStatus,
    fulfilled: Boolean(result?.fulfilled),
    planTier: result?.planTier || "",
    expiresAtMs: Number(result?.expiresAtMs || 0),
    reason: String(result?.reason || ""),
  };
}

export function isWebhookTimestampFresh(timestamp, nowMs = Date.now(), maxSkewMs = WEBHOOK_MAX_SKEW_MS) {
  const raw = String(timestamp ?? "").trim();
  if (!/^\d+$/.test(raw)) return false;
  const num = Number(raw);
  if (!Number.isFinite(num) || num <= 0) return false;
  // Cashfree sends ms epoch (13 digits) or seconds epoch (10 digits).
  const tsMs = num < 1e11 ? num * 1000 : num;
  return Math.abs(nowMs - tsMs) <= maxSkewMs;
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

function sanitizeEmail(raw) {
  const clean = String(raw || "").trim();
  if (!clean || clean.length > 254) return "";
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(clean)) return "";
  return clean;
}

async function getGoogleJwks(forceRefresh = false) {
  const now = Date.now();
  if (!forceRefresh && cachedJwks.keys.length > 0 && now < cachedJwks.expiresAtMs) {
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
  if (payload.nbf !== undefined && (typeof payload.nbf !== "number" || payload.nbf > nowSec + 60)) {
    throw new Error("Token not yet valid.");
  }

  let jwks = await getGoogleJwks(false);
  let jwk = jwks.find((k) => k.kid === header.kid);
  if (!jwk) {
    jwks = await getGoogleJwks(true);
    jwk = jwks.find((k) => k.kid === header.kid);
  }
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
      scope: "https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/firebase.messaging",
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
  if (val === null || val === undefined) return { nullValue: null };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    return Number.isInteger(val) ? { integerValue: String(val) } : { doubleValue: val };
  }
  return { stringValue: String(val) };
}

function fromFsFields(fields = {}) {
  const out = {};
  for (const [k, v] of Object.entries(fields)) {
    if ("stringValue" in v) out[k] = v.stringValue;
    else if ("integerValue" in v) out[k] = Number(v.integerValue);
    else if ("doubleValue" in v) out[k] = Number(v.doubleValue);
    else if ("booleanValue" in v) out[k] = Boolean(v.booleanValue);
    else if ("nullValue" in v) out[k] = null;
  }
  return out;
}

function fromFsValue(v) {
  if (!v || typeof v !== "object") return null;
  if ("stringValue" in v) return v.stringValue;
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return Number(v.doubleValue);
  if ("booleanValue" in v) return Boolean(v.booleanValue);
  if ("nullValue" in v) return null;
  if ("timestampValue" in v) return v.timestampValue;
  if ("arrayValue" in v) return (v.arrayValue.values || []).map(fromFsValue);
  if ("mapValue" in v) return fromFsFields(v.mapValue.fields || {});
  return null;
}

function fsDocName(env, path) {
  const projectId = env.FIREBASE_PROJECT_ID;
  const dbId = env.FIREBASE_DATABASE_ID || "(default)";
  return `projects/${projectId}/databases/${dbId}/documents/${path}`;
}

async function fsGetDocWithMeta(env, path) {
  const token = await getFirestoreAccessToken(env);
  const res = await fetch(`${firestoreDocsBase(env)}/${path}`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`Firestore GET ${path} failed (HTTP ${res.status}).`);
  const doc = await res.json();
  return {
    data: fromFsFields(doc.fields),
    updateTime: doc.updateTime || "",
  };
}

async function fsGetDoc(env, path) {
  const meta = await fsGetDocWithMeta(env, path);
  return meta ? meta.data : null;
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

async function fsUpdateFields(env, path, obj, updateTime = null) {
  const token = await getFirestoreAccessToken(env);
  const fields = {};
  const maskParams = new URLSearchParams();
  for (const [k, v] of Object.entries(obj)) {
    fields[k] = toFsValue(v);
    maskParams.append("updateMask.fieldPaths", k);
  }
  if (updateTime) {
    maskParams.append("currentDocument.updateTime", updateTime);
  }
  const res = await fetch(`${firestoreDocsBase(env)}/${path}?${maskParams.toString()}`, {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ fields }),
  });
  if (!res.ok) {
    const err = new Error(`Firestore update ${path} failed (HTTP ${res.status}).`);
    err.status = res.status;
    throw err;
  }
}

async function fsCommitWrites(env, writes) {
  const token = await getFirestoreAccessToken(env);
  const res = await fetch(`${firestoreDocsBase(env)}:commit`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ writes }),
  });
  if (!res.ok) {
    const err = new Error(`Firestore commit failed (HTTP ${res.status}).`);
    err.status = res.status;
    throw err;
  }
  return res.json();
}

// --- Account deletion helpers (Firestore REST, service-account auth) ---

// Safety cap for one deletion request. The app deletes owned businesses
// client-side first, so the server safety net normally sees far fewer docs.
// Exceeding the cap aborts before anything is deleted; the request is
// idempotent and can be retried after in-app business deletion.
const DELETE_ACCOUNT_MAX_DOCS = 20_000;
const DELETE_ACCOUNT_BATCH_SIZE = 400; // Firestore commit limit is 500 writes.

function encodeFsPath(path) {
  return String(path).split("/").map(encodeURIComponent).join("/");
}

function fsPathFromDocName(env, docName) {
  const prefix = fsDocName(env, "");
  return String(docName || "").startsWith(prefix) ? String(docName).slice(prefix.length) : "";
}

async function fsListCollectionIds(env, docPath) {
  const token = await getFirestoreAccessToken(env);
  const ids = [];
  let pageToken = "";
  do {
    const body = { pageSize: 100 };
    if (pageToken) body.pageToken = pageToken;
    const res = await fetch(`${firestoreDocsBase(env)}/${encodeFsPath(docPath)}:listCollectionIds`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify(body),
    });
    if (!res.ok) {
      const err = new Error(`Firestore listCollectionIds failed (HTTP ${res.status}).`);
      err.status = res.status;
      throw err;
    }
    const json = await res.json();
    if (Array.isArray(json?.collectionIds)) ids.push(...json.collectionIds);
    pageToken = String(json?.nextPageToken || "");
  } while (pageToken);
  return ids;
}

async function fsListDocNames(env, collectionPath) {
  const token = await getFirestoreAccessToken(env);
  const names = [];
  let pageToken = "";
  do {
    const params = new URLSearchParams({ pageSize: "100", showMissing: "true" });
    if (pageToken) params.set("pageToken", pageToken);
    const res = await fetch(
      `${firestoreDocsBase(env)}/${encodeFsPath(collectionPath)}?${params.toString()}`,
      { headers: { Authorization: `Bearer ${token}` } },
    );
    if (!res.ok) {
      const err = new Error(`Firestore list documents failed (HTTP ${res.status}).`);
      err.status = res.status;
      throw err;
    }
    const json = await res.json();
    const docs = Array.isArray(json?.documents) ? json.documents : [];
    for (const doc of docs) {
      if (doc?.name) names.push(String(doc.name));
    }
    pageToken = String(json?.nextPageToken || "");
  } while (pageToken);
  return names;
}

// Equality query on one string field, e.g. paymentOrders where uid == <uid>.
// With allDescendants this is a collection-group query (staffGrants).
async function fsQueryDocNames(env, { collectionId, fieldPath, value, allDescendants = false }) {
  const token = await getFirestoreAccessToken(env);
  const names = [];
  const pageSize = 500;
  for (let offset = 0; ; offset += pageSize) {
    const res = await fetch(`${firestoreDocsBase(env)}:runQuery`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        structuredQuery: {
          from: [{ collectionId, allDescendants }],
          where: {
            fieldFilter: {
              field: { fieldPath },
              op: "EQUAL",
              value: { stringValue: value },
            },
          },
          limit: pageSize,
          offset,
        },
      }),
    });
    if (!res.ok) {
      const err = new Error(`Firestore query ${collectionId} failed (HTTP ${res.status}).`);
      err.status = res.status;
      throw err;
    }
    const rows = await res.json();
    const entries = Array.isArray(rows) ? rows : [];
    for (const row of entries) {
      if (row?.document?.name) names.push(String(row.document.name));
    }
    if (entries.length < pageSize) break;
  }
  return names;
}

// Collects every document under users/{uid}. Per firestore.rules the tree is
// users/{uid} -> {businesses,fcmTokens,notifications,joinedBusinesses} and
// businesses/{businessId} -> {parties,items,invoices,...,meta,staffGrants};
// documents below business subcollections have no further subcollections.
// Subcollections are still discovered via listCollectionIds (not hardcoded),
// so unknown collections under the user or a business are included, and
// meta/planBadge docs are counted separately.
async function collectUserTreeDocNames(env, uid, add) {
  add(fsDocName(env, `users/${uid}`), "userDocuments");
  const collectionIds = await fsListCollectionIds(env, `users/${uid}`);
  for (const collectionId of collectionIds) {
    const docNames = await fsListDocNames(env, `users/${uid}/${collectionId}`);
    for (const docName of docNames) {
      add(docName, "userDocuments");
      if (collectionId !== "businesses") continue;
      const businessPath = fsPathFromDocName(env, docName);
      if (!businessPath) continue;
      const subCollectionIds = await fsListCollectionIds(env, businessPath);
      for (const subCollectionId of subCollectionIds) {
        const subDocNames = await fsListDocNames(env, `${businessPath}/${subCollectionId}`);
        for (const subDocName of subDocNames) {
          const isPlanBadge =
            subCollectionId === "meta" && subDocName.endsWith("/meta/planBadge");
          add(subDocName, isPlanBadge ? "planBadges" : "userDocuments");
        }
      }
    }
  }
}

async function handleDeleteAccount(request, env) {
  let auth;
  try {
    auth = await verifyFirebaseIdToken(request.headers.get("Authorization"), env.FIREBASE_PROJECT_ID);
  } catch (err) {
    return jsonResponse({ ok: false, error: err.message || "Unauthorized" }, 401);
  }

  // The account to delete is always the verified token's uid. Any request
  // body is ignored, so a caller can never nominate another user's uid.
  const uid = String(auth.uid || "");
  if (!uid || uid.length > 128 || uid.includes("/")) {
    return jsonResponse({ ok: false, error: "Invalid token subject." }, 401);
  }

  const docCategories = new Map(); // full Firestore doc name -> count category
  const add = (docName, category) => {
    if (!docName || docCategories.has(docName)) return;
    if (docCategories.size >= DELETE_ACCOUNT_MAX_DOCS) {
      const err = new Error("Too many documents for one deletion request.");
      err.code = "too_many_documents";
      throw err;
    }
    docCategories.set(docName, category);
  };
  const warnings = [];
  let deletedDocuments = 0;

  try {
    // Core deletions: clients cannot delete these (firestore.rules blocks
    // entitlements/meta; paymentOrders is server-only). Any failure here
    // aborts before deletion starts, so the app must not delete the
    // Firebase Auth user unless this endpoint returns ok:true.
    if (await fsGetDoc(env, `entitlements/${uid}`)) {
      add(fsDocName(env, `entitlements/${uid}`), "entitlements");
    }
    if (await fsGetDoc(env, `referralAttributions/${uid}`)) {
      add(fsDocName(env, `referralAttributions/${uid}`), "referralAttributions");
    }
    for (const docName of await fsQueryDocNames(env, {
      collectionId: "paymentOrders",
      fieldPath: "uid",
      value: uid,
    })) {
      add(docName, "paymentOrders");
    }
    // Safety net: anything left under users/{uid} (profile, businesses and
    // their subcollections incl. meta/planBadge, fcmTokens, notifications,
    // joinedBusinesses), whether or not the app already deleted it.
    await collectUserTreeDocNames(env, uid, add);

    // Best-effort cleanups outside users/{uid}. Failures (e.g. a missing
    // collection-group index for staffGrants) are reported as warnings and
    // do not block account deletion; leftover docs reference a deleted uid.
    const optionalCleanups = [
      {
        warning: "business_invites_cleanup_failed",
        run: () =>
          fsQueryDocNames(env, {
            collectionId: "businessInvites",
            fieldPath: "ownerUid",
            value: uid,
          }),
        category: "businessInvites",
      },
      {
        warning: "referral_codes_cleanup_failed",
        run: () =>
          fsQueryDocNames(env, {
            collectionId: "referralCodes",
            fieldPath: "ownerUid",
            value: uid,
          }),
        category: "referralCodes",
      },
      {
        warning: "staff_grants_cleanup_failed",
        // Remove this user as staff from other owners' businesses. Only
        // grant docs whose own id is this uid are deleted.
        run: async () => {
          const names = await fsQueryDocNames(env, {
            collectionId: "staffGrants",
            fieldPath: "staffUid",
            value: uid,
            allDescendants: true,
          });
          return names.filter((name) => name.endsWith(`/staffGrants/${uid}`));
        },
        category: "staffGrants",
      },
    ];
    for (const cleanup of optionalCleanups) {
      try {
        for (const docName of await cleanup.run()) add(docName, cleanup.category);
      } catch (err) {
        if (err?.code === "too_many_documents") throw err;
        warnings.push(cleanup.warning);
      }
    }

    const docNames = [...docCategories.keys()];
    for (let i = 0; i < docNames.length; i += DELETE_ACCOUNT_BATCH_SIZE) {
      const batch = docNames.slice(i, i + DELETE_ACCOUNT_BATCH_SIZE);
      await fsCommitWrites(
        env,
        batch.map((name) => ({ delete: name })),
      );
      deletedDocuments += batch.length;
    }

    const deleted = {
      total: docNames.length,
      entitlements: 0,
      paymentOrders: 0,
      planBadges: 0,
      userDocuments: 0,
      businessInvites: 0,
      referralCodes: 0,
      referralAttributions: 0,
      staffGrants: 0,
    };
    for (const category of docCategories.values()) {
      if (category in deleted) deleted[category] += 1;
    }
    return jsonResponse({ ok: true, deleted, warnings });
  } catch (err) {
    // Never log the token or document paths. Deletion is idempotent:
    // already-deleted docs are simply absent on retry.
    if (err?.code === "too_many_documents") {
      return jsonResponse(
        {
          ok: false,
          error:
            "This account has too many cloud documents for one deletion request. Delete businesses in the app first, then retry account deletion.",
          deletedDocuments,
        },
        413,
      );
    }
    return jsonResponse(
      {
        ok: false,
        error: "Account deletion failed on the server. Please retry.",
        deletedDocuments,
      },
      500,
    );
  }
}

async function fsListCollection(env, collectionPath) {
  const token = await getFirestoreAccessToken(env);
  const res = await fetch(`${firestoreDocsBase(env)}/${collectionPath}?pageSize=100`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!res.ok) return [];
  const json = await res.json();
  const docs = Array.isArray(json?.documents) ? json.documents : [];
  return docs.map((d) => {
    const id = String(d.name || "").split("/").pop() || "";
    const out = {};
    for (const [k, v] of Object.entries(d.fields || {})) {
      out[k] = fromFsValue(v);
    }
    return { id, data: out };
  });
}

async function syncOwnerPlanBadges(env, ownerUid, planTier) {
  if (!ownerUid) return;
  const safeTier = ["BUSINESS", "PLUS", "FREE"].includes(String(planTier || "").toUpperCase())
    ? String(planTier).toUpperCase()
    : "FREE";
  try {
    const businesses = await fsListCollection(env, `users/${ownerUid}/businesses`);
    if (!businesses.length) return;
    const nowMs = Date.now();
    const writes = businesses.map((b) =>
      buildMaskedUpdateWrite(env, `users/${ownerUid}/businesses/${b.id}/meta/planBadge`, {
        planTier: safeTier,
        updatedAtMs: nowMs,
      }),
    );
    await fsCommitWrites(env, writes);
  } catch {
    // Best-effort badge mirror; never block billing/referral fulfillment.
  }
}

async function sendUserNotification(env, targetUid, { title, body, route = "dashboard", type = "SYSTEM" }) {
  if (!targetUid || !title || !body) return { sent: 0 };
  const nowMs = Date.now();
  const safeTitle = String(title).slice(0, 120);
  const safeBody = String(body).slice(0, 320);
  const safeRoute = String(route || "dashboard").slice(0, 64);
  const safeType = String(type || "SYSTEM").slice(0, 40);

  // 1. Save to owner-only in-app notifications inbox
  try {
    const notifId = `n_${nowMs}_${Math.random().toString(36).slice(2, 8)}`;
    await fsCommitWrites(env, [
      buildMaskedUpdateWrite(env, `users/${targetUid}/notifications/${notifId}`, {
        id: notifId,
        title: safeTitle,
        body: safeBody,
        route: safeRoute,
        type: safeType,
        read: false,
        createdAtMs: nowMs,
      }),
    ]);
  } catch {
    // Best-effort inbox write
  }

  // 2. Deliver push notification via FCM HTTP v1 to all registered devices
  let sent = 0;
  try {
    const tokenDocs = await fsListCollection(env, `users/${targetUid}/fcmTokens`);
    const tokens = tokenDocs.map((d) => String(d.data?.token || "")).filter((t) => t.length >= 10);
    if (!tokens.length) return { sent: 0 };

    const accessToken = await getFirestoreAccessToken(env);
    const fcmUrl = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(env.FIREBASE_PROJECT_ID)}/messages:send`;
    for (const fcmToken of tokens) {
      try {
        const res = await fetch(fcmUrl, {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: {
              token: fcmToken,
              notification: { title: safeTitle, body: safeBody },
              data: {
                title: safeTitle,
                body: safeBody,
                route: safeRoute,
                type: safeType,
              },
              android: { priority: "HIGH" },
            },
          }),
        });
        if (res.ok) sent += 1;
      } catch {
        // Skip invalid/unreachable token without failing other devices
      }
    }
  } catch {
    // Best-effort FCM send
  }
  return { sent };
}

async function handleSendEventNotification(request, env) {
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

  const ownerUid = String(body?.ownerUid || "").trim();
  const businessId = String(body?.businessId || "").trim();
  const target = String(body?.target || "OWNER").trim();
  const title = String(body?.title || "").trim().slice(0, 120);
  const message = String(body?.body || "").trim().slice(0, 320);
  const route = String(body?.route || "dashboard").trim().slice(0, 64);
  const type = String(body?.type || "TEAM_EVENT").trim().slice(0, 40);

  if (!ownerUid || !businessId || !title || !message) {
    return jsonResponse({ error: "ownerUid, businessId, title, and body are required." }, 400);
  }

  // Authorize caller: must be the business owner or an active staff member of this business.
  const isOwner = auth.uid === ownerUid;
  if (!isOwner) {
    const grant = await fsGetDoc(env, `users/${ownerUid}/businesses/${businessId}/staffGrants/${auth.uid}`);
    if (!grant || grant.active !== true) {
      return jsonResponse({ error: "Forbidden: not a member of this business." }, 403);
    }
  }

  const targetUids = new Set();
  if (target === "OWNER") {
    if (ownerUid !== auth.uid) targetUids.add(ownerUid);
  } else if (target === "ALL_STAFF") {
    const grants = await fsListCollection(env, `users/${ownerUid}/businesses/${businessId}/staffGrants`);
    for (const g of grants) {
      if (g.data?.active === true && g.id && g.id !== auth.uid) {
        targetUids.add(g.id);
      }
    }
  } else {
    // Specific staff UID: verify active grant before sending
    const grant = await fsGetDoc(env, `users/${ownerUid}/businesses/${businessId}/staffGrants/${target}`);
    if (grant && grant.active === true && target !== auth.uid) {
      targetUids.add(target);
    }
  }

  let totalSent = 0;
  for (const uid of targetUids) {
    const r = await sendUserNotification(env, uid, { title, body: message, route, type });
    totalSent += r.sent;
  }

  return jsonResponse({ ok: true, recipients: targetUids.size, sent: totalSent });
}

function buildMaskedUpdateWrite(env, path, obj, currentDocument) {
  const fields = {};
  const fieldPaths = [];
  for (const [k, v] of Object.entries(obj)) {
    fields[k] = toFsValue(v);
    fieldPaths.push(k);
  }
  const write = {
    update: {
      name: fsDocName(env, path),
      fields,
    },
    updateMask: { fieldPaths },
  };
  if (currentDocument) write.currentDocument = currentDocument;
  return write;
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
  const orderStatus = String(cfOrder?.order_status || "").toUpperCase();
  const orderCurrency = String(cfOrder?.order_currency || "").toUpperCase();
  const paidAmount = Number(cfOrder?.order_amount);

  let cfPaymentId = cfPaymentIdHint;
  if (orderStatus === "PAID" && !cfPaymentId) {
    const payments = await fetchCashfreePayments(env, orderId);
    const success = payments.find((p) => String(p.payment_status || "").toUpperCase() === "SUCCESS");
    cfPaymentId = String(success?.cf_payment_id || "");
  }

  for (let attempt = 0; attempt < 2; attempt++) {
    const orderMeta = await fsGetDocWithMeta(env, `paymentOrders/${orderId}`);
    if (!orderMeta) {
      return { fulfilled: false, reason: "order_not_found" };
    }
    const orderDoc = orderMeta.data;
    if (orderDoc.fulfilled === true) {
      const ent = await fsGetDoc(env, `entitlements/${orderDoc.uid}`);
      return {
        fulfilled: true,
        alreadyFulfilled: true,
        planTier: ent?.planTier || orderDoc.planTier,
        expiresAtMs: ent?.expiresAtMs || 0,
      };
    }

    const expectedAmount = Number(orderDoc.expectedAmountInr);
    if (orderStatus !== "PAID") {
      return { fulfilled: false, reason: `order_status_${orderStatus || "UNKNOWN"}` };
    }
    if (orderCurrency !== "INR" || !Number.isFinite(paidAmount) || Math.abs(paidAmount - expectedAmount) > 0.01) {
      try {
        await fsUpdateFields(
          env,
          `paymentOrders/${orderId}`,
          {
            status: "AMOUNT_MISMATCH",
            updatedAtMs: Date.now(),
          },
          orderMeta.updateTime || null,
        );
      } catch (err) {
        if (err?.status === 400 || err?.status === 409 || err?.status === 412) {
          continue;
        }
        throw err;
      }
      return { fulfilled: false, reason: "amount_or_currency_mismatch" };
    }

    const existingEntMeta = await fsGetDocWithMeta(env, `entitlements/${orderDoc.uid}`);
    const existingEnt = existingEntMeta?.data || null;

    if (
      orderDoc.billingCycle === "FOUNDER_YEAR1" &&
      existingEnt?.founderUsed === true &&
      String(existingEnt?.lastOrderId || "") !== orderId
    ) {
      try {
        await fsUpdateFields(
          env,
          `paymentOrders/${orderId}`,
          {
            status: "FOUNDER_ALREADY_USED",
            needsManualReview: true,
            cfPaymentId,
            updatedAtMs: Date.now(),
          },
          orderMeta.updateTime || null,
        );
      } catch (err) {
        if (err?.status === 400 || err?.status === 409 || err?.status === 412) {
          continue;
        }
        throw err;
      }
      return { fulfilled: false, reason: "founder_already_used" };
    }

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

    const nowMs = Date.now();
    const writes = [
      buildMaskedUpdateWrite(
        env,
        `entitlements/${orderDoc.uid}`,
        nextEnt,
        existingEntMeta?.updateTime ? { updateTime: existingEntMeta.updateTime } : { exists: false },
      ),
      buildMaskedUpdateWrite(
        env,
        `paymentOrders/${orderId}`,
        {
          status: "PAID",
          fulfilled: true,
          cfPaymentId,
          fulfilledAtMs: nowMs,
          updatedAtMs: nowMs,
        },
        orderMeta.updateTime ? { updateTime: orderMeta.updateTime } : { exists: true },
      ),
    ];

    try {
      await fsCommitWrites(env, writes);
      await syncOwnerPlanBadges(env, orderDoc.uid, nextEnt.planTier);
      await sendUserNotification(env, orderDoc.uid, {
        title: `Karobar ${nextEnt.planTier} Activated!`,
        body: `Your ${nextEnt.planTier} subscription is now live. Enjoy all unlocked features.`,
        route: "settings",
        type: "BILLING_ACTIVATED",
      });
      return {
        fulfilled: true,
        alreadyFulfilled: false,
        planTier: nextEnt.planTier,
        expiresAtMs: nextEnt.expiresAtMs,
      };
    } catch (err) {
      if (err?.status === 400 || err?.status === 409 || err?.status === 412) {
        const recheck = await fsGetDoc(env, `paymentOrders/${orderId}`);
        if (recheck?.fulfilled === true) {
          const ent = await fsGetDoc(env, `entitlements/${orderDoc.uid}`);
          return {
            fulfilled: true,
            alreadyFulfilled: true,
            planTier: ent?.planTier || orderDoc.planTier,
            expiresAtMs: ent?.expiresAtMs || 0,
          };
        }
        continue;
      }
      throw err;
    }
  }

  const finalOrder = await fsGetDoc(env, `paymentOrders/${orderId}`);
  if (finalOrder?.fulfilled === true) {
    const ent = await fsGetDoc(env, `entitlements/${finalOrder.uid}`);
    return {
      fulfilled: true,
      alreadyFulfilled: true,
      planTier: ent?.planTier || finalOrder.planTier,
      expiresAtMs: ent?.expiresAtMs || 0,
    };
  }
  return { fulfilled: false, reason: "concurrent_update_conflict" };
}

async function handleCreateOrder(request, env) {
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
  const notifyUrl = `${resolveCanonicalOrigin(env)}/webhook`;
  const validEmail = sanitizeEmail(auth.email) || sanitizeEmail(body?.customerEmail);

  // Record initial CREATING order before calling Cashfree so no unfulfillable orphan order can occur.
  await fsSetDoc(env, `paymentOrders/${orderId}`, {
    orderId,
    cfOrderId: "",
    uid: auth.uid,
    planTier: offer.planTier,
    billingCycle: offer.billingCycle,
    expectedAmountInr: offer.amountInr,
    durationDays: offer.durationDays,
    status: "CREATING",
    fulfilled: false,
    cfPaymentId: "",
    createdAtMs: Date.now(),
  });

  const customerDetails = {
    customer_id: auth.uid.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48),
    customer_phone: customerPhone,
    customer_name: auth.name || String(body?.customerName || "").trim() || "Karobar User",
  };
  if (validEmail) customerDetails.customer_email = validEmail;

  const cfPayload = {
    order_id: orderId,
    order_amount: offer.amountInr,
    order_currency: "INR",
    customer_details: customerDetails,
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

  let cfRes;
  try {
    cfRes = await fetch(`${cashfreeBaseUrl(env)}/orders`, {
      method: "POST",
      headers: {
        ...cashfreeHeaders(env),
        "x-request-id": orderId,
      },
      body: JSON.stringify(cfPayload),
    });
  } catch (err) {
    await fsUpdateFields(env, `paymentOrders/${orderId}`, {
      status: "CREATE_FAILED",
      updatedAtMs: Date.now(),
    }).catch(() => {});
    throw err;
  }

  const cfText = await cfRes.text();
  let cfData = {};
  try {
    cfData = JSON.parse(cfText);
  } catch {
    cfData = {};
  }

  if (!cfRes.ok || !cfData.payment_session_id) {
    await fsUpdateFields(env, `paymentOrders/${orderId}`, {
      status: "CREATE_FAILED",
      updatedAtMs: Date.now(),
    }).catch(() => {});
    return jsonResponse(
      {
        error: cfData.message || `Cashfree Create Order failed (HTTP ${cfRes.status}).`,
        code: cfData.code || "cashfree_order_error",
      },
      502,
    );
  }

  await fsUpdateFields(env, `paymentOrders/${orderId}`, {
    cfOrderId: String(cfData.cf_order_id || ""),
    status: String(cfData.order_status || "ACTIVE"),
    updatedAtMs: Date.now(),
  });

  return jsonResponse({
    orderId,
    paymentSessionId: cfData.payment_session_id,
    environment: String(env.CASHFREE_ENV || "SANDBOX").toUpperCase() === "PRODUCTION" ? "PRODUCTION" : "SANDBOX",
    amountInr: offer.amountInr,
    currency: "INR",
  });
}

async function handleStartTrial(request, env) {
  let auth;
  try {
    auth = await verifyFirebaseIdToken(request.headers.get("Authorization"), env.FIREBASE_PROJECT_ID);
  } catch (err) {
    return jsonResponse({ error: err.message || "Unauthorized" }, 401);
  }

  for (let attempt = 0; attempt < 2; attempt++) {
    const existingEntMeta = await fsGetDocWithMeta(env, `entitlements/${auth.uid}`);
    const existingEnt = existingEntMeta?.data || null;
    const { alreadyUsed, nextEntitlement } = computeNextTrialEntitlement(existingEnt, Date.now(), 14);
    if (alreadyUsed) {
      return jsonResponse(
        {
          error: "14-day free trial has already been used on this account.",
          alreadyUsed: true,
          trialUsed: true,
          trialEndsAtMs: Number(existingEnt?.trialEndsAtMs || 0),
        },
        409,
      );
    }

    const write = buildMaskedUpdateWrite(
      env,
      `entitlements/${auth.uid}`,
      nextEntitlement,
      existingEntMeta?.updateTime ? { updateTime: existingEntMeta.updateTime } : { exists: false },
    );

    try {
      await fsCommitWrites(env, [write]);
      return jsonResponse({
        started: true,
        alreadyUsed: false,
        trialUsed: true,
        trialEndsAtMs: nextEntitlement.trialEndsAtMs,
      });
    } catch (err) {
      if (err?.status === 400 || err?.status === 409 || err?.status === 412) {
        continue;
      }
      throw err;
    }
  }

  const finalEnt = await fsGetDoc(env, `entitlements/${auth.uid}`);
  if (finalEnt?.trialUsed === true) {
    return jsonResponse(
      {
        error: "14-day free trial has already been used on this account.",
        alreadyUsed: true,
        trialUsed: true,
        trialEndsAtMs: Number(finalEnt.trialEndsAtMs || 0),
      },
      409,
    );
  }
  return jsonResponse(
    {
      error: "Could not start trial due to concurrent update. Please try again.",
      alreadyUsed: false,
      trialUsed: false,
      trialEndsAtMs: 0,
    },
    409,
  );
}

async function handleRegisterReferral(request, env) {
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

  const myCode = normalizeReferralCode(body?.myCode);
  if (!myCode) {
    return jsonResponse({ error: "Invalid referral code." }, 400);
  }

  const nowMs = Date.now();
  const existingCode = await fsGetDoc(env, `referralCodes/${myCode}`);
  if (existingCode) {
    if (existingCode.ownerUid !== auth.uid) {
      return jsonResponse({ error: "This referral code is already claimed by another account." }, 409);
    }
  } else {
    try {
      await fsCommitWrites(env, [
        buildMaskedUpdateWrite(
          env,
          `referralCodes/${myCode}`,
          { code: myCode, ownerUid: auth.uid, createdAtMs: nowMs },
          { exists: false },
        ),
      ]);
    } catch (err) {
      if (err?.status === 400 || err?.status === 409 || err?.status === 412) {
        const recheck = await fsGetDoc(env, `referralCodes/${myCode}`);
        if (!recheck || recheck.ownerUid !== auth.uid) {
          return jsonResponse({ error: "This referral code is already claimed by another account." }, 409);
        }
      } else {
        throw err;
      }
    }
  }

  const rawReferredBy = body?.referredByCode;
  if (rawReferredBy !== undefined && rawReferredBy !== null && String(rawReferredBy).trim() !== "") {
    const referredByCode = normalizeReferralCode(rawReferredBy);
    if (!referredByCode) {
      return jsonResponse({ error: "Invalid referredByCode." }, 400);
    }

    const refCodeDoc = await fsGetDoc(env, `referralCodes/${referredByCode}`);
    if (!refCodeDoc) {
      return jsonResponse({ error: "Referral code not found." }, 404);
    }

    if (refCodeDoc.ownerUid === auth.uid) {
      return jsonResponse(
        { error: "You cannot use your own referral code.", reason: "self_referral" },
        400,
      );
    }

    const existingAttr = await fsGetDoc(env, `referralAttributions/${auth.uid}`);
    if (existingAttr) {
      return jsonResponse(
        {
          error: "A referral code has already been applied to this account.",
          reason: "already_attributed",
        },
        409,
      );
    }

    try {
      await fsCommitWrites(env, [
        buildMaskedUpdateWrite(
          env,
          `referralAttributions/${auth.uid}`,
          {
            refereeUid: auth.uid,
            referrerUid: refCodeDoc.ownerUid,
            referralCode: referredByCode,
            qualified: false,
            rewarded: false,
            createdAtMs: nowMs,
          },
          { exists: false },
        ),
      ]);
    } catch (err) {
      if (err?.status === 400 || err?.status === 409 || err?.status === 412) {
        return jsonResponse(
          {
            error: "A referral code has already been applied to this account.",
            reason: "already_attributed",
          },
          409,
        );
      }
      throw err;
    }

    await sendUserNotification(env, refCodeDoc.ownerUid, {
      title: "New Referral Joined!",
      body: "A business joined using your referral code. You'll both get +30 days free after their 3rd bill!",
      route: "settings",
      type: "REFERRAL_JOINED",
    });
    return jsonResponse({ registered: true, referrerCode: referredByCode });
  }

  return jsonResponse({ registered: true, myCode });
}

async function handleClaimReferralReward(request, env) {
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

  const billCount = Number(body?.billCount);
  if (!Number.isFinite(billCount) || billCount < 3) {
    return jsonResponse({ rewarded: false, reason: "needs_more_bills" });
  }

  const bonusDays = 30;
  for (let attempt = 0; attempt < 2; attempt++) {
    const attrMeta = await fsGetDocWithMeta(env, `referralAttributions/${auth.uid}`);
    if (!attrMeta) {
      return jsonResponse({ rewarded: false, reason: "no_attribution" });
    }
    const attr = attrMeta.data;
    if (attr.rewarded === true) {
      return jsonResponse({ rewarded: true, alreadyRewarded: true });
    }
    if (!attr.referrerUid || attr.referrerUid === auth.uid) {
      return jsonResponse({ rewarded: false, reason: "invalid_attribution" });
    }

    const nowMs = Date.now();
    const [refereeEntMeta, referrerEntMeta] = await Promise.all([
      fsGetDocWithMeta(env, `entitlements/${auth.uid}`),
      fsGetDocWithMeta(env, `entitlements/${attr.referrerUid}`),
    ]);

    const refereeBonus = computeReferralBonusEntitlement(
      refereeEntMeta?.data || null,
      bonusDays,
      nowMs,
      Number.POSITIVE_INFINITY,
    );
    const referrerBonus = computeReferralBonusEntitlement(
      referrerEntMeta?.data || null,
      bonusDays,
      nowMs,
      12,
    );

    const writes = [
      buildMaskedUpdateWrite(
        env,
        `referralAttributions/${auth.uid}`,
        {
          qualified: true,
          rewarded: true,
          rewardedAtMs: nowMs,
        },
        attrMeta.updateTime ? { updateTime: attrMeta.updateTime } : { exists: true },
      ),
      buildMaskedUpdateWrite(
        env,
        `entitlements/${auth.uid}`,
        refereeBonus.nextEntitlement,
        refereeEntMeta?.updateTime ? { updateTime: refereeEntMeta.updateTime } : { exists: false },
      ),
    ];

    if (!referrerBonus.capped && referrerBonus.nextEntitlement) {
      writes.push(
        buildMaskedUpdateWrite(
          env,
          `entitlements/${attr.referrerUid}`,
          referrerBonus.nextEntitlement,
          referrerEntMeta?.updateTime ? { updateTime: referrerEntMeta.updateTime } : { exists: false },
        ),
      );
    }

    try {
      await fsCommitWrites(env, writes);
      await syncOwnerPlanBadges(env, auth.uid, refereeBonus.nextEntitlement.planTier);
      await sendUserNotification(env, auth.uid, {
        title: `+${bonusDays} Days Free Unlocked!`,
        body: `Your referral reward is active. Your ${refereeBonus.nextEntitlement.planTier} plan has been extended by ${bonusDays} days.`,
        route: "settings",
        type: "REFERRAL_REWARD",
      });
      if (!referrerBonus.capped && referrerBonus.nextEntitlement) {
        await syncOwnerPlanBadges(env, attr.referrerUid, referrerBonus.nextEntitlement.planTier);
        await sendUserNotification(env, attr.referrerUid, {
          title: `Referral Reward Earned (+${bonusDays} Days)!`,
          body: `Your referred business created 3 bills. ${bonusDays} free days have been added to your account.`,
          route: "settings",
          type: "REFERRAL_REWARD",
        });
      }
      return jsonResponse({
        rewarded: true,
        alreadyRewarded: false,
        bonusDays,
        refereeExpiresAtMs: refereeBonus.nextEntitlement.expiresAtMs,
      });
    } catch (err) {
      if (err?.status === 400 || err?.status === 409 || err?.status === 412) {
        const recheck = await fsGetDoc(env, `referralAttributions/${auth.uid}`);
        if (recheck?.rewarded === true) {
          return jsonResponse({ rewarded: true, alreadyRewarded: true });
        }
        continue;
      }
      throw err;
    }
  }

  return jsonResponse({ error: "Could not claim referral reward due to concurrent update." }, 409);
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
    return jsonResponse(
      buildVerifyOrderResponse(orderId, status, {
        fulfilled: false,
        reason: `order_status_${status || "UNKNOWN"}`,
      }),
    );
  }

  const result = await fulfillPaidOrder(env, orderId, cfOrder);
  return jsonResponse(buildVerifyOrderResponse(orderId, status, result));
}

async function handleWebhook(request, env) {
  const rawBody = await request.text();
  const signature = request.headers.get("x-webhook-signature") || "";
  const timestamp = request.headers.get("x-webhook-timestamp") || "";

  if (!isWebhookTimestampFresh(timestamp)) {
    return jsonResponse({ error: "Stale or invalid webhook timestamp" }, 400);
  }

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
    if (type === "PAYMENT_SUCCESS_WEBHOOK" && paymentStatus === "SUCCESS") {
      // Always re-verify via GET /orders/{order_id} before unlocking entitlement.
      const cfOrder = await fetchCashfreeOrder(env, orderId);
      await fulfillPaidOrder(env, orderId, cfOrder, cfPaymentId);
    } else if (
      (type === "PAYMENT_SUCCESS_WEBHOOK" && paymentStatus === "PENDING") ||
      type === "PAYMENT_FAILED_WEBHOOK" ||
      type === "PAYMENT_USER_DROPPED_WEBHOOK"
    ) {
      const orderMeta = await fsGetDocWithMeta(env, `paymentOrders/${orderId}`);
      const alreadyPaid =
        orderMeta &&
        (orderMeta.data.fulfilled === true ||
          String(orderMeta.data.status || "").toUpperCase() === "PAID");
      if (orderMeta && !alreadyPaid) {
        const update =
          type === "PAYMENT_FAILED_WEBHOOK"
            ? {
                status: "FAILED",
                lastErrorCode: String(data?.error_details?.error_code || ""),
                lastErrorReason: String(data?.error_details?.error_reason || ""),
                updatedAtMs: Date.now(),
              }
            : type === "PAYMENT_USER_DROPPED_WEBHOOK"
              ? {
                  status: "USER_DROPPED",
                  updatedAtMs: Date.now(),
                }
              : {
                  status: "PENDING",
                  updatedAtMs: Date.now(),
                };
        try {
          await fsUpdateFields(env, `paymentOrders/${orderId}`, update, orderMeta.updateTime || null);
          if (type === "PAYMENT_FAILED_WEBHOOK" && orderMeta.data.uid) {
            await sendUserNotification(env, orderMeta.data.uid, {
              title: "Payment Failed",
              body: "Your subscription payment could not be completed. Tap to retry.",
              route: "pricing",
              type: "PAYMENT_FAILED",
            });
          }
        } catch (err) {
          // Concurrent fulfillment likely updated the order; never downgrade it.
          if (err?.status !== 400 && err?.status !== 409 && err?.status !== 412) {
            throw err;
          }
        }
      }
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

    if (!env.FIREBASE_PROJECT_ID || !env.FIREBASE_SERVICE_ACCOUNT_JSON) {
      return jsonResponse({ error: "Server Firebase credentials not configured." }, 500);
    }

    try {
      if (url.pathname === "/start-trial") return await handleStartTrial(request, env);
      if (url.pathname === "/register-referral") return await handleRegisterReferral(request, env);
      if (url.pathname === "/claim-referral-reward") return await handleClaimReferralReward(request, env);
      if (url.pathname === "/send-event-notification") return await handleSendEventNotification(request, env);
      if (url.pathname === "/delete-account") return await handleDeleteAccount(request, env);

      if (!env.CASHFREE_APP_ID || !env.CASHFREE_SECRET_KEY) {
        return jsonResponse({ error: "Server payment or Firebase credentials not configured." }, 500);
      }

      if (url.pathname === "/create-order") return await handleCreateOrder(request, env);
      if (url.pathname === "/verify-order") return await handleVerifyOrder(request, env);
      if (url.pathname === "/webhook") return await handleWebhook(request, env);
      return jsonResponse({ error: "Not found" }, 404);
    } catch (err) {
      return jsonResponse({ error: err?.message || "Internal server error" }, 500);
    }
  },
};
