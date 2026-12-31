package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Currency
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

object PosConstants {
    const val BRAND_NAME = "Trust Software"
    const val MAX_PRODUCTS = 10
    val SUB_PASSWORDS = setOf("A411403751", "A41103751")
    const val STOP_SUB_PASSWORD = "A411403751"
    const val DEV_CONTACT = "+970 595108052"
    const val DEV_WHATSAPP_URL = "https://wa.me/970595108052"
    const val PRIVACY_POLICY_URL = "https://cheery-sable-a5f8df.netlify.app/"
    const val TRIAL_DAYS = 7L

    // Fill with your real iBURAQ details (never hardcode fake IBAN/Alias values).
    const val IBURAQ_ALIAS = ""
    const val IBURAQ_IBAN = ""
    const val IBURAQ_BANK_NAME = ""
    const val IBURAQ_ACCOUNT_HOLDER = BRAND_NAME
}

enum class PlanType(val key: String, val label: String, val days: Long, val priceUsd: Double) {
    MONTHLY("monthly", "Monthly", 30L, 10.0),
    YEARLY("yearly", "Yearly", 365L, 100.0)
}

enum class ReportRange(val key: String, val label: String) {
    TODAY("today", "Today"),
    WEEK("week", "Last 7 Days"),
    MONTH("month", "Last 30 Days"),
    QUARTER("quarter", "Last 3 Months"),
    YEAR("year", "This Year"),
    ALL("all", "All Time")
}

@Keep
@IgnoreExtraProperties
data class StoreConfig(
    @DocumentId val id: String = "main",
    val userId: String = "",
    val storeName: String = PosConstants.BRAND_NAME,
    val address: String = "",
    val phone: String = "",
    val currency: String = "$",
    val invoiceSeq: Long = 0L,
    val trialUsed: Boolean = false,
    val subActive: Boolean = false,
    val subDays: Long = 0L,
    val subExpiresAt: Long = 0L,
    val subPlan: String = "",
    val subNote: String = "Subscription inactive",
    val ownerName: String = "",
    val birthDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStoreName(): String {
        val clean = storeName.trim()
        return if (clean.isEmpty() || clean.equals("Organization Name", ignoreCase = true) || clean == "اسم المؤسسة") {
            PosConstants.BRAND_NAME
        } else {
            clean
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val cat: String = "Groceries",
    val cost: Double = 0.0,
    val price: Double = 0.0,
    val stock: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val cost: Double = 0.0,
    val qty: Long = 1L
)

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val no: Long = 0L,
    val dateStr: String = "",
    val ts: Long = 0L,
    val items: List<InvoiceLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedNo(): String = if (no > 0L) no.toString().padStart(4, '0') else id
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val ts: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Debt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val amount: Double = 0.0,
    val ts: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CartItem(
    val productId: String,
    val name: String,
    val price: Double,
    val cost: Double,
    val qty: Long,
    val maxStock: Long
)

data class SubscriptionStatus(
    val active: Boolean,
    val days: Long,
    val label: String,
    val reason: String,
    val expired: Boolean = false
)

data class TopProductStat(
    val name: String,
    val qty: Long,
    val revenue: Double
)

data class CategoryStat(
    val name: String,
    val qty: Long,
    val revenue: Double
)

data class MonthlySalesRow(
    val name: String,
    val count: Int,
    val sales: Double,
    val cogs: Double,
    val expenses: Double
) {
    val grossProfit: Double get() = sales - cogs
    val netProfit: Double get() = grossProfit - expenses
}

data class InventoryReport(
    val invoiceCount: Int,
    val sales: Double,
    val cogs: Double,
    val discounts: Double,
    val itemsSold: Long,
    val grossProfit: Double,
    val expenses: Double,
    val netProfit: Double,
    val stockUnits: Long,
    val stockCost: Double,
    val stockSale: Double,
    val debtTotal: Double,
    val topProducts: List<TopProductStat>,
    val categoryStats: List<CategoryStat>,
    val outOfStock: List<Product>,
    val lowStock: List<Product>
)

data class GroceryPresetItem(
    val name: String,
    val price: Double,
    val cost: Double,
    val stock: Long,
    val cat: String
)

object GroceryCatalog {
    val ITEMS: List<GroceryPresetItem> = listOf(
        GroceryPresetItem("Basmati Rice 1 kg", 8.5, 6.2, 45, "Groceries"),
        GroceryPresetItem("Egyptian Rice 1 kg", 6.5, 4.8, 50, "Groceries"),
        GroceryPresetItem("White Sugar 1 kg", 5.0, 3.7, 60, "Groceries"),
        GroceryPresetItem("White Flour 1 kg", 4.5, 3.2, 55, "Groceries"),
        GroceryPresetItem("Corn Oil 1 L", 11.0, 8.5, 40, "Groceries"),
        GroceryPresetItem("Sunflower Oil 1 L", 9.5, 7.2, 40, "Groceries"),
        GroceryPresetItem("Vegetable Ghee 1 kg", 14.0, 10.8, 25, "Groceries"),
        GroceryPresetItem("Black Tea 250 g", 9.0, 6.5, 35, "Groceries"),
        GroceryPresetItem("Ground Coffee 200 g", 12.0, 8.8, 30, "Groceries"),
        GroceryPresetItem("Red Lentils 1 kg", 7.5, 5.5, 30, "Groceries"),
        GroceryPresetItem("Whole Chickpeas 1 kg", 8.0, 5.8, 30, "Groceries"),
        GroceryPresetItem("Canned Fava Beans", 4.0, 2.6, 50, "Groceries"),
        GroceryPresetItem("Tuna Chunks in Oil", 7.5, 5.2, 45, "Groceries"),
        GroceryPresetItem("Tomato Paste 800 g", 6.0, 4.2, 40, "Groceries"),
        GroceryPresetItem("Pasta 500 g", 3.5, 2.2, 60, "Groceries"),
        GroceryPresetItem("Vermicelli 500 g", 3.5, 2.2, 50, "Groceries"),
        GroceryPresetItem("Table Salt 750 g", 2.0, 1.2, 70, "Groceries"),
        GroceryPresetItem("Table Eggs Tray (30)", 22.0, 17.5, 25, "Groceries"),
        GroceryPresetItem("Fresh Milk 1 L", 6.5, 4.8, 40, "Groceries"),
        GroceryPresetItem("Labneh 500 g", 11.0, 8.2, 25, "Groceries"),
        GroceryPresetItem("White Cheese 500 g", 12.5, 9.4, 25, "Groceries"),
        GroceryPresetItem("Butter 200 g", 8.0, 5.9, 30, "Groceries"),
        GroceryPresetItem("Instant Yeast 100 g", 4.5, 3.0, 40, "Groceries"),
        GroceryPresetItem("White Vinegar 1 L", 4.0, 2.5, 35, "Groceries"),
        GroceryPresetItem("Natural Orange Juice 1 L", 6.0, 4.0, 45, "Juices & Beverages"),
        GroceryPresetItem("Mango Juice 1 L", 6.5, 4.3, 45, "Juices & Beverages"),
        GroceryPresetItem("Apple Juice 1 L", 6.0, 4.0, 35, "Juices & Beverages"),
        GroceryPresetItem("Cocktail Juice 1 L", 6.0, 4.0, 40, "Juices & Beverages"),
        GroceryPresetItem("Mini Juice 250 ml", 2.0, 1.2, 80, "Juices & Beverages"),
        GroceryPresetItem("Soft Drink Can 330 ml", 3.0, 1.9, 90, "Juices & Beverages"),
        GroceryPresetItem("Soft Drink 1.5 L", 7.0, 4.8, 50, "Juices & Beverages"),
        GroceryPresetItem("Mineral Water 1.5 L", 2.5, 1.4, 80, "Juices & Beverages"),
        GroceryPresetItem("Small Mineral Water 500 ml", 1.5, 0.8, 100, "Juices & Beverages"),
        GroceryPresetItem("Energy Drink 250 ml", 5.0, 3.3, 40, "Juices & Beverages"),
        GroceryPresetItem("Iced Tea 500 ml", 4.5, 2.9, 35, "Juices & Beverages"),
        GroceryPresetItem("Dishwashing Liquid 1 L", 7.5, 5.0, 40, "Detergents"),
        GroceryPresetItem("Laundry Powder 2.5 kg", 24.0, 18.0, 25, "Detergents"),
        GroceryPresetItem("Laundry Gel 2 L", 22.0, 16.2, 25, "Detergents"),
        GroceryPresetItem("Floor Cleaner 1.5 L", 9.0, 6.0, 35, "Detergents"),
        GroceryPresetItem("Bleach & Disinfectant 1 L", 6.5, 4.2, 40, "Detergents"),
        GroceryPresetItem("Glass Cleaner 750 ml", 7.0, 4.5, 30, "Detergents"),
        GroceryPresetItem("Liquid Hand Soap 500 ml", 8.0, 5.2, 35, "Detergents"),
        GroceryPresetItem("Bath Soap Bar", 3.5, 2.1, 60, "Detergents"),
        GroceryPresetItem("Paper Towels Roll (6)", 12.0, 8.5, 30, "Detergents"),
        GroceryPresetItem("Facial Tissues Box", 4.5, 2.8, 45, "Detergents"),
        GroceryPresetItem("Trash Bags Roll", 5.5, 3.4, 40, "Detergents"),
        GroceryPresetItem("Dish Sponges (3)", 4.0, 2.3, 50, "Detergents")
    )
}

object PosCalculators {
    private val MONTHS = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    fun planLabel(planKey: String): String = when (planKey) {
        "trial" -> "Trial"
        PlanType.MONTHLY.key -> PlanType.MONTHLY.label
        PlanType.YEARLY.key -> PlanType.YEARLY.label
        else -> ""
    }

    fun getSubscriptionStatus(config: StoreConfig, nowMs: Long = System.currentTimeMillis()): SubscriptionStatus {
        if (!config.subActive) {
            val wasExpired = config.subNote.contains("expired", ignoreCase = true)
            return SubscriptionStatus(
                active = false,
                days = 0L,
                label = if (wasExpired) "Subscription Expired" else "Subscription Inactive",
                reason = if (wasExpired) "Subscription period has ended" else "Subscription is currently inactive",
                expired = wasExpired
            )
        }
        val remainingDays: Long = if (config.subExpiresAt > 0L) {
            val diff = config.subExpiresAt - nowMs
            if (diff <= 0L) {
                return SubscriptionStatus(
                    active = false,
                    days = 0L,
                    label = "Subscription Expired",
                    reason = "Subscription period has ended",
                    expired = true
                )
            }
            ceil(diff.toDouble() / 86_400_000.0).toLong().coerceAtLeast(1L)
        } else if (config.subDays > 0L) {
            config.subDays
        } else {
            return SubscriptionStatus(
                active = false,
                days = 0L,
                label = "Subscription Inactive",
                reason = "Subscription is currently inactive"
            )
        }
        val pn = planLabel(config.subPlan)
        val suffix = if (pn.isNotBlank()) " · $pn" else ""
        return SubscriptionStatus(
            active = true,
            days = remainingDays,
            label = "Active ($remainingDays days)$suffix",
            reason = "Active subscription"
        )
    }

    fun rangeStartMs(range: ReportRange, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return when (range) {
            ReportRange.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            ReportRange.WEEK -> nowMs - 7L * 86_400_000L
            ReportRange.MONTH -> nowMs - 30L * 86_400_000L
            ReportRange.QUARTER -> nowMs - 90L * 86_400_000L
            ReportRange.YEAR -> {
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            ReportRange.ALL -> 0L
        }
    }

    private fun inRange(ts: Long, range: ReportRange, nowMs: Long): Boolean {
        if (range == ReportRange.ALL) return true
        return ts > 0L && ts >= rangeStartMs(range, nowMs)
    }

    fun buildInventoryReport(
        range: ReportRange,
        products: List<Product>,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        debts: List<Debt>,
        nowMs: Long = System.currentTimeMillis()
    ): InventoryReport {
        val filteredInvs = invoices.filter { inRange(it.ts, range, nowMs) }
        val filteredExps = expenses.filter { inRange(it.ts, range, nowMs) }
        val productById = products.associateBy { it.id }

        var sales = 0.0
        var cogs = 0.0
        var discounts = 0.0
        var itemsSold = 0L

        val byProd = linkedMapOf<String, Pair<Long, Double>>()
        val byCat = linkedMapOf<String, Pair<Long, Double>>()

        filteredInvs.forEach { inv ->
            sales += inv.total
            discounts += inv.discount
            inv.items.forEach { it ->
                val prod = productById[it.id]
                val qty = max(1L, it.qty)
                val rev = it.price * qty
                val unitCost = if (it.cost > 0.0) it.cost else (prod?.cost ?: 0.0)
                val cat = prod?.cat?.ifBlank { "Uncategorized" } ?: "Uncategorized"
                cogs += unitCost * qty
                itemsSold += qty

                val prodKey = it.name.ifBlank { it.id }
                val prevP = byProd[prodKey]
                byProd[prodKey] = ((prevP?.first ?: 0L) + qty) to ((prevP?.second ?: 0.0) + rev)

                val prevC = byCat[cat]
                byCat[cat] = ((prevC?.first ?: 0L) + qty) to ((prevC?.second ?: 0.0) + rev)
            }
        }

        val expTotal = filteredExps.sumOf { it.amount }
        val grossProfit = sales - cogs
        var stockUnits = 0L
        var stockCost = 0.0
        var stockSale = 0.0
        products.forEach { p ->
            val st = max(0L, p.stock)
            stockUnits += st
            stockCost += st * p.cost
            stockSale += st * p.price
        }
        val debtTotal = debts.sumOf { it.amount }

        return InventoryReport(
            invoiceCount = filteredInvs.size,
            sales = sales,
            cogs = cogs,
            discounts = discounts,
            itemsSold = itemsSold,
            grossProfit = grossProfit,
            expenses = expTotal,
            netProfit = grossProfit - expTotal,
            stockUnits = stockUnits,
            stockCost = stockCost,
            stockSale = stockSale,
            debtTotal = debtTotal,
            topProducts = byProd.entries
                .map { TopProductStat(it.key, it.value.first, it.value.second) }
                .sortedByDescending { it.qty }
                .take(10),
            categoryStats = byCat.entries
                .map { CategoryStat(it.key, it.value.first, it.value.second) }
                .sortedByDescending { it.revenue },
            outOfStock = products.filter { it.stock <= 0L },
            lowStock = products.filter { it.stock in 1L..10L }.sortedBy { it.stock }
        )
    }

    fun buildMonthlySales(
        year: Int,
        products: List<Product>,
        invoices: List<Invoice>,
        expenses: List<Expense>
    ): Pair<List<MonthlySalesRow>, MonthlySalesRow> {
        val productById = products.associateBy { it.id }
        val counts = IntArray(12)
        val sales = DoubleArray(12)
        val cogs = DoubleArray(12)
        val exps = DoubleArray(12)
        val cal = Calendar.getInstance()

        invoices.forEach { inv ->
            if (inv.ts <= 0L) return@forEach
            cal.timeInMillis = inv.ts
            if (cal.get(Calendar.YEAR) != year) return@forEach
            val m = cal.get(Calendar.MONTH)
            counts[m]++
            sales[m] += inv.total
            inv.items.forEach { it ->
                val prod = productById[it.id]
                val unitCost = if (it.cost > 0.0) it.cost else (prod?.cost ?: 0.0)
                cogs[m] += unitCost * max(1L, it.qty)
            }
        }

        expenses.forEach { exp ->
            if (exp.ts <= 0L) return@forEach
            cal.timeInMillis = exp.ts
            if (cal.get(Calendar.YEAR) != year) return@forEach
            val m = cal.get(Calendar.MONTH)
            exps[m] += exp.amount
        }

        val rows = MONTHS.mapIndexed { idx, name ->
            MonthlySalesRow(
                name = name,
                count = counts[idx],
                sales = sales[idx],
                cogs = cogs[idx],
                expenses = exps[idx]
            )
        }
        val total = MonthlySalesRow(
            name = "Total",
            count = counts.sum(),
            sales = sales.sum(),
            cogs = cogs.sum(),
            expenses = exps.sum()
        )
        return rows to total
    }
}

data class WorldCurrency(
    val code: String,
    val symbol: String,
    val name: String
)

data class ConvertedPlanPrice(
    val usdAmount: Double,
    val targetAmount: Double?,
    val currencyCode: String,
    val currencySymbol: String,
    val currencyName: String
) {
    fun formatPrimary(): String {
        val amt = targetAmount ?: usdAmount
        val label = if (targetAmount != null) currencyCode else "USD"
        val decimals = if (amt >= 1000.0) "%.0f" else "%.2f"
        return "${String.format(Locale.US, decimals, amt)} $label"
    }

    fun formatCompact(): String {
        val amt = targetAmount ?: usdAmount
        val sym = if (targetAmount != null) currencySymbol else "$"
        val decimals = if (amt >= 1000.0) "%.0f" else if (amt % 1.0 == 0.0 && currencyCode == "USD") "%.0f" else "%.2f"
        val formatted = String.format(Locale.US, decimals, amt)
        return if (currencyCode == "USD") "$$formatted" else "$formatted $currencyCode ($sym)"
    }
}

object WorldCurrencies {
    val QUICK_PAYMENT_CODES = listOf(
        "USD", "EUR", "GBP", "SAR", "AED", "JOD", "EGP", "ILS", "TRY", "INR", "JPY", "CAD", "AUD"
    )

    private val PRIORITY_CODES = listOf(
        "USD", "EUR", "GBP", "SAR", "AED", "JOD", "ILS", "EGP",
        "KWD", "QAR", "BHD", "OMR", "MAD", "TND", "DZD", "IQD",
        "CAD", "AUD", "NZD", "CHF", "JPY", "CNY", "HKD", "SGD",
        "INR", "PKR", "BDT", "TRY", "KRW", "BRL", "MXN", "ZAR",
        "NGN", "KES", "IDR", "MYR", "PHP", "THB", "VND", "PLN",
        "SEK", "NOK", "DKK", "RUB", "UAH"
    )

    private val SYMBOL_OVERRIDES = mapOf(
        "USD" to "$",
        "EUR" to "€",
        "GBP" to "£",
        "JPY" to "¥",
        "CNY" to "¥",
        "INR" to "₹",
        "ILS" to "₪",
        "TRY" to "₺",
        "KRW" to "₩",
        "PHP" to "₱",
        "THB" to "฿",
        "VND" to "₫",
        "NGN" to "₦",
        "UAH" to "₴",
        "RUB" to "₽",
        "CAD" to "C$",
        "AUD" to "A$",
        "NZD" to "NZ$",
        "HKD" to "HK$",
        "SGD" to "S$",
        "BRL" to "R$",
        "MXN" to "MX$",
        "SAR" to "SAR",
        "AED" to "AED",
        "JOD" to "JOD",
        "KWD" to "KWD",
        "QAR" to "QAR",
        "BHD" to "BHD",
        "OMR" to "OMR",
        "EGP" to "E£",
        "CHF" to "CHF"
    )

    // Reference exchange rates relative to 1.00 USD across worldwide currencies
    private val USD_RATES = mapOf(
        "USD" to 1.0, "EUR" to 0.92, "GBP" to 0.79, "SAR" to 3.75, "AED" to 3.6725,
        "JOD" to 0.709, "ILS" to 3.65, "EGP" to 49.50, "KWD" to 0.307, "QAR" to 3.64,
        "BHD" to 0.376, "OMR" to 0.385, "MAD" to 9.95, "TND" to 3.12, "DZD" to 134.0,
        "IQD" to 1310.0, "LBP" to 89500.0, "SYP" to 13000.0, "YER" to 250.0, "LYD" to 4.85,
        "SDG" to 601.0, "MRU" to 39.8, "SOS" to 571.0, "DJF" to 177.7, "KMF" to 453.0,
        "CAD" to 1.40, "AUD" to 1.55, "NZD" to 1.70, "CHF" to 0.88, "JPY" to 154.0,
        "CNY" to 7.25, "HKD" to 7.78, "TWD" to 32.5, "SGD" to 1.34, "INR" to 85.0,
        "PKR" to 278.0, "BDT" to 120.0, "LKR" to 292.0, "NPR" to 136.0, "MVR" to 15.4,
        "AFN" to 68.5, "IRR" to 42000.0, "TRY" to 35.0, "AZN" to 1.70, "GEL" to 2.75,
        "AMD" to 390.0, "KZT" to 500.0, "UZS" to 12850.0, "KGS" to 87.0, "TJS" to 10.9,
        "TMT" to 3.50, "KRW" to 1420.0, "BRL" to 6.05, "MXN" to 20.2, "ARS" to 1020.0,
        "CLP" to 975.0, "COP" to 4380.0, "PEN" to 3.76, "UYU" to 43.5, "PYG" to 7800.0,
        "BOB" to 6.91, "VES" to 50.0, "CRC" to 508.0, "GTQ" to 7.72, "HNL" to 25.3,
        "NIO" to 36.8, "PAB" to 1.0, "DOP" to 60.5, "JMD" to 157.0, "TTD" to 6.78,
        "BSD" to 1.0, "BBD" to 2.0, "BZD" to 2.0, "GYD" to 209.0, "SRD" to 35.2,
        "HTG" to 131.0, "CUP" to 24.0, "XCD" to 2.70, "ZAR" to 18.1, "NGN" to 1600.0,
        "KES" to 129.0, "GHS" to 15.5, "UGX" to 3680.0, "TZS" to 2630.0, "ETB" to 125.0,
        "RWF" to 1380.0, "BIF" to 2910.0, "ZMW" to 27.5, "MWK" to 1735.0, "MZN" to 63.9,
        "AOA" to 912.0, "NAD" to 18.1, "BWP" to 13.7, "SZL" to 18.1, "LSL" to 18.1,
        "MGA" to 4680.0, "MUR" to 46.5, "SCR" to 14.2, "GMD" to 71.0, "SLL" to 22.6,
        "LRD" to 188.0, "GNF" to 8600.0, "CVE" to 101.5, "STN" to 22.5, "XOF" to 603.0,
        "XAF" to 603.0, "CDF" to 2850.0, "ERN" to 15.0, "IDR" to 16000.0, "MYR" to 4.45,
        "PHP" to 58.5, "THB" to 34.5, "VND" to 25400.0, "MMK" to 2100.0, "KHR" to 4050.0,
        "LAK" to 21900.0, "BND" to 1.34, "PGK" to 4.02, "FJD" to 2.28, "WST" to 2.78,
        "TOP" to 2.38, "VUV" to 121.0, "SBD" to 8.45, "XPF" to 110.0, "MNT" to 3420.0,
        "PLN" to 4.05, "SEK" to 10.9, "NOK" to 11.1, "DKK" to 6.88, "ISK" to 138.0,
        "CZK" to 23.9, "HUF" to 390.0, "RON" to 4.58, "BGN" to 1.80, "RSD" to 108.0,
        "BAM" to 1.80, "MKD" to 56.6, "ALL" to 92.0, "MDL" to 18.2, "UAH" to 41.5,
        "BYN" to 3.28, "RUB" to 100.0
    )

    fun getAllCurrencies(languageCode: String = WorldLanguages.DEFAULT_CODE): List<WorldCurrency> {
        val displayLocale = Locale.forLanguageTag(WorldLanguages.normalizeCode(languageCode))
        val symLocale = Locale.ENGLISH
        val available = Currency.getAvailableCurrencies()
            .filter { it.currencyCode.length == 3 && !it.currencyCode.startsWith("X") }
            .associateBy { it.currencyCode }

        fun toWorldCurrency(c: Currency): WorldCurrency {
            val code = c.currencyCode
            val rawSym = SYMBOL_OVERRIDES[code] ?: c.getSymbol(symLocale)
            val cleanSym = rawSym.trim().ifEmpty { code }.take(12)
            val displayName = c.getDisplayName(displayLocale).ifBlank { c.getDisplayName(symLocale) }.ifBlank { code }
            return WorldCurrency(code = code, symbol = cleanSym, name = displayName)
        }

        val prioritized = PRIORITY_CODES.mapNotNull { code -> available[code]?.let(::toWorldCurrency) }
        val prioritySet = PRIORITY_CODES.toSet()
        val remaining = available.values
            .filter { it.currencyCode !in prioritySet }
            .sortedBy { it.currencyCode }
            .map(::toWorldCurrency)

        return prioritized + remaining
    }

    fun findCurrency(symbolOrCode: String, languageCode: String = WorldLanguages.DEFAULT_CODE): WorldCurrency? {
        val q = symbolOrCode.trim()
        if (q.isEmpty()) return null
        val all = getAllCurrencies(languageCode)
        return all.firstOrNull { it.code.equals(q, ignoreCase = true) }
            ?: all.firstOrNull { it.symbol.equals(q, ignoreCase = true) }
    }

    fun convertFromUsd(
        usdAmount: Double,
        codeOrSymbol: String,
        languageCode: String = WorldLanguages.DEFAULT_CODE
    ): ConvertedPlanPrice {
        val matched = findCurrency(codeOrSymbol, languageCode)
        val cleanCode = matched?.code ?: codeOrSymbol.trim().uppercase(Locale.US).ifEmpty { "USD" }
        val cleanSym = matched?.symbol ?: codeOrSymbol.trim().ifEmpty { "$" }
        val cleanName = matched?.name ?: cleanCode
        val rate = USD_RATES[cleanCode]
        val targetAmount = rate?.let { usdAmount * it }
        return ConvertedPlanPrice(
            usdAmount = usdAmount,
            targetAmount = targetAmount,
            currencyCode = cleanCode,
            currencySymbol = cleanSym,
            currencyName = cleanName
        )
    }
}
