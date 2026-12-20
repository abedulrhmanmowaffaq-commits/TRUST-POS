package com.example.util

import android.net.Uri
import com.example.BuildConfig
import com.example.model.PlanType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class GatewayProvider {
    LAHZA,
    STRIPE,
    NONE
}

sealed class CheckoutLaunchResult {
    data class OpenUrl(val url: String, val reference: String? = null) : CheckoutLaunchResult()
    data object NotConfigured : CheckoutLaunchResult()
    data class Error(val message: String) : CheckoutLaunchResult()
}

sealed class GatewayVerifyResult {
    data class Paid(val reference: String, val planKey: String, val days: Long) : GatewayVerifyResult()
    data class Pending(val status: String) : GatewayVerifyResult()
    data object NotConfigured : GatewayVerifyResult()
    data class Error(val message: String) : GatewayVerifyResult()
}

sealed class StripeChargeResult {
    data class Succeeded(val paymentIntentId: String) : StripeChargeResult()
    data class Requires3ds(val nextActionUrl: String) : StripeChargeResult()
    data object NotConfigured : StripeChargeResult()
    data class Error(val message: String) : StripeChargeResult()
}

object PaymentGatewayClient {
    private const val STRIPE_PAYMENT_METHODS_URL = "https://api.stripe.com/v1/payment_methods"
    private const val DEFAULT_PAYMENT_BACKEND_URL = "https://trust-pos.onrender.com"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private fun isPlaceholder(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        val upper = trimmed.uppercase()
        return "MY_" in upper || "YOUR_" in upper || "PLACEHOLDER" in upper
    }

    fun isValidPublishableKey(raw: String = BuildConfig.STRIPE_PUBLISHABLE_KEY): Boolean {
        val trimmed = raw.trim()
        if (isPlaceholder(trimmed)) return false
        return (trimmed.startsWith("pk_live_") || trimmed.startsWith("pk_test_")) && trimmed.length >= 20
    }

    fun isValidHttpsUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (isPlaceholder(trimmed)) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }

    private fun effectiveBackendUrl(): String {
        val configured = BuildConfig.PAYMENT_BACKEND_URL.trim().trimEnd('/')
        return if (isValidHttpsUrl(configured)) configured else DEFAULT_PAYMENT_BACKEND_URL
    }

    fun isBackendConfigured(): Boolean = isValidHttpsUrl(effectiveBackendUrl())

    private fun isOwnBackendUrl(raw: String): Boolean {
        val candidateHost = runCatching { Uri.parse(raw.trim()).host?.lowercase() }.getOrNull().orEmpty()
        if (candidateHost.isEmpty()) return false
        val backendHost = runCatching { Uri.parse(effectiveBackendUrl()).host?.lowercase() }.getOrNull().orEmpty()
        return candidateHost == backendHost || candidateHost == "trust-pos.onrender.com"
    }

    fun isLahzaLinkConfigured(plan: PlanType): Boolean {
        val link = lahzaLinkForPlan(plan)
        return isValidHttpsUrl(link) && !isOwnBackendUrl(link)
    }

    fun isLahzaConfigured(plan: PlanType): Boolean =
        isBackendConfigured() || isLahzaLinkConfigured(plan)

    fun isPaymentLinkConfigured(plan: PlanType): Boolean {
        val link = stripeLinkForPlan(plan)
        return isValidHttpsUrl(link) && !isOwnBackendUrl(link)
    }

    fun isDirectCardGatewayConfigured(): Boolean = isValidPublishableKey() && isBackendConfigured()

    fun isOptionalStripeConfigured(plan: PlanType): Boolean =
        isDirectCardGatewayConfigured() || isPaymentLinkConfigured(plan)

    fun isConfiguredForPlan(plan: PlanType): Boolean =
        isLahzaConfigured(plan) || isOptionalStripeConfigured(plan)

    fun activeProvider(plan: PlanType): GatewayProvider = when {
        isLahzaConfigured(plan) -> GatewayProvider.LAHZA
        isOptionalStripeConfigured(plan) -> GatewayProvider.STRIPE
        else -> GatewayProvider.NONE
    }

    private fun lahzaLinkForPlan(plan: PlanType): String = when (plan) {
        PlanType.MONTHLY -> BuildConfig.LAHZA_MONTHLY_LINK.trim()
        PlanType.YEARLY -> BuildConfig.LAHZA_YEARLY_LINK.trim()
    }

    private fun stripeLinkForPlan(plan: PlanType): String = when (plan) {
        PlanType.MONTHLY -> BuildConfig.STRIPE_MONTHLY_LINK.trim()
        PlanType.YEARLY -> BuildConfig.STRIPE_YEARLY_LINK.trim()
    }

    private fun resolveBackendEndpoint(endpointPath: String): String {
        val base = effectiveBackendUrl()
        val cleanBase = base
            .removeSuffix("/api/lahza/initialize")
            .removeSuffix("/api/stripe/create-checkout-session")
            .removeSuffix("/api/stripe/charge-payment-method")
            .trimEnd('/')
        return "$cleanBase$endpointPath"
    }

    suspend fun createCheckoutSession(
        plan: PlanType,
        currencyCode: String,
        deviceId: String,
        email: String = ""
    ): CheckoutLaunchResult {
        if (isBackendConfigured()) {
            val endpoint = resolveBackendEndpoint("/api/lahza/initialize")
            return withContext(Dispatchers.IO) {
                runCatching {
                    val payload = JSONObject().apply {
                        put("plan", plan.key)
                        put("currency", currencyCode.uppercase())
                        put("deviceId", deviceId)
                        if (email.isNotBlank()) put("email", email.trim())
                    }
                    val req = Request.Builder()
                        .url(endpoint)
                        .post(payload.toString().toRequestBody(JSON_MEDIA))
                        .header("Accept", "application/json")
                        .build()

                    httpClient.newCall(req).execute().use { resp ->
                        val rawBody = resp.body?.string().orEmpty()
                        val json = runCatching { JSONObject(rawBody) }.getOrNull()
                        if (!resp.isSuccessful) {
                            val errMsg = json?.optString("error").orEmpty().ifBlank { "Lahza Gateway HTTP ${resp.code}" }
                            return@runCatching CheckoutLaunchResult.Error(errMsg)
                        }
                        val url = json?.optString("checkoutUrl").orEmpty().ifBlank { json?.optString("authorization_url").orEmpty() }
                        val reference = json?.optString("reference").orEmpty().ifBlank { null }
                        if (!isValidHttpsUrl(url)) {
                            return@runCatching CheckoutLaunchResult.Error("Invalid checkout URL returned by Lahza server")
                        }
                        CheckoutLaunchResult.OpenUrl(url, reference)
                    }
                }.getOrElse { ex ->
                    CheckoutLaunchResult.Error(ex.message ?: "Lahza gateway connection failed")
                }
            }
        }

        val directLahzaLink = lahzaLinkForPlan(plan)
        if (isValidHttpsUrl(directLahzaLink) && !isOwnBackendUrl(directLahzaLink)) {
            val ref = "TPOS-${plan.key.uppercase()}-$deviceId"
            val uri = Uri.parse(directLahzaLink).buildUpon()
                .appendQueryParameter("reference", ref)
                .build()
            return CheckoutLaunchResult.OpenUrl(uri.toString(), null)
        }

        return createOptionalStripeCheckoutSession(plan, currencyCode, deviceId)
    }

    suspend fun verifyLahzaTransaction(reference: String): GatewayVerifyResult {
        val cleanRef = reference.trim()
        if (cleanRef.isEmpty()) return GatewayVerifyResult.Error("Missing Lahza transaction reference")
        if (!isBackendConfigured()) return GatewayVerifyResult.NotConfigured

        val endpoint = resolveBackendEndpoint("/api/lahza/verify/${Uri.encode(cleanRef)}")
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val rawBody = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(rawBody) }.getOrNull()
                    if (!resp.isSuccessful) {
                        val errMsg = json?.optString("error").orEmpty().ifBlank { "Verify HTTP ${resp.code}" }
                        return@runCatching GatewayVerifyResult.Error(errMsg)
                    }
                    val paid = json?.optBoolean("paid", false) == true
                    val status = json?.optString("status").orEmpty().ifBlank { "pending" }
                    if (paid) {
                        GatewayVerifyResult.Paid(
                            reference = json?.optString("reference").orEmpty().ifBlank { cleanRef },
                            planKey = json?.optString("plan").orEmpty().ifBlank { "monthly" },
                            days = json?.optLong("days", 30L) ?: 30L
                        )
                    } else {
                        GatewayVerifyResult.Pending(status)
                    }
                }
            }.getOrElse { ex ->
                GatewayVerifyResult.Error(ex.message ?: "Failed to verify Lahza transaction")
            }
        }
    }

    suspend fun createOptionalStripeCheckoutSession(
        plan: PlanType,
        currencyCode: String,
        deviceId: String
    ): CheckoutLaunchResult {
        val directLink = stripeLinkForPlan(plan)
        if (isValidHttpsUrl(directLink)) {
            val uri = Uri.parse(directLink).buildUpon()
                .appendQueryParameter("client_reference_id", deviceId)
                .build()
            return CheckoutLaunchResult.OpenUrl(uri.toString(), null)
        }

        if (!isBackendConfigured()) {
            return CheckoutLaunchResult.NotConfigured
        }

        val endpoint = resolveBackendEndpoint("/api/stripe/create-checkout-session")
        return withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("plan", plan.key)
                    put("amountUsd", plan.priceUsd.toInt())
                    put("currency", currencyCode.lowercase())
                    put("deviceId", deviceId)
                    put("paymentMethod", "card")
                }
                val req = Request.Builder()
                    .url(endpoint)
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val rawBody = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(rawBody) }.getOrNull()
                    if (!resp.isSuccessful) {
                        val errMsg = json?.optString("error").orEmpty().ifBlank { "Gateway HTTP ${resp.code}" }
                        return@runCatching CheckoutLaunchResult.Error(errMsg)
                    }
                    val url = json?.optString("checkoutUrl").orEmpty().ifBlank { json?.optString("url").orEmpty() }
                    val sessionId = json?.optString("sessionId").orEmpty().ifBlank { null }
                    if (!isValidHttpsUrl(url)) {
                        return@runCatching CheckoutLaunchResult.Error("Invalid checkout URL returned by Stripe server")
                    }
                    CheckoutLaunchResult.OpenUrl(url, sessionId)
                }
            }.getOrElse { ex ->
                CheckoutLaunchResult.Error(ex.message ?: "Stripe gateway connection failed")
            }
        }
    }

    suspend fun verifyStripeSession(sessionId: String): GatewayVerifyResult {
        val cleanId = sessionId.trim()
        if (cleanId.isEmpty()) return GatewayVerifyResult.Error("Missing Stripe session ID")
        if (!isBackendConfigured()) return GatewayVerifyResult.NotConfigured

        val endpoint = "${resolveBackendEndpoint("/api/stripe/session-status")}?session_id=${Uri.encode(cleanId)}"
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(endpoint)
                    .get()
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val rawBody = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(rawBody) }.getOrNull()
                    if (!resp.isSuccessful) {
                        val errMsg = json?.optString("error").orEmpty().ifBlank { "Verify HTTP ${resp.code}" }
                        return@runCatching GatewayVerifyResult.Error(errMsg)
                    }
                    val paid = json?.optBoolean("paid", false) == true
                    val status = json?.optString("status").orEmpty().ifBlank { "unpaid" }
                    if (paid) {
                        GatewayVerifyResult.Paid(
                            reference = json?.optString("sessionId").orEmpty().ifBlank { cleanId },
                            planKey = json?.optString("plan").orEmpty().ifBlank { "monthly" },
                            days = json?.optLong("days", 30L) ?: 30L
                        )
                    } else {
                        GatewayVerifyResult.Pending(status)
                    }
                }
            }.getOrElse { ex ->
                GatewayVerifyResult.Error(ex.message ?: "Failed to verify Stripe session")
            }
        }
    }

    suspend fun tokenizeAndChargeWithStripe(
        cardHolderName: String,
        cardNumberDigits: String,
        expiryDigitsMmYy: String,
        cvvDigits: String,
        plan: PlanType,
        currencyCode: String,
        deviceId: String
    ): StripeChargeResult {
        if (!isDirectCardGatewayConfigured()) {
            return StripeChargeResult.NotConfigured
        }
        val publishableKey = BuildConfig.STRIPE_PUBLISHABLE_KEY.trim()
        val expMonth = expiryDigitsMmYy.take(2)
        val expYear = "20${expiryDigitsMmYy.drop(2).take(2)}"
        val chargeEndpoint = resolveBackendEndpoint("/api/stripe/charge-payment-method")

        return withContext(Dispatchers.IO) {
            runCatching {
                val stripeForm = FormBody.Builder()
                    .add("type", "card")
                    .add("card[number]", cardNumberDigits)
                    .add("card[exp_month]", expMonth)
                    .add("card[exp_year]", expYear)
                    .add("card[cvc]", cvvDigits)
                    .add("billing_details[name]", cardHolderName.trim())
                    .build()

                val stripeReq = Request.Builder()
                    .url(STRIPE_PAYMENT_METHODS_URL)
                    .post(stripeForm)
                    .header("Authorization", "Bearer $publishableKey")
                    .header("Accept", "application/json")
                    .build()

                val paymentMethodId = httpClient.newCall(stripeReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(raw) }.getOrNull()
                    if (!resp.isSuccessful) {
                        val stripeErr = json?.optJSONObject("error")?.optString("message")
                            ?.takeIf { it.isNotBlank() }
                            ?: "Stripe card verification failed (HTTP ${resp.code})"
                        return@runCatching StripeChargeResult.Error(stripeErr)
                    }
                    val pmId = json?.optString("id").orEmpty()
                    if (!pmId.startsWith("pm_")) {
                        return@runCatching StripeChargeResult.Error("Invalid PaymentMethod token returned by Stripe")
                    }
                    pmId
                }

                val backendPayload = JSONObject().apply {
                    put("paymentMethodId", paymentMethodId)
                    put("plan", plan.key)
                    put("currency", currencyCode.lowercase())
                    put("deviceId", deviceId)
                }
                val backendReq = Request.Builder()
                    .url(chargeEndpoint)
                    .post(backendPayload.toString().toRequestBody(JSON_MEDIA))
                    .header("Accept", "application/json")
                    .build()

                httpClient.newCall(backendReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(raw) }.getOrNull()
                    if (!resp.isSuccessful) {
                        val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: "Payment confirmation failed (HTTP ${resp.code})"
                        return@runCatching StripeChargeResult.Error(errMsg)
                    }
                    val paid = json?.optBoolean("paid", false) == true
                    val piId = json?.optString("paymentIntentId").orEmpty()
                    if (paid) {
                        return@runCatching StripeChargeResult.Succeeded(piId.ifBlank { paymentMethodId })
                    }
                    val nextUrl = json?.optString("nextActionUrl").orEmpty()
                    if (isValidHttpsUrl(nextUrl)) {
                        return@runCatching StripeChargeResult.Requires3ds(nextUrl)
                    }
                    val status = json?.optString("status").orEmpty().ifBlank { "incomplete" }
                    StripeChargeResult.Error("Stripe PaymentIntent status: $status")
                }
            }.getOrElse { ex ->
                StripeChargeResult.Error(ex.message ?: "Stripe gateway connection failed")
            }
        }
    }
}
