package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CartItem
import com.example.model.Debt
import com.example.model.Expense
import com.example.model.GroceryCatalog
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.PosConstants
import com.example.model.Product
import com.example.model.StoreConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

class PosRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val isOnline: () -> Boolean = { true }
) : PosDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private suspend fun awaitWrite(task: Task<*>) {
        // When offline, Firestore persists writes locally immediately and updates snapshots()
        // via latency compensation, syncing automatically when connectivity returns.
        if (!isOnline()) return
        withTimeoutOrNull(WRITE_TIMEOUT_MS) {
            task.await()
        }
    }

    private suspend fun configExists(ref: DocumentReference): Boolean {
        if (!isOnline()) {
            return try {
                ref.get(Source.CACHE).await().exists()
            } catch (_: Exception) {
                false
            }
        }
        return try {
            val snap = withTimeoutOrNull(READ_TIMEOUT_MS) {
                ref.get().await()
            }
            if (snap != null) {
                snap.exists()
            } else {
                try {
                    ref.get(Source.CACHE).await().exists()
                } catch (_: Exception) {
                    false
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            try {
                ref.get(Source.CACHE).await().exists()
            } catch (_: Exception) {
                false
            }
        }
    }

    private companion object {
        const val READ_TIMEOUT_MS = 3_500L
        const val WRITE_TIMEOUT_MS = 3_500L
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun configDoc(uid: String) = userDoc(uid).collection("config").document("main")
    private fun productsCol(uid: String) = userDoc(uid).collection("products")
    private fun invoicesCol(uid: String) = userDoc(uid).collection("invoices")
    private fun expensesCol(uid: String) = userDoc(uid).collection("expenses")
    private fun debtsCol(uid: String) = userDoc(uid).collection("debts")

    private fun <T> handleStreamError(flow: Flow<T>, operationType: OperationType, path: String, uid: String): Flow<T> =
        flow.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }

    override fun observeStoreConfig(userId: String): Flow<StoreConfig> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = configDoc(uid)
        emitAll(
            handleStreamError(
                docRef.snapshots().map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(StoreConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: StoreConfig(userId = uid)
                    } else {
                        StoreConfig(userId = uid)
                    }
                },
                OperationType.GET,
                docRef.path,
                uid
            )
        )
    }

    override fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = productsCol(uid)
        emitAll(
            handleStreamError(
                colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .take(PosConstants.MAX_PRODUCTS)
                    },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    override fun observeInvoices(userId: String): Flow<List<Invoice>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = invoicesCol(uid)
        emitAll(
            handleStreamError(
                colRef.orderBy("ts", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(Invoice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    override fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = expensesCol(uid)
        emitAll(
            handleStreamError(
                colRef.orderBy("ts", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    override fun observeDebts(userId: String): Flow<List<Debt>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = debtsCol(uid)
        emitAll(
            handleStreamError(
                colRef.orderBy("ts", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(Debt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    private fun defaultConfigMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "storeName" to PosConstants.BRAND_NAME,
        "address" to "",
        "phone" to "",
        "currency" to "$",
        "invoiceSeq" to 0L,
        "trialUsed" to false,
        "subActive" to false,
        "subDays" to 0L,
        "subExpiresAt" to 0L,
        "subPlan" to "",
        "subNote" to "Subscription inactive",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private suspend fun ensureConfigDocument(uid: String) {
        val ref = configDoc(uid)
        if (!configExists(ref)) {
            awaitWrite(ref.set(defaultConfigMap(uid)))
        }
    }

    override suspend fun saveSettings(
        userId: String,
        storeName: String,
        address: String,
        phone: String,
        currency: String
    ): Result<Unit> {
        val path = "users/$userId/config/main"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = storeName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Organization name is required." }
            val cleanAddress = address.trim().take(160)
            val cleanPhone = phone.trim().take(40)
            val cleanCurrency = currency.trim().ifEmpty { "$" }.take(12)

            val ref = configDoc(uid)
            if (!configExists(ref)) {
                awaitWrite(
                    ref.set(
                        defaultConfigMap(uid).toMutableMap().apply {
                            put("storeName", cleanName)
                            put("address", cleanAddress)
                            put("phone", cleanPhone)
                            put("currency", cleanCurrency)
                        }
                    )
                )
            } else {
                awaitWrite(
                    ref.update(
                        mapOf(
                            "storeName" to cleanName,
                            "address" to cleanAddress,
                            "phone" to cleanPhone,
                            "currency" to cleanCurrency,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateSubscription(
        userId: String,
        trialUsed: Boolean,
        active: Boolean,
        days: Long,
        expiresAt: Long,
        plan: String,
        note: String
    ): Result<Unit> {
        val path = "users/$userId/config/main"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeDays = max(0L, days)
            val safeExp = max(0L, expiresAt)
            val safePlan = plan.take(32)
            val safeNote = note.take(120)

            val ref = configDoc(uid)
            if (!configExists(ref)) {
                awaitWrite(
                    ref.set(
                        defaultConfigMap(uid).toMutableMap().apply {
                            put("trialUsed", trialUsed)
                            put("subActive", active)
                            put("subDays", safeDays)
                            put("subExpiresAt", safeExp)
                            put("subPlan", safePlan)
                            put("subNote", safeNote)
                        }
                    )
                )
            } else {
                awaitWrite(
                    ref.update(
                        mapOf(
                            "trialUsed" to trialUsed,
                            "subActive" to active,
                            "subDays" to safeDays,
                            "subExpiresAt" to safeExp,
                            "subPlan" to safePlan,
                            "subNote" to safeNote,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addProduct(
        userId: String,
        name: String,
        cat: String,
        cost: Double,
        price: Double,
        stock: Long
    ): Result<Unit> {
        val path = "users/$userId/products"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Product name is required." }
            val cleanCat = cat.trim().ifEmpty { "Groceries" }.take(60)
            val safeCost = max(0.0, cost)
            val safePrice = max(0.0, price)
            val safeStock = max(0L, stock)

            val docRef = productsCol(uid).document()
            awaitWrite(
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "cat" to cleanCat,
                        "cost" to safeCost,
                        "price" to safePrice,
                        "stock" to safeStock,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        val path = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(productId.isNotBlank())
            awaitWrite(productsCol(uid).document(productId).delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAllProducts(userId: String, productIds: List<String>): Result<Unit> {
        val path = "users/$userId/products"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            if (productIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            productIds.forEach { id ->
                if (id.isNotBlank()) batch.delete(productsCol(uid).document(id))
            }
            awaitWrite(batch.commit())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun loadGroceryPreset(userId: String, currentProducts: List<Product>): Result<Int> {
        val path = "users/$userId/products"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            if (currentProducts.size >= PosConstants.MAX_PRODUCTS) {
                return Result.failure(IllegalStateException("Maximum limit of ${PosConstants.MAX_PRODUCTS} products reached."))
            }
            val batch = db.batch()
            val byName = currentProducts.associateBy { it.name }
            var currentCount = currentProducts.size
            var added = 0

            GroceryCatalog.ITEMS.forEach { item ->
                val existing = byName[item.name]
                if (existing != null) {
                    val newStock = max(0L, existing.stock) + item.stock
                    batch.update(
                        productsCol(uid).document(existing.id),
                        mapOf(
                            "stock" to newStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (currentCount < PosConstants.MAX_PRODUCTS) {
                    val newDoc = productsCol(uid).document()
                    batch.set(
                        newDoc,
                        mapOf(
                            "userId" to uid,
                            "name" to item.name,
                            "cat" to item.cat,
                            "cost" to item.cost,
                            "price" to item.price,
                            "stock" to item.stock,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    currentCount++
                    added++
                }
            }
            awaitWrite(batch.commit())
            Result.success(added)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun issueInvoice(
        userId: String,
        config: StoreConfig,
        cart: List<CartItem>,
        products: List<Product>,
        discount: Double
    ): Result<Invoice> {
        val path = "users/$userId/invoices"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cart.isNotEmpty()) { "Select a product and add it to the invoice first." }

            ensureConfigDocument(uid)
            val nowMs = System.currentTimeMillis()
            val dateStr = SimpleDateFormat("M/d/yyyy", Locale.US).format(Date(nowMs))
            val nextNo = config.invoiceSeq + 1L
            val subtotal = cart.sumOf { it.price * max(1L, it.qty) }
            val safeDiscount = discount.coerceIn(0.0, subtotal)
            val netDue = max(0.0, subtotal - safeDiscount)
            val lineItems = cart.take(50).map { c ->
                mapOf(
                    "id" to c.productId,
                    "name" to c.name,
                    "price" to c.price,
                    "cost" to c.cost,
                    "qty" to max(1L, c.qty)
                )
            }

            val invDocRef = invoicesCol(uid).document()
            val batch = db.batch()
            batch.set(
                invDocRef,
                mapOf(
                    "userId" to uid,
                    "no" to nextNo,
                    "dateStr" to dateStr,
                    "ts" to nowMs,
                    "items" to lineItems,
                    "subtotal" to subtotal,
                    "discount" to safeDiscount,
                    "total" to netDue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                configDoc(uid),
                mapOf(
                    "invoiceSeq" to nextNo,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val productById = products.associateBy { it.id }
            cart.forEach { item ->
                val prod = productById[item.productId]
                if (prod != null && prod.id.isNotBlank()) {
                    val newStock = max(0L, prod.stock - max(1L, item.qty))
                    batch.update(
                        productsCol(uid).document(prod.id),
                        mapOf(
                            "stock" to newStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            awaitWrite(batch.commit())

            val issued = Invoice(
                id = invDocRef.id,
                userId = uid,
                no = nextNo,
                dateStr = dateStr,
                ts = nowMs,
                items = cart.take(50).map {
                    InvoiceLineItem(it.productId, it.name, it.price, it.cost, max(1L, it.qty))
                },
                subtotal = subtotal,
                discount = safeDiscount,
                total = netDue
            )
            Result.success(issued)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun resetSales(userId: String, invoiceIds: List<String>): Result<Unit> {
        val path = "users/$userId/invoices"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            ensureConfigDocument(uid)
            val chunks = invoiceIds.filter { it.isNotBlank() }.chunked(400)
            if (chunks.isEmpty()) {
                awaitWrite(
                    configDoc(uid).update(
                        mapOf("invoiceSeq" to 0L, "updatedAt" to FieldValue.serverTimestamp())
                    )
                )
                return Result.success(Unit)
            }
            chunks.forEachIndexed { idx, chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(invoicesCol(uid).document(id)) }
                if (idx == chunks.lastIndex) {
                    batch.update(
                        configDoc(uid),
                        mapOf("invoiceSeq" to 0L, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                awaitWrite(batch.commit())
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addExpense(userId: String, title: String, amount: Double): Result<Unit> {
        val path = "users/$userId/expenses"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Description is required." }
            val safeAmount = max(0.0, amount)
            awaitWrite(
                expensesCol(uid).document().set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "amount" to safeAmount,
                        "ts" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        val path = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(expenseId.isNotBlank())
            awaitWrite(expensesCol(uid).document(expenseId).delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addDebt(userId: String, name: String, amount: Double): Result<Unit> {
        val path = "users/$userId/debts"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Name is required." }
            val safeAmount = max(0.0, amount)
            awaitWrite(
                debtsCol(uid).document().set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "amount" to safeAmount,
                        "ts" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteDebt(userId: String, debtId: String): Result<Unit> {
        val path = "users/$userId/debts/$debtId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(debtId.isNotBlank())
            awaitWrite(debtsCol(uid).document(debtId).delete())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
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
                        inv.items.forEach { it ->
                            put(JSONObject().apply {
                                put("id", it.id)
                                put("name", it.name)
                                put("price", it.price)
                                put("cost", it.cost)
                                put("qty", it.qty)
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
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val root = JSONObject(backupJson)
            if (root.optString("app") != "thiqah_pos") {
                return Result.failure(IllegalArgumentException("Invalid file. Select a JSON backup created by Trust POS."))
            }
            val data = root.optJSONObject("data")
                ?: return Result.failure(IllegalArgumentException("Missing data payload in backup file."))
            val prodArr = data.optJSONArray("products")
                ?: return Result.failure(IllegalArgumentException("Invalid products array in backup."))
            val invArr = data.optJSONArray("invoices")
                ?: return Result.failure(IllegalArgumentException("Invalid invoices array in backup."))
            val expArr = data.optJSONArray("expenses") ?: JSONArray()
            val debtArr = data.optJSONArray("debts") ?: JSONArray()

            ensureConfigDocument(uid)

            // Delete existing records in chunks
            val deletes = buildList {
                currentProducts.forEach { if (it.id.isNotBlank()) add(productsCol(uid).document(it.id)) }
                currentInvoices.forEach { if (it.id.isNotBlank()) add(invoicesCol(uid).document(it.id)) }
                currentExpenses.forEach { if (it.id.isNotBlank()) add(expensesCol(uid).document(it.id)) }
                currentDebts.forEach { if (it.id.isNotBlank()) add(debtsCol(uid).document(it.id)) }
            }
            deletes.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { b.delete(it) }
                awaitWrite(b.commit())
            }

            // Prepare new records (preserving subscription fields in config!)
            val storeName = data.optString("storeName", PosConstants.BRAND_NAME).trim().let {
                if (it.isEmpty() || it.equals("Organization Name", ignoreCase = true) || it == "اسم المؤسسة") PosConstants.BRAND_NAME else it
            }.take(80)
            val address = data.optString("address", "").trim().take(160)
            val phone = data.optString("phone", "").trim().take(40)
            val currency = data.optString("currency", "$").trim().ifEmpty { "$" }.take(12)

            var maxNo = 0L
            val writeOps = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            val maxProdCount = minOf(prodArr.length(), PosConstants.MAX_PRODUCTS)
            for (i in 0 until maxProdCount) {
                val pObj = prodArr.optJSONObject(i) ?: continue
                val pName = pObj.optString("name", "").trim().take(100)
                if (pName.isEmpty()) continue
                val pCat = pObj.optString("cat", "Groceries").trim().ifEmpty { "Groceries" }.take(60)
                writeOps += productsCol(uid).document() to mapOf(
                    "userId" to uid,
                    "name" to pName,
                    "cat" to pCat,
                    "cost" to max(0.0, pObj.optDouble("cost", 0.0)),
                    "price" to max(0.0, pObj.optDouble("price", 0.0)),
                    "stock" to max(0L, pObj.optLong("stock", 0L)),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            for (i in 0 until invArr.length()) {
                val iObj = invArr.optJSONObject(i) ?: continue
                val rawNo = iObj.optLong("no", 0L)
                val assignedNo = if (rawNo > 0L) rawNo else (maxNo + 1L)
                if (assignedNo > maxNo) maxNo = assignedNo

                val itemsJson = iObj.optJSONArray("items") ?: JSONArray()
                val itemsList = mutableListOf<Map<String, Any>>()
                for (j in 0 until minOf(itemsJson.length(), 50)) {
                    val itObj = itemsJson.optJSONObject(j) ?: continue
                    itemsList += mapOf(
                        "id" to itObj.optString("id", ""),
                        "name" to itObj.optString("name", "Item"),
                        "price" to max(0.0, itObj.optDouble("price", 0.0)),
                        "cost" to max(0.0, itObj.optDouble("cost", 0.0)),
                        "qty" to max(1L, itObj.optLong("qty", 1L))
                    )
                }
                if (itemsList.isEmpty()) continue

                val dateStr = iObj.optString("date", iObj.optString("dateStr", "")).trim().ifEmpty {
                    SimpleDateFormat("M/d/yyyy", Locale.US).format(Date())
                }.take(40)
                val ts = max(0L, iObj.optLong("ts", System.currentTimeMillis()))

                writeOps += invoicesCol(uid).document() to mapOf(
                    "userId" to uid,
                    "no" to assignedNo,
                    "dateStr" to dateStr,
                    "ts" to ts,
                    "items" to itemsList,
                    "subtotal" to max(0.0, iObj.optDouble("subtotal", 0.0)),
                    "discount" to max(0.0, iObj.optDouble("discount", 0.0)),
                    "total" to max(0.0, iObj.optDouble("total", 0.0)),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            for (i in 0 until expArr.length()) {
                val eObj = expArr.optJSONObject(i) ?: continue
                val title = eObj.optString("title", "").trim().take(120)
                if (title.isEmpty()) continue
                writeOps += expensesCol(uid).document() to mapOf(
                    "userId" to uid,
                    "title" to title,
                    "amount" to max(0.0, eObj.optDouble("amount", 0.0)),
                    "ts" to max(0L, eObj.optLong("ts", System.currentTimeMillis())),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            for (i in 0 until debtArr.length()) {
                val dObj = debtArr.optJSONObject(i) ?: continue
                val name = dObj.optString("name", "").trim().take(120)
                if (name.isEmpty()) continue
                writeOps += debtsCol(uid).document() to mapOf(
                    "userId" to uid,
                    "name" to name,
                    "amount" to max(0.0, dObj.optDouble("amount", 0.0)),
                    "ts" to max(0L, dObj.optLong("ts", System.currentTimeMillis())),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            writeOps.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { (ref, payload) -> b.set(ref, payload) }
                awaitWrite(b.commit())
            }

            awaitWrite(
                configDoc(uid).update(
                    mapOf(
                        "storeName" to storeName,
                        "address" to address,
                        "phone" to phone,
                        "currency" to currency,
                        "invoiceSeq" to maxNo,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
