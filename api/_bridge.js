import worker from "../backend/cashfree-worker/src/index.js";

const DEFAULT_CANONICAL_ORIGIN = "https://karobarpay.whishpertales.store";

function resolveCanonicalOrigin() {
  const raw = String(process.env.CANONICAL_ORIGIN || DEFAULT_CANONICAL_ORIGIN).trim().replace(/\/+$/, "");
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

async function readRawBody(req) {
  const chunks = [];
  for await (const chunk of req) {
    chunks.push(typeof chunk === "string" ? Buffer.from(chunk) : chunk);
  }
  return Buffer.concat(chunks);
}

/**
 * Bridges Vercel Node.js (req, res) to the shared Web-standard Cashfree handler
 * while preserving the exact raw request body for HMAC-SHA256 webhook verification.
 */
export async function forwardToWorker(req, res, pathname) {
  const url = `${resolveCanonicalOrigin()}${pathname}`;

  const headers = new Headers();
  for (const [key, value] of Object.entries(req.headers)) {
    if (value == null) continue;
    if (Array.isArray(value)) headers.set(key, value.join(", "));
    else headers.set(key, String(value));
  }

  let body;
  if (req.method !== "GET" && req.method !== "HEAD") {
    const raw = await readRawBody(req);
    body = raw.length > 0 ? raw : undefined;
  }

  const webReq = new Request(url, {
    method: req.method,
    headers,
    body,
  });

  const webRes = await worker.fetch(webReq, process.env);
  res.statusCode = webRes.status;
  webRes.headers.forEach((value, key) => {
    res.setHeader(key, value);
  });
  const text = await webRes.text();
  res.end(text);
}
