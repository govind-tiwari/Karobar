# Karobar Cashfree Payment Gateway Worker

Zero-cost serverless backend (Cloudflare Workers free tier: 100k requests/day, no credit card needed) that handles:
- `POST /create-order` — verifies Firebase ID token, computes authoritative plan price server-side, checks Founder Offer eligibility, calls Cashfree `POST /pg/orders` (API version `2026-01-01`), sets canonical `notify_url` via `CANONICAL_ORIGIN` (default `https://karobarpay.whishpertales.store`), and records pending order in Firestore `/paymentOrders/{orderId}`.
- `POST /verify-order` — verifies Firebase ID token + order ownership, re-verifies payment status via Cashfree `GET /pg/orders/{orderId}`, and atomically/idempotently activates `/entitlements/{uid}` (returning `reason` on non-fulfilled states such as `amount_or_currency_mismatch` or `founder_already_used`).
- `POST /webhook` — validates `x-webhook-timestamp` skew (±10 min), verifies Cashfree `x-webhook-signature` (HMAC-SHA256 on raw body, constant-time compare), re-verifies `GET /pg/orders/{orderId}`, and atomically/idempotently activates `/entitlements/{uid}` without ever downgrading paid orders.

## Setup & Deploy (5 Minutes)

```bash
cd backend/cashfree-worker
npm install
npm test

# 1. Sign in to Cloudflare (free account)
npx wrangler login

# 2. Add secrets (NEVER commit these values)
npx wrangler secret put CASHFREE_APP_ID
npx wrangler secret put CASHFREE_SECRET_KEY
npx wrangler secret put FIREBASE_SERVICE_ACCOUNT_JSON

# 3. Deploy (starts in SANDBOX by default)
npx wrangler deploy
```

Copy the deployed origin (for example `https://karobarpay.whishpertales.store` or `https://karobar-cashfree-worker.<subdomain>.workers.dev`) into the Android repo's `.env` file (gitignored), and optionally set `CANONICAL_ORIGIN` in the worker/Vercel environment if using a custom domain:

```properties
CASHFREE_BACKEND_URL=https://karobarpay.whishpertales.store
CANONICAL_ORIGIN=https://karobarpay.whishpertales.store
```

**NEVER put `CASHFREE_SECRET_KEY` in the Android `.env` file.**

## API Version vs Webhook Version

- **Orders REST API (`x-api-version`)**: `2026-01-01` (configurable via `CASHFREE_API_VERSION`).
- **Cashfree Webhook Payload Version**: `2025-01-01` (selected in Cashfree Dashboard > Developers > Webhooks).

## Switching from Sandbox to Production

1. Complete Cashfree KYC and generate `PROD_` API keys (with 2FA).
2. Publish Karobar on Google Play (remember: Cashfree Integrity blocks sideloaded APKs in Production) and whitelist the official Play Store URL in Cashfree Dashboard > Developers > Whitelisting.
3. Update `CASHFREE_ENV = "PRODUCTION"` in `wrangler.toml`, set `CANONICAL_ORIGIN = "https://karobarpay.whishpertales.store"` (if not using the default), update `CASHFREE_APP_ID` / `CASHFREE_SECRET_KEY` secrets to `PROD_` keys, re-deploy.
4. Register `https://karobarpay.whishpertales.store/webhook` in Cashfree Production Dashboard > Developers > Webhooks (webhook version `2025-01-01`).
