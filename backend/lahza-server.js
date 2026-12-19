require("dotenv").config();
const crypto = require("crypto");
const fs = require("fs");
const path = require("path");
const express = require("express");
const helmet = require("helmet");
const cors = require("cors");

const LAHZA_API_BASE = "https://api.lahza.io";
const lahzaSecretKey = (process.env.LAHZA_SECRET_KEY || "").trim();
if (!lahzaSecretKey) {
  console.warn("[TrustPOS Lahza] Warning: LAHZA_SECRET_KEY is not set.");
}

const PUBLIC_DIR = path.join(__dirname, "public");
const WEB_APP_HTML = path.join(PUBLIC_DIR, "index.html");

const app = express();
app.set("trust proxy", 1);
app.use(helmet({
  contentSecurityPolicy: false,
  crossOriginEmbedderPolicy: false,
}));
app.use(cors());

// Server-enforced plan pricing in lowest currency unit (USD cents)
const PLANS = {
  monthly: { name: "Trust POS Monthly Plan (30 Days)", amountUsdCents: 1000, days: 30 },
  yearly: { name: "Trust POS Yearly Plan (365 Days)", amountUsdCents: 10000, days: 365 },
};

// In-memory store for recent reference metadata (use a DB in multi-instance production)
const txMetaByRef = new Map();

function resolvePublicBaseUrl(req) {
  const proto = req.headers["x-forwarded-proto"] || req.protocol || "https";
  const host = req.headers["x-forwarded-host"] || req.get("host") || "localhost:8080";
  return `${proto}://${host}`;
}

function getExpectedAmountMinor(planKey, currency) {
  const plan = PLANS[planKey] || PLANS.monthly;
  if (currency === "ILS") {
    const rate = Number(process.env.USD_TO_ILS_RATE || 3.65);
    return Math.round(plan.amountUsdCents * rate);
  }
  if (currency === "JOD") {
    const rate = Number(process.env.USD_TO_JOD_RATE || 0.709);
    // Lahza expects lowest unit; verify decimal scale in your Lahza dashboard if enabling JOD
    return Math.round(plan.amountUsdCents * rate);
  }
  return plan.amountUsdCents;
}

function safeHexEquals(a, b) {
  const bufA = Buffer.from(String(a || ""), "utf8");
  const bufB = Buffer.from(String(b || ""), "utf8");
  if (bufA.length === 0 || bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

// 1. Webhook endpoint (raw body required for x-lahza-signature HMAC-SHA256 verification)
app.post("/api/lahza/webhook", express.raw({ type: "application/json" }), (req, res) => {
  if (!lahzaSecretKey) {
    return res.status(503).json({ error: "LAHZA_SECRET_KEY not configured on server" });
  }
  const signature = req.headers["x-lahza-signature"];
  const computed = crypto.createHmac("sha256", lahzaSecretKey).update(req.body).digest("hex");

  if (!safeHexEquals(computed, signature)) {
    return res.status(400).send("Invalid Lahza webhook signature");
  }

  try {
    const event = JSON.parse(req.body.toString("utf8"));
    if (event && event.event === "charge.success" && event.data) {
      console.log("[TrustPOS Lahza] Verified webhook payment:", event.data.reference, event.data.metadata || {});
    }
    return res.sendStatus(200);
  } catch (err) {
    return res.status(400).send(`Webhook parse error: ${err.message}`);
  }
});

app.use(express.json());

// 2. Initialize hosted Lahza checkout session (VISA & Mastercard, USD / ILS / JOD)
app.post("/api/lahza/initialize", async (req, res) => {
  try {
    if (!lahzaSecretKey) {
      return res.status(503).json({ error: "LAHZA_SECRET_KEY missing on server" });
    }
    const planKey = req.body && PLANS[req.body.plan] ? req.body.plan : "monthly";
    const plan = PLANS[planKey];
    const requestedCur = String((req.body && req.body.currency) || "USD").trim().toUpperCase();
    const currency = ["USD", "ILS", "JOD"].includes(requestedCur) ? requestedCur : "USD";
    const deviceId = String((req.body && req.body.deviceId) || "POS-DEVICE").trim().slice(0, 64);
    const rawEmail = String((req.body && req.body.email) || "").trim();
    const email = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(rawEmail)
      ? rawEmail
      : (process.env.LAHZA_DEFAULT_EMAIL || "customer@trustpos.app");

    const amountMinor = getExpectedAmountMinor(planKey, currency);
    const reference = `TPOS-${planKey.toUpperCase()}-${Date.now()}-${crypto.randomBytes(4).toString("hex").toUpperCase()}`;
    const origin = resolvePublicBaseUrl(req);
    const callbackUrl = (process.env.CHECKOUT_SUCCESS_URL || `${origin}/payment-success`).trim();

    const lahzaResp = await fetch(`${LAHZA_API_BASE}/transaction/initialize`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${lahzaSecretKey}`,
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      body: JSON.stringify({
        email,
        amount: String(amountMinor),
        currency,
        reference,
        callback_url: callbackUrl,
        metadata: {
          plan: planKey,
          days: plan.days,
          deviceId,
          product: plan.name,
        },
      }),
    });

    const json = await lahzaResp.json().catch(() => null);
    if (!lahzaResp.ok || !json || !json.status || !json.data || !json.data.authorization_url) {
      const errMsg = (json && json.message) || `Lahza initialize failed (HTTP ${lahzaResp.status})`;
      return res.status(400).json({ error: errMsg });
    }

    txMetaByRef.set(json.data.reference || reference, {
      plan: planKey,
      days: plan.days,
      deviceId,
      currency,
      expectedAmount: amountMinor,
      createdAt: Date.now(),
    });

    return res.json({
      checkoutUrl: json.data.authorization_url,
      accessCode: json.data.access_code || "",
      reference: json.data.reference || reference,
      currency,
      amount: amountMinor,
    });
  } catch (err) {
    return res.status(500).json({ error: err.message || "Lahza initialization error" });
  }
});

// 3. Server-to-server verification of Lahza transaction reference
app.get("/api/lahza/verify/:reference", async (req, res) => {
  try {
    if (!lahzaSecretKey) {
      return res.status(503).json({ error: "LAHZA_SECRET_KEY missing on server" });
    }
    const reference = String(req.params.reference || "").trim();
    if (!/^[A-Za-z0-9_-]{4,120}$/.test(reference)) {
      return res.status(400).json({ error: "Invalid transaction reference" });
    }

    const lahzaResp = await fetch(`${LAHZA_API_BASE}/transaction/verify/${encodeURIComponent(reference)}`, {
      method: "GET",
      headers: {
        Authorization: `Bearer ${lahzaSecretKey}`,
        Accept: "application/json",
      },
    });

    const json = await lahzaResp.json().catch(() => null);
    if (!lahzaResp.ok || !json || !json.status || !json.data) {
      const errMsg = (json && json.message) || `Lahza verify failed (HTTP ${lahzaResp.status})`;
      return res.status(400).json({ error: errMsg });
    }

    const tx = json.data;
    const txStatus = String(tx.status || "").toLowerCase();
    const meta = (tx.metadata && typeof tx.metadata === "object" ? tx.metadata : {}) || {};
    const cached = txMetaByRef.get(reference) || {};
    const planKey = PLANS[meta.plan] ? meta.plan : (PLANS[cached.plan] ? cached.plan : "monthly");
    const plan = PLANS[planKey];
    const txCurrency = String(tx.currency || cached.currency || "USD").toUpperCase();
    const expectedAmount = cached.expectedAmount || getExpectedAmountMinor(planKey, txCurrency);
    const paidAmount = Number(tx.amount || 0);
    const amountOk = paidAmount >= expectedAmount;

    return res.json({
      paid: txStatus === "success" && amountOk,
      status: txStatus,
      reference: tx.reference || reference,
      amount: paidAmount,
      currency: txCurrency,
      plan: planKey,
      days: Number(meta.days || cached.days || plan.days),
      deviceId: String(meta.deviceId || cached.deviceId || ""),
    });
  } catch (err) {
    return res.status(500).json({ error: err.message || "Lahza verification error" });
  }
});

// Built-in return pages so callback_url works immediately after deployment
app.get("/payment-success", (req, res) => {
  const ref = String(req.query.reference || req.query.trxref || "").replace(/[^A-Za-z0-9_-]/g, "");
  res.type("html").send(`<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Trust POS Payment Received</title></head><body style="font-family:system-ui,sans-serif;background:#f4f7f5;color:#111;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:16px"><div style="max-width:440px;background:#fff;padding:28px;border-radius:16px;box-shadow:0 8px 24px rgba(0,0,0,.08);text-align:center"><h2 style="color:#1b7448;margin-top:0">Payment Received</h2><p>Your VISA / Mastercard transaction was submitted via Lahza (Bank of Palestine).</p>${ref ? `<p style="font-family:monospace;background:#eef5f1;padding:8px;border-radius:8px">Ref: ${ref}</p>` : ""}<p>Return to <b>Trust POS</b> and tap <b>Verify &amp; Activate</b> to unlock your subscription immediately.</p></div></body></html>`);
});

app.get("/payment-cancel", (_req, res) => {
  res.type("html").send(`<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Trust POS Payment Canceled</title></head><body style="font-family:system-ui,sans-serif;background:#f4f7f5;color:#111;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:16px"><div style="max-width:440px;background:#fff;padding:28px;border-radius:16px;box-shadow:0 8px 24px rgba(0,0,0,.08);text-align:center"><h2 style="color:#b45309;margin-top:0">Payment Canceled</h2><p>No charge was completed. Return to Trust POS whenever you wish to retry.</p></div></body></html>`);
});

app.use(express.static(PUBLIC_DIR));

function sendStatusJson(_req, res) {
  return res.json({
    service: "Trust POS Lahza Payment Gateway (Bank of Palestine)",
    configured: Boolean(lahzaSecretKey),
    webAppUrl: "/",
    endpoints: [
      "GET /",
      "GET /app",
      "GET /status",
      "POST /api/lahza/initialize",
      "GET /api/lahza/verify/:reference",
      "POST /api/lahza/webhook",
      "GET /health",
    ],
  });
}

function sendWebApp(req, res) {
  if (fs.existsSync(WEB_APP_HTML)) {
    return res.sendFile(WEB_APP_HTML);
  }
  return sendStatusJson(req, res);
}

app.get("/app", sendWebApp);
app.get("/pos", sendWebApp);
app.get("/status", sendStatusJson);

app.get("/", (req, res) => {
  if (req.accepts("html") && fs.existsSync(WEB_APP_HTML)) {
    return res.sendFile(WEB_APP_HTML);
  }
  return sendStatusJson(req, res);
});

app.get("/health", (_req, res) => {
  res.json({ ok: true, gateway: "lahza", configured: Boolean(lahzaSecretKey) });
});

const port = Number(process.env.PORT || 8080);
app.listen(port, () => {
  console.log(`[TrustPOS Lahza] Gateway server listening on port ${port}`);
});
