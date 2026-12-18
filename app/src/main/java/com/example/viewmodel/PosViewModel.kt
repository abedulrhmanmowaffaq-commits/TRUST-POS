package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PosRepository
import com.example.model.AppStrings
import com.example.model.CartItem
import com.example.model.Debt
import com.example.model.Expense
import com.example.model.Invoice
import com.example.model.PlanType
import com.example.model.PosConstants
import com.example.model.Product
import com.example.model.ReportRange
import com.example.model.StoreConfig
import com.example.model.WorldCurrencies
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MainDestination(val label: String) {
    POS("POS"),
    INVOICES("Invoices"),
    INVENTORY("Inventory"),
    REPORTS("Reports"),
    MANAGE("Manage")
}

enum class ManageSection(val label: String) {
    DEBTS("Debts"),
    EXPENSES("Expenses"),
    SETTINGS("Settings"),
    SUBSCRIPTION("Subscription")
}

enum class FlashKey {
    ITEM_OUT_OF_STOCK,
    MAX_STOCK_REACHED,
    MAX_STOCK_FOR_ITEM,
    ADDED_TO_INVOICE,
    INVOICE_CLEARED,
    SELECT_PRODUCT_FIRST,
    ISSUED_INVOICE_PDF,
    MAX_PRODUCTS_REACHED,
    PRODUCT_NAME_REQUIRED,
    ADDED_PRODUCT,
    PRESET_LOADED,
    PRODUCT_DELETED,
    ALL_PRODUCTS_DELETED,
    DEBT_ADDED,
    EXPENSE_ADDED,
    ORG_NAME_REQUIRED,
    SETTINGS_SAVED,
    CURRENCY_UPDATED,
    SALES_RESET,
    TRIAL_STARTED,
    INVALID_SUB_PASSWORD,
    SUB_ACTIVATED,
    INVALID_STOP_PASSWORD,
    SUB_STOPPED,
    BACKUP_RESTORED,
    INVALID_BACKUP_FILE,
    JSON_BACKUP_SAVED,
    CSV_SAVED,
    INVENTORY_PDF_GENERATED,
    PDF_BACKUP_GENERATED,
    GATEWAY_CARD_ACTIVATED
}

data class FlashBanner(
    val text: String = "",
    val isError: Boolean = false,
    val key: FlashKey? = null,
    val arg1: String = "",
    val arg2: String = ""
) {
    fun resolve(s: AppStrings): String = when (key) {
        FlashKey.ITEM_OUT_OF_STOCK -> s.msgItemOutOfStock
        FlashKey.MAX_STOCK_REACHED -> s.msgMaxStockReached
        FlashKey.MAX_STOCK_FOR_ITEM -> s.msgMaxStockForItem.replace("{name}", arg1)
        FlashKey.ADDED_TO_INVOICE -> s.msgAddedToInvoice.replace("{name}", arg1)
        FlashKey.INVOICE_CLEARED -> s.msgInvoiceCleared
        FlashKey.SELECT_PRODUCT_FIRST -> s.msgSelectProductFirst
        FlashKey.ISSUED_INVOICE_PDF -> s.msgIssuedInvoicePdf.replace("{no}", arg1)
        FlashKey.MAX_PRODUCTS_REACHED -> s.msgMaxProductsReached.replace("{max}", arg1)
        FlashKey.PRODUCT_NAME_REQUIRED -> s.msgProductNameRequired
        FlashKey.ADDED_PRODUCT -> s.msgAddedProduct.replace("{name}", arg1)
        FlashKey.PRESET_LOADED -> s.msgPresetLoaded.replace("{added}", arg1).replace("{max}", arg2)
        FlashKey.PRODUCT_DELETED -> s.msgProductDeleted
        FlashKey.ALL_PRODUCTS_DELETED -> s.msgAllProductsDeleted
        FlashKey.DEBT_ADDED -> s.msgDebtAdded
        FlashKey.EXPENSE_ADDED -> s.msgExpenseAdded
        FlashKey.ORG_NAME_REQUIRED -> s.msgOrgNameRequired
        FlashKey.SETTINGS_SAVED -> s.msgSettingsSaved
        FlashKey.CURRENCY_UPDATED -> s.msgCurrencyUpdated.replace("{cur}", arg1)
        FlashKey.SALES_RESET -> s.msgSalesReset
        FlashKey.TRIAL_STARTED -> s.msgTrialStarted
        FlashKey.INVALID_SUB_PASSWORD -> s.msgInvalidSubPassword
        FlashKey.SUB_ACTIVATED -> {
            val localizedPlan = when (arg1) {
                PlanType.MONTHLY.key -> s.planMonthly
                PlanType.YEARLY.key -> s.planYearly
                else -> s.freeTrial
            }
            s.msgSubActivated.replace("{plan}", localizedPlan)
        }
        FlashKey.INVALID_STOP_PASSWORD -> s.msgInvalidStopPassword
        FlashKey.SUB_STOPPED -> s.msgSubStopped
        FlashKey.BACKUP_RESTORED -> s.msgBackupRestored.replace("{max}", arg1)
        FlashKey.INVALID_BACKUP_FILE -> s.msgInvalidBackupFile
        FlashKey.JSON_BACKUP_SAVED -> s.msgJsonBackupSaved
        FlashKey.CSV_SAVED -> s.msgCsvSaved
        FlashKey.INVENTORY_PDF_GENERATED -> s.msgInventoryPdfGenerated
        FlashKey.PDF_BACKUP_GENERATED -> s.msgPdfBackupGenerated
        FlashKey.GATEWAY_CARD_ACTIVATED -> s.gatewayCardChargeSuccess.replace("{id}", arg1)
        null -> text
    }
}

data class PosDashboardData(
    val config: StoreConfig,
    val products: List<Product>,
    val invoices: List<Invoice>,
    val expenses: List<Expense>,
    val debts: List<Debt>
)

data class PosDraftState(
    val selectedProductId: String = "",
    val cart: List<CartItem> = emptyList(),
    val discountText: String = "0",
    val discountAmount: Double = 0.0,
    val reportRange: ReportRange = ReportRange.ALL,
    val activeDestination: MainDestination = MainDestination.POS,
    val activeManageSection: ManageSection = ManageSection.DEBTS,
    val flashBanner: FlashBanner? = null,
    val isBusy: Boolean = false,
    val lastIssuedInvoice: Invoice? = null,
    val paymentCurrencyCode: String = "USD"
)

class PosViewModel(
    private val repository: PosRepository,
    private val currentUserId: String,
    val deviceId: String
) : ViewModel() {

    private val _draft = MutableStateFlow(PosDraftState())
    val draft: StateFlow<PosDraftState> = _draft.asStateFlow()

    val dashboardState: StateFlow<UiState<PosDashboardData>> = combine(
        repository.observeStoreConfig(currentUserId),
        repository.observeProducts(currentUserId),
        repository.observeInvoices(currentUserId),
        repository.observeExpenses(currentUserId),
        repository.observeDebts(currentUserId)
    ) { config, products, invoices, expenses, debts ->
        PosDashboardData(config, products, invoices, expenses, debts)
    }
        .toUiState("Failed to load POS data")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private fun <T> Flow<T>.toUiState(defaultError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, defaultError, rootError)
                emit(UiState.Error(rootError.message ?: defaultError))
            }

    fun selectDestination(dest: MainDestination) {
        _draft.update { it.copy(activeDestination = dest, flashBanner = null) }
    }

    fun openManageSection(section: ManageSection) {
        _draft.update {
            it.copy(
                activeDestination = MainDestination.MANAGE,
                activeManageSection = section,
                flashBanner = null
            )
        }
    }

    fun openSubscription() = openManageSection(ManageSection.SUBSCRIPTION)

    fun selectPaymentCurrency(codeOrSymbol: String) {
        val matched = WorldCurrencies.findCurrency(codeOrSymbol)
        val clean = matched?.code ?: codeOrSymbol.trim().uppercase().take(12).ifEmpty { "USD" }
        _draft.update { it.copy(paymentCurrencyCode = clean) }
    }

    fun clearFlash() {
        _draft.update { it.copy(flashBanner = null) }
    }

    fun showFlash(text: String, isError: Boolean = false) {
        _draft.update { it.copy(flashBanner = FlashBanner(text = text, isError = isError)) }
    }

    fun showFlashKey(
        key: FlashKey,
        isError: Boolean = false,
        arg1: String = "",
        arg2: String = ""
    ) {
        _draft.update {
            it.copy(flashBanner = FlashBanner(isError = isError, key = key, arg1 = arg1, arg2 = arg2))
        }
    }

    fun selectProductForPos(productId: String) {
        _draft.update { it.copy(selectedProductId = productId) }
    }

    fun addProductToCart(product: Product) {
        if (product.stock <= 0L) {
            showFlashKey(FlashKey.ITEM_OUT_OF_STOCK, isError = true)
            return
        }
        val currentCart = _draft.value.cart.toMutableList()
        val existingIdx = currentCart.indexOfFirst { it.productId == product.id }
        if (existingIdx >= 0) {
            val existing = currentCart[existingIdx]
            if (existing.qty + 1L > product.stock) {
                showFlashKey(FlashKey.MAX_STOCK_REACHED, isError = true)
                return
            }
            currentCart[existingIdx] = existing.copy(qty = existing.qty + 1L, maxStock = product.stock)
        } else {
            currentCart += CartItem(
                productId = product.id,
                name = product.name,
                price = product.price,
                cost = product.cost,
                qty = 1L,
                maxStock = product.stock
            )
        }
        _draft.update {
            it.copy(
                cart = currentCart,
                flashBanner = FlashBanner(key = FlashKey.ADDED_TO_INVOICE, arg1 = product.name)
            )
        }
    }

    fun updateCartItemQty(productId: String, delta: Long) {
        val currentCart = _draft.value.cart.toMutableList()
        val idx = currentCart.indexOfFirst { it.productId == productId }
        if (idx < 0) return
        val item = currentCart[idx]
        val nextQty = item.qty + delta
        when {
            nextQty <= 0L -> currentCart.removeAt(idx)
            nextQty > item.maxStock -> {
                showFlashKey(FlashKey.MAX_STOCK_FOR_ITEM, isError = true, arg1 = item.name)
                return
            }
            else -> currentCart[idx] = item.copy(qty = nextQty)
        }
        _draft.update { it.copy(cart = currentCart) }
    }

    fun updateDiscountText(raw: String) {
        val parsed = raw.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        _draft.update { it.copy(discountText = raw, discountAmount = parsed) }
    }

    fun clearCart() {
        _draft.update {
            it.copy(
                cart = emptyList(),
                discountText = "0",
                discountAmount = 0.0,
                flashBanner = FlashBanner(key = FlashKey.INVOICE_CLEARED)
            )
        }
    }

    fun consumeLastIssuedInvoice() {
        _draft.update { it.copy(lastIssuedInvoice = null) }
    }

    fun issueInvoice(data: PosDashboardData, onSuccess: (Invoice) -> Unit) {
        val currentCart = _draft.value.cart
        if (currentCart.isEmpty()) {
            showFlashKey(FlashKey.SELECT_PRODUCT_FIRST, isError = true)
            return
        }
        val discount = _draft.value.discountAmount
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            val result = repository.issueInvoice(currentUserId, data.config, currentCart, data.products, discount)
            result.onSuccess { invoice ->
                _draft.update {
                    it.copy(
                        isBusy = false,
                        cart = emptyList(),
                        discountText = "0",
                        discountAmount = 0.0,
                        lastIssuedInvoice = invoice,
                        flashBanner = FlashBanner(key = FlashKey.ISSUED_INVOICE_PDF, arg1 = invoice.formattedNo())
                    )
                }
                onSuccess(invoice)
            }.onFailure { err ->
                _draft.update {
                    it.copy(
                        isBusy = false,
                        flashBanner = FlashBanner(text = err.message ?: "Failed to issue invoice.", isError = true)
                    )
                }
            }
        }
    }

    fun setReportRange(range: ReportRange) {
        _draft.update { it.copy(reportRange = range) }
    }

    fun addProduct(name: String, cat: String, cost: Double, price: Double, stock: Long, currentCount: Int) {
        if (currentCount >= PosConstants.MAX_PRODUCTS) {
            showFlashKey(FlashKey.MAX_PRODUCTS_REACHED, isError = true, arg1 = PosConstants.MAX_PRODUCTS.toString())
            return
        }
        if (name.trim().isEmpty()) {
            showFlashKey(FlashKey.PRODUCT_NAME_REQUIRED, isError = true)
            return
        }
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            repository.addProduct(currentUserId, name, cat, cost, price, stock)
                .onSuccess {
                    _draft.update {
                        it.copy(isBusy = false, flashBanner = FlashBanner(key = FlashKey.ADDED_PRODUCT, arg1 = name.trim()))
                    }
                }
                .onFailure { err ->
                    _draft.update {
                        it.copy(isBusy = false, flashBanner = FlashBanner(text = err.message ?: "Failed to add product.", isError = true))
                    }
                }
        }
    }

    fun loadGroceryPreset(currentProducts: List<Product>) {
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            repository.loadGroceryPreset(currentUserId, currentProducts)
                .onSuccess { added ->
                    _draft.update {
                        it.copy(
                            isBusy = false,
                            flashBanner = FlashBanner(
                                key = FlashKey.PRESET_LOADED,
                                arg1 = added.toString(),
                                arg2 = PosConstants.MAX_PRODUCTS.toString()
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _draft.update {
                        it.copy(isBusy = false, flashBanner = FlashBanner(text = err.message ?: "Could not load preset.", isError = true))
                    }
                }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(currentUserId, productId)
                .onSuccess {
                    _draft.update { state ->
                        state.copy(
                            selectedProductId = if (state.selectedProductId == productId) "" else state.selectedProductId,
                            flashBanner = FlashBanner(key = FlashKey.PRODUCT_DELETED)
                        )
                    }
                }
                .onFailure { err ->
                    showFlash(err.message ?: "Failed to delete product.", isError = true)
                }
        }
    }

    fun deleteAllProducts(products: List<Product>) {
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            repository.deleteAllProducts(currentUserId, products.map { it.id })
                .onSuccess {
                    _draft.update {
                        it.copy(
                            isBusy = false,
                            selectedProductId = "",
                            cart = emptyList(),
                            flashBanner = FlashBanner(key = FlashKey.ALL_PRODUCTS_DELETED)
                        )
                    }
                }
                .onFailure { err ->
                    _draft.update {
                        it.copy(isBusy = false, flashBanner = FlashBanner(text = err.message ?: "Failed to delete products.", isError = true))
                    }
                }
        }
    }

    fun addDebt(name: String, amount: Double) {
        if (name.trim().isEmpty()) return
        viewModelScope.launch {
            repository.addDebt(currentUserId, name, amount)
                .onSuccess { showFlashKey(FlashKey.DEBT_ADDED) }
                .onFailure { showFlash(it.message ?: "Failed to add debt.", isError = true) }
        }
    }

    fun deleteDebt(debtId: String) {
        viewModelScope.launch {
            repository.deleteDebt(currentUserId, debtId)
                .onFailure { showFlash(it.message ?: "Failed to delete debt.", isError = true) }
        }
    }

    fun addExpense(title: String, amount: Double) {
        if (title.trim().isEmpty()) return
        viewModelScope.launch {
            repository.addExpense(currentUserId, title, amount)
                .onSuccess { showFlashKey(FlashKey.EXPENSE_ADDED) }
                .onFailure { showFlash(it.message ?: "Failed to add expense.", isError = true) }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expenseId)
                .onFailure { showFlash(it.message ?: "Failed to delete expense.", isError = true) }
        }
    }

    fun saveSettings(storeName: String, address: String, phone: String, currency: String) {
        if (storeName.trim().isEmpty()) {
            showFlashKey(FlashKey.ORG_NAME_REQUIRED, isError = true)
            return
        }
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            repository.saveSettings(currentUserId, storeName, address, phone, currency)
                .onSuccess {
                    _draft.update { it.copy(isBusy = false, flashBanner = FlashBanner(key = FlashKey.SETTINGS_SAVED)) }
                }
                .onFailure { err ->
                    _draft.update {
                        it.copy(isBusy = false, flashBanner = FlashBanner(text = err.message ?: "Failed to save settings.", isError = true))
                    }
                }
        }
    }

    fun updateCurrency(config: StoreConfig, newCurrency: String) {
        val cleanCurrency = newCurrency.trim().take(12)
        if (cleanCurrency.isEmpty()) return
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            repository.saveSettings(
                userId = currentUserId,
                storeName = config.storeName.ifBlank { "Organization Name" },
                address = config.address,
                phone = config.phone,
                currency = cleanCurrency
            ).onSuccess {
                _draft.update {
                    it.copy(isBusy = false, flashBanner = FlashBanner(key = FlashKey.CURRENCY_UPDATED, arg1 = cleanCurrency))
                }
            }.onFailure { err ->
                _draft.update {
                    it.copy(isBusy = false, flashBanner = FlashBanner(text = err.message ?: "Failed to update currency.", isError = true))
                }
            }
        }
    }

    fun resetSales(invoices: List<Invoice>) {
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            repository.resetSales(currentUserId, invoices.map { it.id })
                .onSuccess {
                    _draft.update { it.copy(isBusy = false, flashBanner = FlashBanner(key = FlashKey.SALES_RESET)) }
                }
                .onFailure { err ->
                    _draft.update {
                        it.copy(isBusy = false, flashBanner = FlashBanner(text = err.message ?: "Failed to reset sales.", isError = true))
                    }
                }
        }
    }

    fun startTrial(config: StoreConfig) {
        if (config.trialUsed) return
        viewModelScope.launch {
            val expiresAt = System.currentTimeMillis() + PosConstants.TRIAL_DAYS * 86_400_000L
            repository.updateSubscription(
                userId = currentUserId,
                trialUsed = true,
                active = true,
                days = PosConstants.TRIAL_DAYS,
                expiresAt = expiresAt,
                plan = "trial",
                note = "7-day free trial"
            ).onSuccess {
                showFlashKey(FlashKey.TRIAL_STARTED)
            }.onFailure {
                showFlash(it.message ?: "Failed to start trial.", isError = true)
            }
        }
    }

    fun activateSubscription(
        config: StoreConfig,
        plan: PlanType,
        passwordInput: String,
        paymentCurrencyCode: String = _draft.value.paymentCurrencyCode
    ) {
        val cleanPw = passwordInput.trim()
        if (cleanPw !in PosConstants.SUB_PASSWORDS) {
            showFlashKey(FlashKey.INVALID_SUB_PASSWORD, isError = true)
            return
        }
        val converted = WorldCurrencies.convertFromUsd(plan.priceUsd, paymentCurrencyCode)
        viewModelScope.launch {
            val expiresAt = System.currentTimeMillis() + plan.days * 86_400_000L
            repository.updateSubscription(
                userId = currentUserId,
                trialUsed = config.trialUsed,
                active = true,
                days = plan.days,
                expiresAt = expiresAt,
                plan = plan.key,
                note = "Subscription activated (${plan.label} · ${converted.formatPrimary()})"
            ).onSuccess {
                showFlashKey(FlashKey.SUB_ACTIVATED, arg1 = plan.key)
            }.onFailure {
                showFlash(it.message ?: "Failed to activate subscription.", isError = true)
            }
        }
    }

    fun activateFromVerifiedGateway(
        config: StoreConfig,
        plan: PlanType,
        paymentCurrencyCode: String = _draft.value.paymentCurrencyCode,
        transactionId: String,
        gatewayName: String = "Lahza"
    ) {
        val converted = WorldCurrencies.convertFromUsd(plan.priceUsd, paymentCurrencyCode)
        viewModelScope.launch {
            val expiresAt = System.currentTimeMillis() + plan.days * 86_400_000L
            repository.updateSubscription(
                userId = currentUserId,
                trialUsed = config.trialUsed,
                active = true,
                days = plan.days,
                expiresAt = expiresAt,
                plan = plan.key,
                note = "$gatewayName Verified (${plan.label} · ${converted.formatPrimary()} · $transactionId)"
            ).onSuccess {
                showFlashKey(FlashKey.GATEWAY_CARD_ACTIVATED, arg1 = transactionId)
            }.onFailure {
                showFlash(it.message ?: "Payment captured ($transactionId), failed to save subscription.", isError = true)
            }
        }
    }

    fun stopSubscription(config: StoreConfig, passwordInput: String, onStopped: () -> Unit) {
        if (passwordInput.trim() != PosConstants.STOP_SUB_PASSWORD) {
            showFlashKey(FlashKey.INVALID_STOP_PASSWORD, isError = true)
            return
        }
        viewModelScope.launch {
            repository.updateSubscription(
                userId = currentUserId,
                trialUsed = config.trialUsed,
                active = false,
                days = 0L,
                expiresAt = 0L,
                plan = "",
                note = "Subscription stopped with password"
            ).onSuccess {
                onStopped()
                showFlashKey(FlashKey.SUB_STOPPED)
            }.onFailure {
                showFlash(it.message ?: "Failed to stop subscription.", isError = true)
            }
        }
    }

    fun buildBackupJson(data: PosDashboardData): String =
        repository.buildBackupJson(data.config, data.products, data.invoices, data.expenses, data.debts)

    fun restoreBackup(data: PosDashboardData, jsonText: String) {
        viewModelScope.launch {
            _draft.update { it.copy(isBusy = true) }
            repository.restoreFromBackup(
                userId = currentUserId,
                currentProducts = data.products,
                currentInvoices = data.invoices,
                currentExpenses = data.expenses,
                currentDebts = data.debts,
                backupJson = jsonText
            ).onSuccess {
                _draft.update {
                    it.copy(
                        isBusy = false,
                        cart = emptyList(),
                        selectedProductId = "",
                        flashBanner = FlashBanner(key = FlashKey.BACKUP_RESTORED, arg1 = PosConstants.MAX_PRODUCTS.toString())
                    )
                }
            }.onFailure { err ->
                _draft.update {
                    it.copy(
                        isBusy = false,
                        flashBanner = FlashBanner(
                            text = err.message.orEmpty(),
                            isError = true,
                            key = if (err.message.isNullOrBlank()) FlashKey.INVALID_BACKUP_FILE else null
                        )
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "PosViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
