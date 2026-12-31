package com.example.data

import android.content.Context
import com.example.model.CartItem
import com.example.model.Debt
import com.example.model.Expense
import com.example.model.GroceryCatalog
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.PosConstants
import com.example.model.Product
import com.example.model.StoreConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max

/**
 * On-device persistent POS storage used when the user chooses Local Mode (no Google Sign-In).
 * Never calls Firebase Auth or Firestore — all data stays strictly on this device.
 */
class LocalPosRepository(context: Context) : PosDataSource {

    private data class Snapshot(
        val config: StoreConfig = StoreConfig(id = "main", userId = LOCAL_USER_ID),
        val products: List<Product> = emptyList(),
        val invoices: List<Invoice> = emptyList(),
        val expenses: List<Expense> = emptyList(),
        val debts: List<Debt> = emptyList()
    )

    private val storageFile = File(context.applicationContext.filesDir, FILE_NAME)
    private val mutex = Mutex()
    private val state = MutableStateFlow(loadFromDisk())

    override fun observeStoreConfig(userId: String): Flow<StoreConfig> = state.map { it.config }
    override fun observeProducts(userId: String): Flow<List<Product>> = state.map { it.products }
    override fun observeInvoices(userId: String): Flow<List<Invoice>> = state.map { it.invoices }
    override fun observeExpenses(userId: String): Flow<List<Expense>> = state.map { it.expenses }
    override fun observeDebts(userId: String): Flow<List<Debt>> = state.map { it.debts }

    private suspend fun mutate(transform: (Snapshot) -> Snapshot) {
        mutex.withLock {
            val next = transform(state.value)
            state.value = next
            withContext(Dispatchers.IO) {
                saveToDisk(next)
            }
        }
    }

    override suspend fun saveSettings(
        userId: String,
        storeName: String,
        address: String,
        phone: String,
        currency: String
    ): Result<Unit> = runCatching {
        val cleanName = storeName.trim().take(80)
        require(cleanName.isNotEmpty()) { "Organization name is required." }
        val cleanAddress = address.trim().take(160)
        val cleanPhone = phone.trim().take(40)
        val cleanCurrency = currency.trim().ifEmpty { "$" }.take(12)
        mutate { s ->
            s.copy(
                config = s.config.copy(
                    storeName = cleanName,
                    address = cleanAddress,
                    phone = cleanPhone,
                    currency = cleanCurrency
                )
            )
        }
    }

    fun saveBusinessProfile(
        ownerName: String,
        businessName: String,
        phone: String,
        city: String,
        birthDate: String
    ) {
        val cleanOwner = ownerName.trim().take(100)
        val cleanBusiness = businessName.trim().take(80)
        val cleanPhone = phone.trim().take(40)
        val cleanCity = city.trim().take(160)
        val cleanDob = birthDate.trim().take(32)
        val current = state.value
        val updated = current.copy(
            config = current.config.copy(
                storeName = cleanBusiness,
                address = cleanCity,
                phone = cleanPhone,
                ownerName = cleanOwner,
                birthDate = cleanDob
            )
        )
        state.value = updated
        saveToDisk(updated)
    }

    override suspend fun updateSubscription(
        userId: String,
        trialUsed: Boolean,
        active: Boolean,
        days: Long,
        expiresAt: Long,
        plan: String,
        note: String
    ): Result<Unit> = runCatching {
        mutate { s ->
            s.copy(
                config = s.config.copy(
                    trialUsed = trialUsed,
                    subActive = active,
                    subDays = max(0L, days),
                    subExpiresAt = max(0L, expiresAt),
                    subPlan = plan.take(32),
                    subNote = note.take(120)
                )
            )
        }
    }

    override suspend fun addProduct(
        userId: String,
        name: String,
        cat: String,
        cost: Double,
        price: Double,
        stock: Long
    ): Result<Unit> = runCatching {
        val cleanName = name.trim().take(100)
        require(cleanName.isNotEmpty()) { "Product name is required." }
        val cleanCat = cat.trim().ifEmpty { "Groceries" }.take(60)
        mutate { s ->
            check(s.products.size < PosConstants.MAX_PRODUCTS) {
                "Maximum limit of ${PosConstants.MAX_PRODUCTS} products reached."
            }
            val added = Product(
                id = newId("prod"),
                userId = LOCAL_USER_ID,
                name = cleanName,
                cat = cleanCat,
                cost = max(0.0, cost),
                price = max(0.0, price),
                stock = max(0L, stock)
            )
            s.copy(products = listOf(added) + s.products)
        }
    }

    override suspend fun deleteProduct(userId: String, productId: String): Result<Unit> = runCatching {
        mutate { s -> s.copy(products = s.products.filterNot { it.id == productId }) }
    }

    override suspend fun deleteAllProducts(userId: String, productIds: List<String>): Result<Unit> = runCatching {
        mutate { s -> s.copy(products = emptyList()) }
    }

    override suspend fun loadGroceryPreset(userId: String, currentProducts: List<Product>): Result<Int> = runCatching {
        var addedCount = 0
        mutate { s ->
            check(s.products.size < PosConstants.MAX_PRODUCTS) {
                "Maximum limit of ${PosConstants.MAX_PRODUCTS} products reached."
            }
            val mutable = s.products.toMutableList()
            GroceryCatalog.ITEMS.forEach { item ->
                val idx = mutable.indexOfFirst { it.name == item.name }
                if (idx >= 0) {
                    val existing = mutable[idx]
                    mutable[idx] = existing.copy(stock = max(0L, existing.stock) + item.stock)
                } else if (mutable.size < PosConstants.MAX_PRODUCTS) {
                    mutable.add(
                        0,
                        Product(
                            id = newId("prod"),
                            userId = LOCAL_USER_ID,
                            name = item.name,
                            cat = item.cat,
                            cost = item.cost,
                            price = item.price,
                            stock = item.stock
                        )
                    )
                    addedCount++
                }
            }
            s.copy(products = mutable)
        }
        addedCount
    }

    override suspend fun issueInvoice(
        userId: String,
        config: StoreConfig,
        cart: List<CartItem>,
        products: List<Product>,
        discount: Double
    ): Result<Invoice> = runCatching {
        require(cart.isNotEmpty()) { "Select a product and add it to the invoice first." }
        val nowMs = System.currentTimeMillis()
        val dateStr = SimpleDateFormat("M/d/yyyy", Locale.US).format(Date(nowMs))
        val subtotal = cart.sumOf { it.price * max(1L, it.qty) }
        val safeDiscount = discount.coerceIn(0.0, subtotal)
        val netDue = max(0.0, subtotal - safeDiscount)
        val items = cart.take(50).map {
            InvoiceLineItem(it.productId, it.name, it.price, it.cost, max(1L, it.qty))
        }
        val qtyById = cart.associateBy({ it.productId }, { max(1L, it.qty) })
        var issuedInvoice: Invoice? = null

        mutate { s ->
            val nextNo = s.config.invoiceSeq + 1L
            val inv = Invoice(
                id = newId("inv"),
                userId = LOCAL_USER_ID,
                no = nextNo,
                dateStr = dateStr,
                ts = nowMs,
                items = items,
                subtotal = subtotal,
                discount = safeDiscount,
                total = netDue
            )
            issuedInvoice = inv
            val updatedProducts = s.products.map { p ->
                val sold = qtyById[p.id] ?: 0L
                if (sold > 0L) p.copy(stock = max(0L, p.stock - sold)) else p
            }
            s.copy(
                config = s.config.copy(invoiceSeq = nextNo),
                products = updatedProducts,
                invoices = listOf(inv) + s.invoices
            )
        }
        checkNotNull(issuedInvoice)
    }

    override suspend fun resetSales(userId: String, invoiceIds: List<String>): Result<Unit> = runCatching {
        mutate { s ->
            s.copy(
                config = s.config.copy(invoiceSeq = 0L),
                invoices = emptyList()
            )
        }
    }

    override suspend fun addExpense(userId: String, title: String, amount: Double): Result<Unit> = runCatching {
        val clean = title.trim().take(120)
        require(clean.isNotEmpty()) { "Description is required." }
        mutate { s ->
            val exp = Expense(
                id = newId("exp"),
                userId = LOCAL_USER_ID,
                title = clean,
                amount = max(0.0, amount),
                ts = System.currentTimeMillis()
            )
            s.copy(expenses = listOf(exp) + s.expenses)
        }
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> = runCatching {
        mutate { s -> s.copy(expenses = s.expenses.filterNot { it.id == expenseId }) }
    }

    override suspend fun addDebt(userId: String, name: String, amount: Double): Result<Unit> = runCatching {
        val clean = name.trim().take(120)
        require(clean.isNotEmpty()) { "Name is required." }
        mutate { s ->
            val debt = Debt(
                id = newId("debt"),
                userId = LOCAL_USER_ID,
                name = clean,
                amount = max(0.0, amount),
                ts = System.currentTimeMillis()
            )
            s.copy(debts = listOf(debt) + s.debts)
        }
    }

    override suspend fun deleteDebt(userId: String, debtId: String): Result<Unit> = runCatching {
        mutate { s -> s.copy(debts = s.debts.filterNot { it.id == debtId }) }
    }

    override fun buildBackupJson(
        config: StoreConfig,
        products: List<Product>,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        debts: List<Debt>
    ): String {
        val productsArr = JSONArray().apply {
            products.take(PosConstants.MAX_PRODUCTS).forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("cat", p.cat)
                    put("cost", p.cost)
                    put("price", p.price)
                    put("stock", p.stock)
                })
            }
        }
        val invoicesArr = JSONArray().apply {
            invoices.forEach { inv ->
                put(JSONObject().apply {
                    put("id", inv.id)
                    put("no", inv.no)
                    put("date", inv.dateStr)
                    put("ts", inv.ts)
                    put("subtotal", inv.subtotal)
                    put("discount", inv.discount)
                    put("total", inv.total)
                    put("items", JSONArray().apply {
                        inv.items.forEach { item ->
                            put(JSONObject().apply {
                                put("id", item.id)
                                put("name", item.name)
                                put("price", item.price)
                                put("cost", item.cost)
                                put("qty", item.qty)
                            })
                        }
                    })
                })
            }
        }
        val expensesArr = JSONArray().apply {
            expenses.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("amount", e.amount)
                    put("ts", e.ts)
                })
            }
        }
        val debtsArr = JSONArray().apply {
            debts.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("amount", d.amount)
                    put("ts", d.ts)
                })
            }
        }
        return JSONObject().apply {
            put("app", "thiqah_pos")
            put("version", 1)
            put("createdAt", System.currentTimeMillis())
            put("data", JSONObject().apply {
                put("storeName", config.storeName)
                put("address", config.address)
                put("phone", config.phone)
                put("currency", config.currency)
                put("products", productsArr)
                put("invoices", invoicesArr)
                put("expenses", expensesArr)
                put("debts", debtsArr)
            })
        }.toString(2)
    }

    override suspend fun restoreFromBackup(
        userId: String,
        currentProducts: List<Product>,
        currentInvoices: List<Invoice>,
        currentExpenses: List<Expense>,
        currentDebts: List<Debt>,
        backupJson: String
    ): Result<Unit> = runCatching {
        val root = JSONObject(backupJson)
        require(root.optString("app") == "thiqah_pos") {
            "Invalid file. Select a JSON backup created by Trust POS."
        }
        val data = root.optJSONObject("data") ?: error("Missing data payload in backup file.")
        val prodArr = data.optJSONArray("products") ?: error("Invalid products array in backup.")
        val invArr = data.optJSONArray("invoices") ?: error("Invalid invoices array in backup.")
        val expArr = data.optJSONArray("expenses") ?: JSONArray()
        val debtArr = data.optJSONArray("debts") ?: JSONArray()

        val products = buildList {
            for (i in 0 until minOf(prodArr.length(), PosConstants.MAX_PRODUCTS)) {
                val p = prodArr.optJSONObject(i) ?: continue
                val name = p.optString("name", "").trim().take(100)
                if (name.isEmpty()) continue
                add(
                    Product(
                        id = p.optString("id").ifBlank { newId("prod") },
                        userId = LOCAL_USER_ID,
                        name = name,
                        cat = p.optString("cat", "Groceries").trim().ifEmpty { "Groceries" }.take(60),
                        cost = max(0.0, p.optDouble("cost", 0.0)),
                        price = max(0.0, p.optDouble("price", 0.0)),
                        stock = max(0L, p.optLong("stock", 0L))
                    )
                )
            }
        }

        var maxNo = 0L
        val invoices = buildList {
            for (i in 0 until invArr.length()) {
                val o = invArr.optJSONObject(i) ?: continue
                val rawNo = o.optLong("no", 0L)
                val assignedNo = if (rawNo > 0L) rawNo else (maxNo + 1L)
                if (assignedNo > maxNo) maxNo = assignedNo
                val itemsJson = o.optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (j in 0 until minOf(itemsJson.length(), 50)) {
                        val itObj = itemsJson.optJSONObject(j) ?: continue
                        add(
                            InvoiceLineItem(
                                id = itObj.optString("id", ""),
                                name = itObj.optString("name", "Item"),
                                price = max(0.0, itObj.optDouble("price", 0.0)),
                                cost = max(0.0, itObj.optDouble("cost", 0.0)),
                                qty = max(1L, itObj.optLong("qty", 1L))
                            )
                        )
                    }
                }
                if (items.isEmpty()) continue
                add(
                    Invoice(
                        id = o.optString("id").ifBlank { newId("inv") },
                        userId = LOCAL_USER_ID,
                        no = assignedNo,
                        dateStr = o.optString("date", o.optString("dateStr", "")).trim().ifEmpty {
                            SimpleDateFormat("M/d/yyyy", Locale.US).format(Date())
                        }.take(40),
                        ts = max(0L, o.optLong("ts", System.currentTimeMillis())),
                        items = items,
                        subtotal = max(0.0, o.optDouble("subtotal", 0.0)),
                        discount = max(0.0, o.optDouble("discount", 0.0)),
                        total = max(0.0, o.optDouble("total", 0.0))
                    )
                )
            }
        }

        val expenses = buildList {
            for (i in 0 until expArr.length()) {
                val o = expArr.optJSONObject(i) ?: continue
                val title = o.optString("title", "").trim().take(120)
                if (title.isEmpty()) continue
                add(
                    Expense(
                        id = o.optString("id").ifBlank { newId("exp") },
                        userId = LOCAL_USER_ID,
                        title = title,
                        amount = max(0.0, o.optDouble("amount", 0.0)),
                        ts = max(0L, o.optLong("ts", System.currentTimeMillis()))
                    )
                )
            }
        }

        val debts = buildList {
            for (i in 0 until debtArr.length()) {
                val o = debtArr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim().take(120)
                if (name.isEmpty()) continue
                add(
                    Debt(
                        id = o.optString("id").ifBlank { newId("debt") },
                        userId = LOCAL_USER_ID,
                        name = name,
                        amount = max(0.0, o.optDouble("amount", 0.0)),
                        ts = max(0L, o.optLong("ts", System.currentTimeMillis()))
                    )
                )
            }
        }

        val storeName = data.optString("storeName", PosConstants.BRAND_NAME).trim().let {
            if (it.isEmpty() || it.equals("Organization Name", ignoreCase = true) || it == "اسم المؤسسة") PosConstants.BRAND_NAME else it
        }.take(80)

        mutate { s ->
            s.copy(
                config = s.config.copy(
                    storeName = storeName,
                    address = data.optString("address", "").trim().take(160),
                    phone = data.optString("phone", "").trim().take(40),
                    currency = data.optString("currency", "$").trim().ifEmpty { "$" }.take(12),
                    invoiceSeq = maxNo
                ),
                products = products,
                invoices = invoices,
                expenses = expenses,
                debts = debts
            )
        }
    }

    private fun loadFromDisk(): Snapshot {
        if (!storageFile.exists()) return Snapshot()
        return try {
            val root = JSONObject(storageFile.readText(Charsets.UTF_8))
            val c = root.optJSONObject("config")
            val config = if (c != null) {
                StoreConfig(
                    id = "main",
                    userId = LOCAL_USER_ID,
                    storeName = c.optString("storeName", PosConstants.BRAND_NAME),
                    address = c.optString("address", ""),
                    phone = c.optString("phone", ""),
                    currency = c.optString("currency", "$"),
                    invoiceSeq = c.optLong("invoiceSeq", 0L),
                    trialUsed = c.optBoolean("trialUsed", false),
                    subActive = c.optBoolean("subActive", false),
                    subDays = c.optLong("subDays", 0L),
                    subExpiresAt = c.optLong("subExpiresAt", 0L),
                    subPlan = c.optString("subPlan", ""),
                    subNote = c.optString("subNote", "Subscription inactive"),
                    ownerName = c.optString("ownerName", ""),
                    birthDate = c.optString("birthDate", "")
                )
            } else {
                StoreConfig(id = "main", userId = LOCAL_USER_ID)
            }

            val productsArr = root.optJSONArray("products") ?: JSONArray()
            val products = buildList {
                for (i in 0 until productsArr.length()) {
                    val o = productsArr.optJSONObject(i) ?: continue
                    add(
                        Product(
                            id = o.optString("id"),
                            userId = LOCAL_USER_ID,
                            name = o.optString("name"),
                            cat = o.optString("cat", "Groceries"),
                            cost = o.optDouble("cost", 0.0),
                            price = o.optDouble("price", 0.0),
                            stock = o.optLong("stock", 0L)
                        )
                    )
                }
            }

            val invoicesArr = root.optJSONArray("invoices") ?: JSONArray()
            val invoices = buildList {
                for (i in 0 until invoicesArr.length()) {
                    val o = invoicesArr.optJSONObject(i) ?: continue
                    val itemsArr = o.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val item = itemsArr.optJSONObject(j) ?: continue
                            add(
                                InvoiceLineItem(
                                    id = item.optString("id"),
                                    name = item.optString("name"),
                                    price = item.optDouble("price", 0.0),
                                    cost = item.optDouble("cost", 0.0),
                                    qty = max(1L, item.optLong("qty", 1L))
                                )
                            )
                        }
                    }
                    add(
                        Invoice(
                            id = o.optString("id"),
                            userId = LOCAL_USER_ID,
                            no = o.optLong("no", 0L),
                            dateStr = o.optString("dateStr"),
                            ts = o.optLong("ts", 0L),
                            items = items,
                            subtotal = o.optDouble("subtotal", 0.0),
                            discount = o.optDouble("discount", 0.0),
                            total = o.optDouble("total", 0.0)
                        )
                    )
                }
            }

            val expensesArr = root.optJSONArray("expenses") ?: JSONArray()
            val expenses = buildList {
                for (i in 0 until expensesArr.length()) {
                    val o = expensesArr.optJSONObject(i) ?: continue
                    add(
                        Expense(
                            id = o.optString("id"),
                            userId = LOCAL_USER_ID,
                            title = o.optString("title"),
                            amount = o.optDouble("amount", 0.0),
                            ts = o.optLong("ts", 0L)
                        )
                    )
                }
            }

            val debtsArr = root.optJSONArray("debts") ?: JSONArray()
            val debts = buildList {
                for (i in 0 until debtsArr.length()) {
                    val o = debtsArr.optJSONObject(i) ?: continue
                    add(
                        Debt(
                            id = o.optString("id"),
                            userId = LOCAL_USER_ID,
                            name = o.optString("name"),
                            amount = o.optDouble("amount", 0.0),
                            ts = o.optLong("ts", 0L)
                        )
                    )
                }
            }

            Snapshot(config, products, invoices, expenses, debts)
        } catch (_: Exception) {
            Snapshot()
        }
    }

    private fun saveToDisk(s: Snapshot) {
        val root = JSONObject().apply {
            put("config", JSONObject().apply {
                put("storeName", s.config.storeName)
                put("address", s.config.address)
                put("phone", s.config.phone)
                put("currency", s.config.currency)
                put("invoiceSeq", s.config.invoiceSeq)
                put("trialUsed", s.config.trialUsed)
                put("subActive", s.config.subActive)
                put("subDays", s.config.subDays)
                put("subExpiresAt", s.config.subExpiresAt)
                put("subPlan", s.config.subPlan)
                put("subNote", s.config.subNote)
                put("ownerName", s.config.ownerName)
                put("birthDate", s.config.birthDate)
            })
            put("products", JSONArray().apply {
                s.products.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("cat", p.cat)
                        put("cost", p.cost)
                        put("price", p.price)
                        put("stock", p.stock)
                    })
                }
            })
            put("invoices", JSONArray().apply {
                s.invoices.forEach { inv ->
                    put(JSONObject().apply {
                        put("id", inv.id)
                        put("no", inv.no)
                        put("dateStr", inv.dateStr)
                        put("ts", inv.ts)
                        put("subtotal", inv.subtotal)
                        put("discount", inv.discount)
                        put("total", inv.total)
                        put("items", JSONArray().apply {
                            inv.items.forEach { item ->
                                put(JSONObject().apply {
                                    put("id", item.id)
                                    put("name", item.name)
                                    put("price", item.price)
                                    put("cost", item.cost)
                                    put("qty", item.qty)
                                })
                            }
                        })
                    })
                }
            })
            put("expenses", JSONArray().apply {
                s.expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("amount", e.amount)
                        put("ts", e.ts)
                    })
                }
            })
            put("debts", JSONArray().apply {
                s.debts.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("name", d.name)
                        put("amount", d.amount)
                        put("ts", d.ts)
                    })
                }
            })
        }
        val tmp = File(storageFile.parentFile, "$FILE_NAME.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(storageFile)) {
            storageFile.writeText(root.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    companion object {
        const val LOCAL_USER_ID = "local_device_user"
        private const val FILE_NAME = "trust_pos_local.json"

        fun readSavedBusinessName(context: Context): String {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            if (!file.exists()) return PosConstants.BRAND_NAME
            return try {
                val root = JSONObject(file.readText(Charsets.UTF_8))
                val name = root.optJSONObject("config")?.optString("storeName", "").orEmpty().trim()
                if (name.isEmpty() || name.equals("Organization Name", ignoreCase = true) || name == "اسم المؤسسة") {
                    PosConstants.BRAND_NAME
                } else {
                    name
                }
            } catch (_: Exception) {
                PosConstants.BRAND_NAME
            }
        }
    }
}
