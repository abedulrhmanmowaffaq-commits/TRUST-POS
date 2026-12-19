package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.ConvertedPlanPrice
import com.example.model.LocalAppStrings
import com.example.model.PlanType
import com.example.model.PosConstants
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CheckoutLaunchResult
import com.example.util.GatewayProvider
import com.example.util.GatewayVerifyResult
import com.example.util.PaymentGatewayClient
import com.example.util.StripeChargeResult
import kotlinx.coroutines.launch

enum class SubPaymentMethod {
    CARD,
    WEST_BANK_WHATSAPP
}

@Composable
fun SubscriptionPaymentMethodsCard(
    selectedPlan: PlanType,
    convertedPrice: ConvertedPlanPrice,
    deviceId: String,
    onGatewayPaid: (PlanType, String) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var paymentMethod by remember { mutableStateOf(SubPaymentMethod.CARD) }
    var cardHolderName by remember { mutableStateOf("") }
    var cardNumberDigits by remember { mutableStateOf("") }
    var cardExpiryDigits by remember { mutableStateOf("") }
    var cardCvvDigits by remember { mutableStateOf("") }
    var cardError by remember { mutableStateOf(false) }
    var verifiedLast4 by remember { mutableStateOf<String?>(null) }
    var verifiedBrand by remember { mutableStateOf<String?>(null) }
    var isLaunchingGateway by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var pendingReference by remember { mutableStateOf<String?>(null) }
    var pendingProvider by remember { mutableStateOf(GatewayProvider.LAHZA) }
    var gatewayStatusMsg by remember { mutableStateOf<String?>(null) }
    var gatewayErrorMsg by remember { mutableStateOf<String?>(null) }
    var showGatewaySetupNotice by remember { mutableStateOf(false) }

    val planTitle = if (selectedPlan == PlanType.MONTHLY) s.planMonthly else s.planYearly
    val amountText = convertedPrice.formatCompact()

    val isLahzaConfigured = remember(selectedPlan) { PaymentGatewayClient.isLahzaConfigured(selectedPlan) }
    val isDirectStripeConfigured = remember { PaymentGatewayClient.isDirectCardGatewayConfigured() }
    val isStripeLinkConfigured = remember(selectedPlan) { PaymentGatewayClient.isPaymentLinkConfigured(selectedPlan) }
    val isAnyGatewayConfigured = isLahzaConfigured || isDirectStripeConfigured || isStripeLinkConfigured

    val detectedBrand = remember(cardNumberDigits) {
        when {
            cardNumberDigits.startsWith("4") -> "VISA"
            cardNumberDigits.startsWith("5") || cardNumberDigits.startsWith("2") -> "Mastercard"
            else -> "VISA / Mastercard"
        }
    }

    val formattedCardNumber = remember(cardNumberDigits) {
        cardNumberDigits.chunked(4).joinToString(" ")
    }

    val formattedExpiry = remember(cardExpiryDigits) {
        if (cardExpiryDigits.length <= 2) cardExpiryDigits
        else "${cardExpiryDigits.substring(0, 2)}/${cardExpiryDigits.substring(2)}"
    }

    fun isCardFormValid(): Boolean {
        val month = cardExpiryDigits.take(2).toIntOrNull() ?: 0
        return cardHolderName.trim().length >= 2 &&
            cardNumberDigits.length == 16 &&
            cardExpiryDigits.length == 4 &&
            month in 1..12 &&
            cardCvvDigits.length in 3..4
    }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            gatewayErrorMsg = it.message ?: s.connectionError
        }
    }

    fun launchLahzaCheckout() {
        gatewayErrorMsg = null
        gatewayStatusMsg = null
        showGatewaySetupNotice = false
        isLaunchingGateway = true
        scope.launch {
            when (val res = PaymentGatewayClient.createCheckoutSession(
                plan = selectedPlan,
                currencyCode = convertedPrice.currencyCode,
                deviceId = deviceId
            )) {
                is CheckoutLaunchResult.OpenUrl -> {
                    if (!res.reference.isNullOrBlank()) {
                        pendingReference = res.reference
                        pendingProvider = GatewayProvider.LAHZA
                    }
                    openExternalUrl(res.url)
                }
                is CheckoutLaunchResult.Error -> gatewayErrorMsg = res.message
                CheckoutLaunchResult.NotConfigured -> showGatewaySetupNotice = true
            }
            isLaunchingGateway = false
        }
    }

    fun launchOptionalStripeFlow() {
        gatewayErrorMsg = null
        gatewayStatusMsg = null
        showGatewaySetupNotice = false
        if (isDirectStripeConfigured) {
            if (!isCardFormValid()) {
                cardError = true
                return
            }
            cardError = false
            isLaunchingGateway = true
            scope.launch {
                when (val res = PaymentGatewayClient.tokenizeAndChargeWithStripe(
                    cardHolderName = cardHolderName,
                    cardNumberDigits = cardNumberDigits,
                    expiryDigitsMmYy = cardExpiryDigits,
                    cvvDigits = cardCvvDigits,
                    plan = selectedPlan,
                    currencyCode = convertedPrice.currencyCode,
                    deviceId = deviceId
                )) {
                    is StripeChargeResult.Succeeded -> {
                        gatewayStatusMsg = s.gatewayCardChargeSuccess.replace("{id}", res.paymentIntentId)
                        verifiedLast4 = cardNumberDigits.takeLast(4)
                        verifiedBrand = detectedBrand
                        cardNumberDigits = ""
                        cardCvvDigits = ""
                        onGatewayPaid(selectedPlan, res.paymentIntentId)
                    }
                    is StripeChargeResult.Requires3ds -> openExternalUrl(res.nextActionUrl)
                    is StripeChargeResult.Error -> gatewayErrorMsg = res.message
                    StripeChargeResult.NotConfigured -> showGatewaySetupNotice = true
                }
                isLaunchingGateway = false
            }
        } else {
            isLaunchingGateway = true
            scope.launch {
                when (val res = PaymentGatewayClient.createOptionalStripeCheckoutSession(
                    plan = selectedPlan,
                    currencyCode = convertedPrice.currencyCode,
                    deviceId = deviceId
                )) {
                    is CheckoutLaunchResult.OpenUrl -> {
                        if (!res.reference.isNullOrBlank()) {
                            pendingReference = res.reference
                            pendingProvider = GatewayProvider.STRIPE
                        }
                        openExternalUrl(res.url)
                    }
                    is CheckoutLaunchResult.Error -> gatewayErrorMsg = res.message
                    CheckoutLaunchResult.NotConfigured -> showGatewaySetupNotice = true
                }
                isLaunchingGateway = false
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_methods_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Payments,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = s.paymentMethodTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                StatusPill(
                    text = "$planTitle · $amountText",
                    isActive = true
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethodOptionTile(
                    selected = paymentMethod == SubPaymentMethod.CARD,
                    title = s.visaMastercardLabel,
                    subtitle = "Lahza · VISA / Mastercard",
                    icon = Icons.Filled.CreditCard,
                    onClick = { paymentMethod = SubPaymentMethod.CARD },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pay_method_card")
                )
                PaymentMethodOptionTile(
                    selected = paymentMethod == SubPaymentMethod.WEST_BANK_WHATSAPP,
                    title = s.westBankLocalLabel,
                    subtitle = PosConstants.DEV_CONTACT,
                    icon = Icons.AutoMirrored.Filled.Chat,
                    onClick = { paymentMethod = SubPaymentMethod.WEST_BANK_WHATSAPP },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pay_method_west_bank")
                )
            }

            when (paymentMethod) {
                SubPaymentMethod.CARD -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("certified_gateway_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = s.certifiedGatewayBadge,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusPill(
                                    text = if (isAnyGatewayConfigured) s.gatewayStatusConnected else s.gatewayStatusNeedsConfig,
                                    isActive = isAnyGatewayConfigured,
                                    isWarning = !isAnyGatewayConfigured
                                )
                            }
                            Text(
                                text = s.certifiedGatewayDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardNetworkBadge(
                            label = "VISA",
                            highlighted = cardNumberDigits.startsWith("4")
                        )
                        CardNetworkBadge(
                            label = "Mastercard",
                            highlighted = cardNumberDigits.startsWith("5") || cardNumberDigits.startsWith("2")
                        )
                        CardNetworkBadge(
                            label = "USD · ILS · JOD",
                            highlighted = false
                        )
                    }

                    OutlinedTextField(
                        value = cardHolderName,
                        onValueChange = {
                            cardHolderName = it
                            cardError = false
                            verifiedLast4 = null
                        },
                        label = { Text(s.cardHolderLabel) },
                        placeholder = { Text(s.cardHolderPlaceholder) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_holder_input")
                    )

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = formattedCardNumber,
                            onValueChange = { input ->
                                val clean = input.filter { it.isDigit() }.take(16)
                                cardNumberDigits = clean
                                cardError = false
                                verifiedLast4 = null
                            },
                            label = { Text(s.cardNumberLabel) },
                            placeholder = { Text(s.cardNumberPlaceholder) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_number_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = formattedExpiry,
                                onValueChange = { input ->
                                    val clean = input.filter { it.isDigit() }.take(4)
                                    cardExpiryDigits = clean
                                    cardError = false
                                    verifiedLast4 = null
                                },
                                label = { Text(s.cardExpiryLabel) },
                                placeholder = { Text(s.cardExpiryPlaceholder) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("card_expiry_input")
                            )

                            OutlinedTextField(
                                value = cardCvvDigits,
                                onValueChange = { input ->
                                    val clean = input.filter { it.isDigit() }.take(4)
                                    cardCvvDigits = clean
                                    cardError = false
                                    verifiedLast4 = null
                                },
                                label = { Text(s.cardCvvLabel) },
                                placeholder = { Text(s.cardCvvPlaceholder) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("card_cvv_input")
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = s.cardSecurityNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    gatewayStatusMsg?.let { okMsg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lahza_gateway_success_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = okMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    gatewayErrorMsg?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lahza_gateway_error_banner")
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (showGatewaySetupNotice) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lahza_setup_instructions_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = s.gatewayStatusNeedsConfig,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Text(
                                    text = s.gatewaySetupInstructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "PAYMENT_BACKEND_URL · LAHZA_MONTHLY_LINK · LAHZA_YEARLY_LINK",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (cardError) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = s.cardValidationError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    val last4 = verifiedLast4
                    val brand = verifiedBrand
                    if (last4 != null && brand != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_verified_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = s.cardReadyNote
                                            .replace("{brand}", brand)
                                            .replace("{last4}", last4),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Button(
                                    onClick = {
                                        val msg = Uri.encode(
                                            "Hello Trust Software, I am paying via $brand (•••• $last4) for $planTitle ($amountText / $${selectedPlan.priceUsd.toInt()} USD). Device ID: $deviceId"
                                        )
                                        openExternalUrl("${PosConstants.DEV_WHATSAPP_URL}?text=$msg")
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("card_whatsapp_confirm_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(s.contactWhatsappBtn)
                                }
                            }
                        }
                    }

                    // Primary Lahza (Bank of Palestine) Gateway Button — ALWAYS visible
                    Button(
                        onClick = {
                            when {
                                isLahzaConfigured -> launchLahzaCheckout()
                                isDirectStripeConfigured || isStripeLinkConfigured -> launchOptionalStripeFlow()
                                else -> showGatewaySetupNotice = true
                            }
                        },
                        enabled = !isLaunchingGateway && !isVerifying,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lahza_gateway_checkout_button")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            when {
                                isLaunchingGateway -> s.gatewayLaunching
                                else -> s.payViaStripeBtn.replace("{amount}", amountText)
                            }
                        )
                    }

                    // Verify button after opening Lahza (or optional Stripe) hosted checkout
                    val refToVerify = pendingReference
                    if (refToVerify != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lahza_verify_session_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = s.verifyPaymentPrompt.replace("{ref}", refToVerify),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Button(
                                    onClick = {
                                        gatewayErrorMsg = null
                                        gatewayStatusMsg = null
                                        isVerifying = true
                                        scope.launch {
                                            val res = if (pendingProvider == GatewayProvider.STRIPE) {
                                                PaymentGatewayClient.verifyStripeSession(refToVerify)
                                            } else {
                                                PaymentGatewayClient.verifyLahzaTransaction(refToVerify)
                                            }
                                            when (res) {
                                                is GatewayVerifyResult.Paid -> {
                                                    gatewayStatusMsg = s.gatewayCardChargeSuccess.replace("{id}", res.reference)
                                                    pendingReference = null
                                                    val paidPlan = if (res.planKey == PlanType.YEARLY.key) PlanType.YEARLY else PlanType.MONTHLY
                                                    onGatewayPaid(paidPlan, res.reference)
                                                }
                                                is GatewayVerifyResult.Pending -> {
                                                    gatewayErrorMsg = s.verifyPaymentPending.replace("{status}", res.status)
                                                }
                                                is GatewayVerifyResult.Error -> gatewayErrorMsg = res.message
                                                GatewayVerifyResult.NotConfigured -> showGatewaySetupNotice = true
                                            }
                                            isVerifying = false
                                        }
                                    },
                                    enabled = !isVerifying,
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lahza_verify_session_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (isVerifying) s.gatewayLaunching else s.verifyPaymentBtn)
                                }
                            }
                        }
                    }

                    if (isDirectStripeConfigured || isStripeLinkConfigured) {
                        OutlinedButton(
                            onClick = { launchOptionalStripeFlow() },
                            enabled = !isLaunchingGateway,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stripe_optional_checkout_button")
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.payViaHostedStripeBtn.replace("{amount}", amountText))
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (isCardFormValid()) {
                                cardError = false
                                verifiedLast4 = cardNumberDigits.takeLast(4)
                                verifiedBrand = detectedBrand
                            } else {
                                cardError = true
                                verifiedLast4 = null
                                verifiedBrand = null
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_card_payment_button")
                    ) {
                        Icon(Icons.Filled.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.payNowCardBtn.replace("{amount}", amountText))
                    }
                }

                SubPaymentMethod.WEST_BANK_WHATSAPP -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = s.westBankLocalLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = s.westBankLocalDesc.replace("{phone}", PosConstants.DEV_CONTACT),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    val msg = Uri.encode(
                                        "Hello Trust Software, I would like to pay locally (West Bank) for $planTitle ($amountText / $${selectedPlan.priceUsd.toInt()} USD). Device ID: $deviceId"
                                    )
                                    openExternalUrl("${PosConstants.DEV_WHATSAPP_URL}?text=$msg")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("west_bank_whatsapp_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.westBankWhatsappBtn.replace("{phone}", PosConstants.DEV_CONTACT))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentMethodOptionTile(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CardNetworkBadge(
    label: String,
    highlighted: Boolean
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
