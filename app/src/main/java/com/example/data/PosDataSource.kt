package com.example.data

import com.example.model.CartItem
import com.example.model.Debt
import com.example.model.Expense
import com.example.model.Invoice
import com.example.model.Product
import com.example.model.StoreConfig
import kotlinx.coroutines.flow.Flow

interface PosDataSource {
    fun observeStoreConfig(userId: String): Flow<StoreConfig>
    fun observeProducts(userId: String): Flow<List<Product>>
    fun observeInvoices(userId: String): Flow<List<Invoice>>
    fun observeExpenses(userId: String): Flow<List<Expense>>
    fun observeDebts(userId: String): Flow<List<Debt>>

    suspend fun saveSettings(
        userId: String,
        storeName: String,
        address: String,
        phone: String,
        currency: String
    ): Result<Unit>

    suspend fun updateSubscription(
        userId: String,
        trialUsed: Boolean,
        active: Boolean,
        days: Long,
        expiresAt: Long,
        plan: String,
        note: String
    ): Result<Unit>

    suspend fun addProduct(
        userId: String,
        name: String,
        cat: String,
        cost: Double,
        price: Double,
        stock: Long
    ): Result<Unit>

    suspend fun deleteProduct(userId: String, productId: String): Result<Unit>
    suspend fun deleteAllProducts(userId: String, productIds: List<String>): Result<Unit>
    suspend fun loadGroceryPreset(userId: String, currentProducts: List<Product>): Result<Int>

    suspend fun issueInvoice(
        userId: String,
        config: StoreConfig,
        cart: List<CartItem>,
        products: List<Product>,
        discount: Double
    ): Result<Invoice>

    suspend fun resetSales(userId: String, invoiceIds: List<String>): Result<Unit>

    suspend fun addExpense(userId: String, title: String, amount: Double): Result<Unit>
    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit>

    suspend fun addDebt(userId: String, name: String, amount: Double): Result<Unit>
    suspend fun deleteDebt(userId: String, debtId: String): Result<Unit>

    fun buildBackupJson(
        config: StoreConfig,
        products: List<Product>,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        debts: List<Debt>
    ): String

    suspend fun restoreFromBackup(
        userId: String,
        currentProducts: List<Product>,
        currentInvoices: List<Invoice>,
        currentExpenses: List<Expense>,
        currentDebts: List<Debt>,
        backupJson: String
    ): Result<Unit>
}
