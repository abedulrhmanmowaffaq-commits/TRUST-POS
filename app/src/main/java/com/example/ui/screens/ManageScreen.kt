package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AppStrings
import com.example.model.Debt
import com.example.model.Expense
import com.example.model.Invoice
import com.example.model.LocalAppStrings
import com.example.model.LocalLanguageCode
import com.example.model.PlanType
import com.example.model.PosConstants
import com.example.model.StoreConfig
import com.example.model.SubscriptionStatus
import com.example.model.WorldCurrencies
import com.example.model.WorldLanguages
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.ManageSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun localizedManageSectionLabel(section: ManageSection, s: AppStrings): String = when (section) {
    ManageSection.DEBTS -> s.tabDebts
    ManageSection.EXPENSES -> s.tabExpenses
    ManageSection.SETTINGS -> s.tabSettings
    ManageSection.SUBSCRIPTION -> s.tabSubscription
}

@Composable
fun ManageScreen(
    activeSection: ManageSection,
    subStatus: SubscriptionStatus,
    config: StoreConfig,
    debts: List<Debt>,
    expenses: List<Expense>,
    invoices: List<Invoice>,
    deviceId: String,
    languageCode: String,
    paymentCurrencyCode: String,
    isBusy: Boolean,
    onSelectSection: (ManageSection) -> Unit,
    onAddDebt: (String, Double) -> Unit,
    onDeleteDebt: (String) -> Unit,
    onAddExpense: (String, Double) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onSaveSettings: (String, String, String, String) -> Unit,
    onOpenCurrencyPicker: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onSelectPaymentCurrency: (String) -> Unit,
    onOpenPaymentCurrencyPicker: () -> Unit,
    onExportBackupPdf: () -> Unit,
    onExportBackupJson: () -> Unit,
    onRestoreBackupJson: () -> Unit,
    onResetSales: () -> Unit,
    onStartTrial: () -> Unit,
    onActivateSub: (PlanType, String) -> Unit,
    onStopSub: (String, () -> Unit) -> Unit
) {
    val s = LocalAppStrings.current
    val uriHandler = LocalUriHandler.current
    val trialEndedOrExpired = !subStatus.active && (subStatus.expired || config.trialUsed)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!trialEndedOrExpired) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                ScrollableTabRow(
                    selectedTabIndex = ManageSection.entries.indexOf(activeSection),
                    edgePadding = 8.dp,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    ManageSection.entries.forEach { section ->
                        val enabled = subStatus.active || section == ManageSection.SUBSCRIPTION
                        Tab(
                            selected = activeSection == section,
                            onClick = { onSelectSection(section) },
                            enabled = enabled,
                            text = { Text(localizedManageSectionLabel(section, s), style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier.testTag("manage_tab_${section.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (!subStatus.active && activeSection != ManageSection.SUBSCRIPTION) {
            if (subStatus.expired || config.trialUsed) {
                SubscriptionSection(
                    config = config,
                    subStatus = subStatus,
                    deviceId = deviceId,
                    paymentCurrencyCode = paymentCurrencyCode,
                    onSelectPaymentCurrency = onSelectPaymentCurrency,
                    onOpenPaymentCurrencyPicker = onOpenPaymentCurrencyPicker,
                    onStartTrial = onStartTrial,
                    onActivateSub = onActivateSub,
                    onStopSub = onStopSub
                )
            } else {
                com.example.ui.components.SubscriptionLockedCard(
                    expired = subStatus.expired,
                    onGoToSubscription = { onSelectSection(ManageSection.SUBSCRIPTION) }
                )
            }
        } else {
            when (activeSection) {
                ManageSection.DEBTS -> DebtsSection(
                    currency = config.currency,
                    debts = debts,
                    onAddDebt = onAddDebt,
                    onDeleteDebt = onDeleteDebt
                )
                ManageSection.EXPENSES -> ExpensesSection(
                    currency = config.currency,
                    expenses = expenses,
                    onAddExpense = onAddExpense,
                    onDeleteExpense = onDeleteExpense
                )
                ManageSection.SETTINGS -> SettingsSection(
                    config = config,
                    invoices = invoices,
                    languageCode = languageCode,
                    isBusy = isBusy,
                    onSaveSettings = onSaveSettings,
                    onOpenCurrencyPicker = onOpenCurrencyPicker,
                    onOpenLanguagePicker = onOpenLanguagePicker,
                    onExportBackupPdf = onExportBackupPdf,
                    onExportBackupJson = onExportBackupJson,
                    onRestoreBackupJson = onRestoreBackupJson,
                    onResetSales = onResetSales
                )
                ManageSection.SUBSCRIPTION -> SubscriptionSection(
                    config = config,
                    subStatus = subStatus,
                    deviceId = deviceId,
                    paymentCurrencyCode = paymentCurrencyCode,
                    onSelectPaymentCurrency = onSelectPaymentCurrency,
                    onOpenPaymentCurrencyPicker = onOpenPaymentCurrencyPicker,
                    onStartTrial = onStartTrial,
                    onActivateSub = onActivateSub,
                    onStopSub = onStopSub
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.TextButton(
                onClick = { uriHandler.openUri(PosConstants.PRIVACY_POLICY_URL) },
                modifier = Modifier.testTag("manage_privacy_policy_link")
            ) {
                Icon(
                    imageVector = Icons.Outlined.PrivacyTip,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (languageCode.startsWith("ar")) "سياسة الخصوصية" else "Privacy Policy",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun DebtsSection(
    currency: String,
    debts: List<Debt>,
    onAddDebt: (String, Double) -> Unit,
    onDeleteDebt: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var nameIn by remember { mutableStateOf("") }
    var amtIn by remember { mutableStateOf("") }

    LedgerCard(
        title = s.debts,
        icon = Icons.Filled.Handshake,
        badge = { StatusPill(text = formatMoney(debts.sumOf { it.amount }, currency), isActive = true) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = nameIn,
                onValueChange = { nameIn = it },
                label = { Text(s.name) },
                singleLine = true,
                modifier = Modifier
                    .weight(1.2f)
                    .testTag("debt_name_input")
            )
            OutlinedTextField(
                value = amtIn,
                onValueChange = { amtIn = it },
                label = { Text(s.amount) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(0.8f)
                    .testTag("debt_amount_input")
            )
        }
        Button(
            onClick = {
                val amt = amtIn.toDoubleOrNull() ?: 0.0
                if (nameIn.trim().isNotEmpty()) {
                    onAddDebt(nameIn, amt)
                    nameIn = ""
                    amtIn = ""
                }
            },
            enabled = nameIn.trim().isNotEmpty(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_debt_button")
        ) {
            Text(s.addDebt)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (debts.isEmpty()) {
            EmptyLedgerState(
                icon = Icons.Filled.Handshake,
                title = s.noDebts,
                subtitle = s.noDebtsSub
            )
        } else {
            debts.forEach { d ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(d.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            text = formatMoney(d.amount, currency),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = { onDeleteDebt(d.id) },
                            modifier = Modifier.testTag("delete_debt_${d.id}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete debt ${d.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpensesSection(
    currency: String,
    expenses: List<Expense>,
    onAddExpense: (String, Double) -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var titleIn by remember { mutableStateOf("") }
    var amtIn by remember { mutableStateOf("") }

    LedgerCard(
        title = s.expenses,
        icon = Icons.Filled.Receipt,
        badge = { StatusPill(text = formatMoney(expenses.sumOf { it.amount }, currency), isActive = false, isWarning = true) }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = titleIn,
                onValueChange = { titleIn = it },
                label = { Text(s.description) },
                singleLine = true,
                modifier = Modifier
                    .weight(1.2f)
                    .testTag("expense_title_input")
            )
            OutlinedTextField(
                value = amtIn,
                onValueChange = { amtIn = it },
                label = { Text(s.amount) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .weight(0.8f)
                    .testTag("expense_amount_input")
            )
        }
        Button(
            onClick = {
                val amt = amtIn.toDoubleOrNull() ?: 0.0
                if (titleIn.trim().isNotEmpty()) {
                    onAddExpense(titleIn, amt)
                    titleIn = ""
                    amtIn = ""
                }
            },
            enabled = titleIn.trim().isNotEmpty(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_expense_button")
        ) {
            Text(s.addExpense)
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (expenses.isEmpty()) {
            EmptyLedgerState(
                icon = Icons.Filled.Receipt,
                title = s.noExpenses,
                subtitle = s.noExpensesSub
            )
        } else {
            expenses.forEach { e ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(e.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            text = formatMoney(e.amount, currency),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        IconButton(
                            onClick = { onDeleteExpense(e.id) },
                            modifier = Modifier.testTag("delete_expense_${e.id}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete expense ${e.title}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    config: StoreConfig,
    invoices: List<Invoice>,
    languageCode: String,
    isBusy: Boolean,
    onSaveSettings: (String, String, String, String) -> Unit,
    onOpenCurrencyPicker: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onExportBackupPdf: () -> Unit,
    onExportBackupJson: () -> Unit,
    onRestoreBackupJson: () -> Unit,
    onResetSales: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val currentLang = remember(languageCode) { WorldLanguages.findLanguage(languageCode) }
    var storeName by remember { mutableStateOf(config.resolvedStoreName()) }
    var address by remember { mutableStateOf(config.address) }
    var phone by remember { mutableStateOf(config.phone) }
    var currency by remember { mutableStateOf(config.currency) }
    var confirmReset by remember { mutableStateOf(false) }

    LaunchedEffect(config.storeName, config.address, config.phone, config.currency) {
        storeName = config.resolvedStoreName()
        address = config.address
        phone = config.phone
        currency = config.currency
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LedgerCard(title = s.settings, icon = Icons.Filled.Settings) {
            if (config.ownerName.isNotBlank() || config.birthDate.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (config.ownerName.isNotBlank()) {
                            Text(
                                text = "${s.createAccountFullName}: ${config.ownerName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (config.birthDate.isNotBlank()) {
                            Text(
                                text = "${s.createAccountDob}: ${config.birthDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = storeName,
                onValueChange = { storeName = it },
                label = { Text(s.organizationName) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_store_name_input")
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(s.address) },
                placeholder = { Text(s.addressPlaceholder) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_address_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(s.phoneNumber) },
                    placeholder = { Text("05XXXXXXXX") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("settings_phone_input")
                )
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text(s.currency) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.75f)
                        .testTag("settings_currency_input")
                )
            }
            OutlinedButton(
                onClick = onOpenCurrencyPicker,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_world_currency_picker_button")
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.selectWorldwideCurrency)
            }
            OutlinedButton(
                onClick = onOpenLanguagePicker,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_world_language_picker_button")
            ) {
                Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("${s.selectWorldwideLanguage} · ${currentLang.nativeName}")
            }
            Button(
                onClick = { onSaveSettings(storeName, address, phone, currency) },
                enabled = !isBusy && storeName.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_settings_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.saveSettings)
            }
            Text(
                text = s.settingsNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            var showPinDialog by remember { mutableStateOf(false) }
            val hasPin = remember(showPinDialog) { com.example.util.PinSecurity.hasPin(context) }
            var pinSavedBanner by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = {
                    pinSavedBanner = false
                    showPinDialog = true
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_change_pin_dialog_button")
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasPin) s.pinChangeTitle else s.pinSetTitle)
            }
            if (pinSavedBanner) {
                Text(
                    text = s.pinUpdatedMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (showPinDialog) {
                ChangePinDialog(
                    hasExistingPin = hasPin,
                    onDismiss = { showPinDialog = false },
                    onSaved = {
                        showPinDialog = false
                        pinSavedBanner = true
                    }
                )
            }
        }

        LedgerCard(title = s.backupRestore, icon = Icons.Filled.Backup) {
            Text(
                text = s.backupDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportBackupPdf,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("backup_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.pdfBackup)
                }
                OutlinedButton(
                    onClick = onExportBackupJson,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("backup_json_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.jsonBackup)
                }
            }
            OutlinedButton(
                onClick = onRestoreBackupJson,
                enabled = !isBusy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("restore_backup_button")
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.restoreJson)
            }
            Text(
                text = s.backupHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LedgerCard(
            title = s.resetSales,
            icon = Icons.Filled.CleaningServices,
            badge = {
                StatusPill(
                    text = "${invoices.size} ${s.colInv} · ${formatMoney(invoices.sumOf { it.total }, config.currency)}",
                    isActive = invoices.isEmpty(),
                    isWarning = invoices.isNotEmpty()
                )
            }
        ) {
            Text(
                text = s.resetSalesDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!confirmReset) {
                OutlinedButton(
                    onClick = { confirmReset = true },
                    enabled = invoices.isNotEmpty() && !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("ask_reset_sales_button")
                ) {
                    Text(s.resetSales)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = s.resetSalesConfirm,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    confirmReset = false
                                    onResetSales()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier.testTag("confirm_reset_sales_button")
                            ) {
                                Text(s.yesResetSales)
                            }
                            OutlinedButton(
                                onClick = { confirmReset = false },
                                shape = RoundedCornerShape(9.dp)
                            ) {
                                Text(s.cancel)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubscriptionSection(
    config: StoreConfig,
    subStatus: SubscriptionStatus,
    deviceId: String,
    paymentCurrencyCode: String,
    onSelectPaymentCurrency: (String) -> Unit,
    onOpenPaymentCurrencyPicker: () -> Unit,
    onStartTrial: () -> Unit,
    onActivateSub: (PlanType, String) -> Unit,
    onStopSub: (String, () -> Unit) -> Unit
) {
    val s = LocalAppStrings.current
    val langCode = LocalLanguageCode.current
    val context = LocalContext.current
    var selectedPlan by remember { mutableStateOf(PlanType.MONTHLY) }
    var subPassword by remember { mutableStateOf("") }
    var showStopConfirm by remember { mutableStateOf(false) }
    var stopPassword by remember { mutableStateOf("") }

    val activePayCurrency = remember(paymentCurrencyCode, langCode) {
        WorldCurrencies.findCurrency(paymentCurrencyCode, langCode)
            ?: WorldCurrencies.findCurrency("USD", langCode)
    }
    val selectedConverted = remember(selectedPlan, paymentCurrencyCode, langCode) {
        WorldCurrencies.convertFromUsd(selectedPlan.priceUsd, paymentCurrencyCode, langCode)
    }

    val subBadgeText = when {
        subStatus.active -> "${s.subActivePrefix} (${subStatus.days} ${s.daysWord})"
        subStatus.expired -> s.subExpired
        else -> s.subInactive
    }

    LedgerCard(
        title = s.subscription,
        icon = Icons.Filled.Key,
        badge = { StatusPill(text = subBadgeText, isActive = subStatus.active) }
    ) {
        if (config.subExpiresAt > 0L && subStatus.active) {
            val expDate = SimpleDateFormat("M/d/yyyy", Locale.US).format(Date(config.subExpiresAt))
            Text(
                text = "${s.expiresOn}: $expDate",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (subStatus.expired || (config.trialUsed && !subStatus.active)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trial_ended_paywall_banner")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.subWhatsappTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = s.subWhatsappMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = s.subTrialEndedMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Button(
                        onClick = {
                            val msg = Uri.encode("Hello Trust Software, my free trial ended. Device ID: $deviceId")
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("${PosConstants.DEV_WHATSAPP_URL}?text=$msg"))
                            runCatching { context.startActivity(intent) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whatsapp_developer_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.contactWhatsappBtn)
                    }
                }
            }
        }

        Text(
            text = "${s.deviceIdLabel}: $deviceId",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!config.trialUsed && !subStatus.expired) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(s.freeTrial, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(s.freeTrialDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(
                        onClick = onStartTrial,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.testTag("start_trial_button")
                    ) {
                        Text(s.startTrial)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlanType.entries.forEach { plan ->
                val isSel = selectedPlan == plan
                val planTitle = if (plan == PlanType.MONTHLY) s.planMonthly else s.planYearly
                val periodSuffix = if (plan == PlanType.MONTHLY) s.perMonth else s.perYear
                val converted = WorldCurrencies.convertFromUsd(plan.priceUsd, paymentCurrencyCode, langCode)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        width = if (isSel) 2.dp else 1.dp,
                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedPlan = plan }
                        .testTag("plan_option_${plan.key}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = isSel, onClick = { selectedPlan = plan })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(planTitle, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${plan.days} ${s.daysWord}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "$${plan.priceUsd.toInt()} USD $periodSuffix",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (converted.currencyCode != "USD" && converted.targetAmount != null) {
                            Text(
                                text = "≈ ${converted.formatPrimary()}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (plan == PlanType.YEARLY) {
                            StatusPill(text = s.saveYearlyBadge, isActive = true)
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = s.paymentCurrency,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WorldCurrencies.QUICK_PAYMENT_CODES) { code ->
                        val selected = selectedConverted.currencyCode.equals(code, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPaymentCurrency(code) },
                            label = { Text(code) },
                            modifier = Modifier.testTag("pay_currency_chip_$code")
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenPaymentCurrencyPicker,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_payment_currency_picker_button")
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "${activePayCurrency?.code ?: "USD"} (${activePayCurrency?.symbol ?: "$"}) · ${s.choosePaymentCurrency}"
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.amountDue,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = s.baseUsdRateNote.replace("{usd}", "$${selectedPlan.priceUsd.toInt()}"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = selectedConverted.formatCompact(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        SubscriptionPaymentMethodsCard(
            selectedPlan = selectedPlan,
            convertedPrice = selectedConverted,
            deviceId = deviceId
        )

        OutlinedTextField(
            value = subPassword,
            onValueChange = { subPassword = it },
            label = { Text(s.subscriptionPassword) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subscription_password_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    onActivateSub(selectedPlan, subPassword)
                    subPassword = ""
                },
                enabled = subPassword.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("activate_subscription_button")
            ) {
                Text(s.activate)
            }
            OutlinedButton(
                onClick = { showStopConfirm = !showStopConfirm },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("stop_subscription_button")
            ) {
                Text(s.stop)
            }
        }

        if (showStopConfirm) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = stopPassword,
                        onValueChange = { stopPassword = it },
                        label = { Text(s.confirmStopPrompt) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stop_subscription_password_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onStopSub(stopPassword) {
                                    showStopConfirm = false
                                    stopPassword = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.testTag("confirm_stop_subscription_button")
                        ) {
                            Text(s.confirmStop)
                        }
                        OutlinedButton(
                            onClick = {
                                showStopConfirm = false
                                stopPassword = ""
                            },
                            shape = RoundedCornerShape(9.dp)
                        ) {
                            Text(s.cancel)
                        }
                    }
                }
            }
        }
    }
}
