require("dotenv").config();
const express = require("express");
const helmet = require("helmet");
const cors = require("cors");
const Stripe = require("stripe");

const stripeSecretKey = (process.env.STRIPE_SECRET_KEY || "").trim();
if (!stripeSecretKey) {
  console.warn("[TrustPOS Stripe] Warning: STRIPE_SECRET_KEY is not set.");
}
const stripe = stripeSecretKey ? new Stripe(stripeSecretKey) : null;

const app = express();
app.set("trust proxy", 1);
app.use(helmet());
app.use(cors());

// Server-enforced plan pricing in USD cents (never trust client-sent prices)
const PLANS = {
  monthly: { name: "Trust POS Monthly Plan (30 Days)", amountUsdCents: 1000, days: 30 },
  yearly: { name: "Trust POS Yearly Plan (365 Days)", amountUsdCents: 10000, days: 365 },
};

function resolvePublicBaseUrl(req) {
  const proto = req.headers["x-forwarded-proto"] || req.protocol || "https";
  const host = req.headers["x-forwarded-host"] || req.get("host") || "localhost:8080";
  return `${proto}://${host}`;
}

// Webhook endpoint (raw body required for Stripe signature verification)
app.post("/api/stripe/webhook", express.raw({ type: "application/json" }), (req, res) => {
  if (!stripe || !process.env.STRIPE_WEBHOOK_SECRET) {
    return res.status(503).json({ error: "Stripe webhook not configured" });
  }
  const sig = req.headers["stripe-signature"];
  try {
    const event = stripe.webhooks.constructEvent(req.body, sig, process.env.STRIPE_WEBHOOK_SECRET);
    if (event.type === "checkout.session.completed" || event.type === "payment_intent.succeeded") {
      const obj = event.data.object;
      console.log("[TrustPOS Stripe] Verified payment:", obj.id, obj.metadata || {});
    }
    return res.json({ received: true });
  } catch (err) {
    return res.status(400).send(`Webhook Error: ${err.message}`);
  }
});

app.use(express.json());

// 1. Hosted Stripe Checkout Session (VISA, Mastercard, 135+ global currencies)
app.post("/api/stripe/create-checkout-session", async (req, res) => {
  try {
    if (!stripe) return res.status(503).json({ error: "STRIPE_SECRET_KEY missing on server" });
    const planKey = req.body && PLANS[req.body.plan] ? req.body.plan : "monthly";
    const plan = PLANS[planKey];
    const deviceId = String((req.body && req.body.deviceId) || "").slice(0, 64);
    const origin = resolvePublicBaseUrl(req);
    const successBase = (process.env.CHECKOUT_SUCCESS_URL || `${origin}/payment-success`).trim();
    const cancelBase = (process.env.CHECKOUT_CANCEL_URL || `${origin}/payment-cancel`).trim();
    const sep = successBase.includes("?") ? "&" : "?";

    const session = await stripe.checkout.sessions.create({
      mode: "payment",
      payment_method_types: ["card"],
      line_items: [
        {
          price_data: {
            currency: "usd",
            product_data: { name: plan.name },
            unit_amount: plan.amountUsdCents,
          },
          quantity: 1,
        },
      ],
      client_reference_id: deviceId || undefined,
      metadata: { plan: planKey, deviceId, days: String(plan.days) },
      success_url: `${successBase}${sep}session_id={CHECKOUT_SESSION_ID}`,
      cancel_url: cancelBase,
    });

    return res.json({ checkoutUrl: session.url, sessionId: session.id });
  } catch (err) {
    return res.status(400).json({ error: err.message || "Checkout session creation failed" });
  }
});

// 2. Direct PaymentMethod Charge (receives tokenized pm_... from Stripe API; raw PAN/CVV never hits this server)
app.post("/api/stripe/charge-payment-method", async (req, res) => {
  try {
    if (!stripe) return res.status(503).json({ error: "STRIPE_SECRET_KEY missing on server" });
    const paymentMethodId = String((req.body && req.body.paymentMethodId) || "").trim();
    if (!/^pm_[A-Za-z0-9_]+$/.test(paymentMethodId)) {
      return res.status(400).json({ error: "Invalid Stripe paymentMethodId token" });
    }
    const planKey = req.body && PLANS[req.body.plan] ? req.body.plan : "monthly";
    const plan = PLANS[planKey];
    const deviceId = String((req.body && req.body.deviceId) || "").slice(0, 64);

    const paymentIntent = await stripe.paymentIntents.create({
      amount: plan.amountUsdCents,
      currency: "usd",
      payment_method: paymentMethodId,
      payment_method_types: ["card"],
      confirm: true,
      description: `${plan.name} · Device ${deviceId}`,
      metadata: { plan: planKey, deviceId, days: String(plan.days) },
    });

    if (paymentIntent.status === "succeeded") {
      return res.json({
        paid: true,
        status: paymentIntent.status,
        paymentIntentId: paymentIntent.id,
        plan: planKey,
        days: plan.days,
      });
    }

    const nextActionUrl =
      paymentIntent.next_action &&
      paymentIntent.next_action.redirect_to_url &&
      paymentIntent.next_action.redirect_to_url.url;

    return res.json({
      paid: false,
      status: paymentIntent.status,
      paymentIntentId: paymentIntent.id,
      nextActionUrl: nextActionUrl || null,
    });
  } catch (err) {
    return res.status(400).json({ error: err.message || "PaymentIntent charge failed" });
  }
});

// 3. Verify Checkout Session Status
app.get("/api/stripe/session-status", async (req, res) => {
  try {
    if (!stripe) return res.status(503).json({ error: "STRIPE_SECRET_KEY missing on server" });
    const sessionId = String(req.query.session_id || "").trim();
    if (!/^cs_[A-Za-z0-9_]+$/.test(sessionId)) {
      return res.status(400).json({ error: "Invalid session_id" });
    }
    const session = await stripe.checkout.sessions.retrieve(sessionId);
    return res.json({
      paid: session.payment_status === "paid",
      status: session.payment_status,
      plan: (session.metadata && session.metadata.plan) || "monthly",
      days: Number((session.metadata && session.metadata.days) || 30),
      deviceId: session.client_reference_id || "",
    });
  } catch (err) {
    return res.status(400).json({ error: err.message || "Session lookup failed" });
  }
});

// Built-in return pages so CHECKOUT_SUCCESS_URL / CHECKOUT_CANCEL_URL work automatically
app.get("/payment-success", (_req, res) => {
  res.type("html").send(`<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Trust POS Payment Approved</title></head><body style="font-family:system-ui,sans-serif;background:#f4f7f5;color:#111;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:16px"><div style="max-width:440px;background:#fff;padding:28px;border-radius:16px;box-shadow:0 8px 24px rgba(0,0,0,.08);text-align:center"><h2 style="color:#1b7448;margin-top:0">Payment Completed</h2><p>Your VISA / Mastercard transaction was processed securely via Stripe. You can now return to Trust POS.</p></div></body></html>`);
});

app.get("/payment-cancel", (_req, res) => {
  res.type("html").send(`<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Trust POS Payment Canceled</title></head><body style="font-family:system-ui,sans-serif;background:#f4f7f5;color:#111;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:16px"><div style="max-width:440px;background:#fff;padding:28px;border-radius:16px;box-shadow:0 8px 24px rgba(0,0,0,.08);text-align:center"><h2 style="color:#b45309;margin-top:0">Payment Canceled</h2><p>No charge was made. Return to Trust POS whenever you wish to retry.</p></div></body></html>`);
});

app.get("/", (_req, res) => {
  res.json({
    service: "Trust POS Certified Stripe Gateway",
    configured: Boolean(stripe),
    endpoints: [
      "POST /api/stripe/create-checkout-session",
      "POST /api/stripe/charge-payment-method",
      "GET /api/stripe/session-status",
      "POST /api/stripe/webhook",
      "GET /health",
    ],
  });
});

app.get("/health", (_req, res) => {
  res.json({ ok: true, gateway: "stripe", configured: Boolean(stripe) });
});

const port = Number(process.env.PORT || 8080);
app.listen(port, () => {
  console.log(`[TrustPOS Stripe] Gateway server listening on port ${port}`);
});
