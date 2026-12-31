package com.example.model

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

data class WorldLanguage(
    val code: String,
    val nameEn: String,
    val nativeName: String,
    val isRtl: Boolean
)

object WorldLanguages {
    const val DEFAULT_CODE = "en"

    private val RTL_CODES = setOf("ar", "he", "iw", "fa", "ur", "ps", "ku")

    private val SUPPORTED_LANGUAGES: List<WorldLanguage> = listOf(
        WorldLanguage("en", "English", "English", false),
        WorldLanguage("ar", "Arabic", "العربية", true),
        WorldLanguage("es", "Spanish", "Español", false),
        WorldLanguage("fr", "French", "Français", false),
        WorldLanguage("de", "German", "Deutsch", false),
        WorldLanguage("tr", "Turkish", "Türkçe", false),
        WorldLanguage("pt", "Portuguese", "Português", false),
        WorldLanguage("ru", "Russian", "Русский", false),
        WorldLanguage("zh", "Chinese", "中文", false),
        WorldLanguage("hi", "Hindi", "हिन्दी", false),
        WorldLanguage("ja", "Japanese", "日本語", false),
        WorldLanguage("ko", "Korean", "한국어", false),
        WorldLanguage("it", "Italian", "Italiano", false),
        WorldLanguage("id", "Indonesian", "Bahasa Indonesia", false),
        WorldLanguage("ms", "Malay", "Bahasa Melayu", false),
        WorldLanguage("ur", "Urdu", "اردو", true),
        WorldLanguage("fa", "Persian", "فارسی", true),
        WorldLanguage("bn", "Bengali", "বাংলা", false),
        WorldLanguage("nl", "Dutch", "Nederlands", false),
        WorldLanguage("pl", "Polish", "Polski", false),
        WorldLanguage("th", "Thai", "ไทย", false),
        WorldLanguage("vi", "Vietnamese", "Tiếng Việt", false),
        WorldLanguage("uk", "Ukrainian", "Українська", false),
        WorldLanguage("he", "Hebrew", "עברית", true),
        WorldLanguage("sw", "Swahili", "Kiswahili", false),
        WorldLanguage("el", "Greek", "Ελληνικά", false),
        WorldLanguage("sv", "Swedish", "Svenska", false),
        WorldLanguage("ro", "Romanian", "Română", false),
        WorldLanguage("cs", "Czech", "Čeština", false),
        WorldLanguage("hu", "Hungarian", "Magyar", false),
        WorldLanguage("da", "Danish", "Dansk", false),
        WorldLanguage("fi", "Finnish", "Suomi", false),
        WorldLanguage("no", "Norwegian", "Norsk", false),
        WorldLanguage("tl", "Filipino", "Tagalog", false),
        WorldLanguage("ta", "Tamil", "தமிழ்", false),
        WorldLanguage("bg", "Bulgarian", "Български", false),
        WorldLanguage("sr", "Serbian", "Српски", false),
        WorldLanguage("hr", "Croatian", "Hrvatski", false),
        WorldLanguage("sk", "Slovak", "Slovenčina", false),
        WorldLanguage("sl", "Slovenian", "Slovenščina", false),
        WorldLanguage("ca", "Catalan", "Català", false),
        WorldLanguage("et", "Estonian", "Eesti", false),
        WorldLanguage("lv", "Latvian", "Latviešu", false),
        WorldLanguage("lt", "Lithuanian", "Lietuvių", false),
        WorldLanguage("sq", "Albanian", "Shqip", false),
        WorldLanguage("az", "Azerbaijani", "Azərbaycan", false),
        WorldLanguage("uz", "Uzbek", "Oʻzbekcha", false),
        WorldLanguage("kk", "Kazakh", "Қазақ тілі", false),
        WorldLanguage("ka", "Georgian", "ქართული", false),
        WorldLanguage("am", "Amharic", "አማርኛ", false),
        WorldLanguage("ne", "Nepali", "नेपाली", false),
        WorldLanguage("si", "Sinhala", "සිංහල", false),
        WorldLanguage("my", "Burmese", "မြန်မာ", false),
        WorldLanguage("km", "Khmer", "ខ្មែរ", false),
        WorldLanguage("af", "Afrikaans", "Afrikaans", false),
        WorldLanguage("ku", "Kurdish", "کوردی", true),
        WorldLanguage("ps", "Pashto", "پښتو", true)
    )

    private val BY_CODE = SUPPORTED_LANGUAGES.associateBy { it.code }

    fun normalizeCode(raw: String): String {
        val clean = raw.trim().lowercase(Locale.US)
        return when (clean) {
            "iw" -> "he"
            "" -> DEFAULT_CODE
            else -> if (clean in BY_CODE) clean else DEFAULT_CODE
        }
    }

    fun isRtl(code: String): Boolean = normalizeCode(code) in RTL_CODES

    fun getAllLanguages(): List<WorldLanguage> = SUPPORTED_LANGUAGES

    fun findLanguage(code: String): WorldLanguage =
        BY_CODE[normalizeCode(code)] ?: SUPPORTED_LANGUAGES.first()
}

class AppStrings private constructor(private val values: Map<String, String>) {
    constructor() : this(DEFAULTS)

    private fun g(key: String): String = values[key] ?: DEFAULTS[key] ?: key

    // Navigation & Manage Tabs
    val navPos: String = g("navPos")
    val navInvoices: String = g("navInvoices")
    val navInventory: String = g("navInventory")
    val navReports: String = g("navReports")
    val navManage: String = g("navManage")
    val tabDebts: String = g("tabDebts")
    val tabExpenses: String = g("tabExpenses")
    val tabSettings: String = g("tabSettings")
    val tabSubscription: String = g("tabSubscription")

    // Auth Screen
    val authSubtitle: String = g("authSubtitle")
    val featurePosTitle: String = g("featurePosTitle")
    val featurePosDesc: String = g("featurePosDesc")
    val featureStockTitle: String = g("featureStockTitle")
    val featureStockDesc: String = g("featureStockDesc")
    val featureReportsTitle: String = g("featureReportsTitle")
    val featureReportsDesc: String = g("featureReportsDesc")
    val featureCloudTitle: String = g("featureCloudTitle")
    val featureCloudDesc: String = g("featureCloudDesc")
    val signInWithGoogle: String = g("signInWithGoogle")
    val signingIn: String = g("signingIn")

    // Create Account Screen
    val createAccountTitle: String = g("createAccountTitle")
    val createAccountSubtitle: String = g("createAccountSubtitle")
    val createAccountFullName: String = g("createAccountFullName")
    val createAccountCity: String = g("createAccountCity")
    val createAccountDob: String = g("createAccountDob")
    val createAccountDobSelect: String = g("createAccountDobSelect")
    val createAccountSubmit: String = g("createAccountSubmit")
    val createAccountLocalNote: String = g("createAccountLocalNote")
    val createAccountNameRequired: String = g("createAccountNameRequired")
    val createAccountPhoneRequired: String = g("createAccountPhoneRequired")
    val createAccountCityRequired: String = g("createAccountCityRequired")
    val createAccountDobRequired: String = g("createAccountDobRequired")
    val backWord: String = g("backWord")

    // Top Header & Subscription Status
    val headerFallbackSubtitle: String = g("headerFallbackSubtitle")
    val signOut: String = g("signOut")
    val subActivePrefix: String = g("subActivePrefix")
    val subInactive: String = g("subInactive")
    val subExpired: String = g("subExpired")
    val daysWord: String = g("daysWord")
    val subLockedExpiredMsg: String = g("subLockedExpiredMsg")
    val subLockedInactiveMsg: String = g("subLockedInactiveMsg")
    val contactLabel: String = g("contactLabel")
    val goToSubscription: String = g("goToSubscription")

    // POS Screen
    val pointOfSale: String = g("pointOfSale")
    val selectProduct: String = g("selectProduct")
    val chooseProduct: String = g("chooseProduct")
    val selectedItem: String = g("selectedItem")
    val category: String = g("category")
    val price: String = g("price")
    val availableStock: String = g("availableStock")
    val addToInvoice: String = g("addToInvoice")
    val outOfStock: String = g("outOfStock")
    val selectProductHint: String = g("selectProductHint")
    val invoiceDraft: String = g("invoiceDraft")
    val noItemsAdded: String = g("noItemsAdded")
    val noItemsAddedSub: String = g("noItemsAddedSub")
    val subtotal: String = g("subtotal")
    val discount: String = g("discount")
    val netDue: String = g("netDue")
    val issueAndPdf: String = g("issueAndPdf")
    val issuing: String = g("issuing")
    val clear: String = g("clear")
    val inventoryEmptyPos: String = g("inventoryEmptyPos")
    val openInventory: String = g("openInventory")
    val inStockPrefix: String = g("inStockPrefix")
    val decreaseQty: String = g("decreaseQty")
    val increaseQty: String = g("increaseQty")

    // Invoices Screen
    val invoicesHistory: String = g("invoicesHistory")
    val invoicesWord: String = g("invoicesWord")
    val noInvoicesRecorded: String = g("noInvoicesRecorded")
    val noInvoicesSub: String = g("noInvoicesSub")
    val invoiceHash: String = g("invoiceHash")
    val itemsWord: String = g("itemsWord")
    val print: String = g("print")
    val pdf: String = g("pdf")

    // Inventory Screen
    val inventoryCatalog: String = g("inventoryCatalog")
    val groceryPreset: String = g("groceryPreset")
    val deleteAll: String = g("deleteAll")
    val deleteAllConfirm: String = g("deleteAllConfirm")
    val confirm: String = g("confirm")
    val cancel: String = g("cancel")
    val addNewProduct: String = g("addNewProduct")
    val productName: String = g("productName")
    val productPlaceholder: String = g("productPlaceholder")
    val cost: String = g("cost")
    val salePrice: String = g("salePrice")
    val stock: String = g("stock")
    val addProduct: String = g("addProduct")
    val noProductsAdded: String = g("noProductsAdded")
    val noProductsAddedSub: String = g("noProductsAddedSub")
    val qtyPrefix: String = g("qtyPrefix")
    val maxWord: String = g("maxWord")
    val deleteWord: String = g("deleteWord")

    // Reports Screen
    val inventoryFinancialReports: String = g("inventoryFinancialReports")
    val rangeToday: String = g("rangeToday")
    val rangeWeek: String = g("rangeWeek")
    val rangeMonth: String = g("rangeMonth")
    val rangeQuarter: String = g("rangeQuarter")
    val rangeYear: String = g("rangeYear")
    val rangeAll: String = g("rangeAll")
    val csv: String = g("csv")
    val salesProfitSummary: String = g("salesProfitSummary")
    val invoicesCount: String = g("invoicesCount")
    val unitsSold: String = g("unitsSold")
    val totalSales: String = g("totalSales")
    val costOfGoods: String = g("costOfGoods")
    val grossProfit: String = g("grossProfit")
    val expenses: String = g("expenses")
    val netProfit: String = g("netProfit")
    val currentStockSummary: String = g("currentStockSummary")
    val productsWord: String = g("productsWord")
    val totalUnits: String = g("totalUnits")
    val stockValueCost: String = g("stockValueCost")
    val stockValueSale: String = g("stockValueSale")
    val expectedProfit: String = g("expectedProfit")
    val totalDebts: String = g("totalDebts")
    val monthlySales: String = g("monthlySales")
    val colMonth: String = g("colMonth")
    val colInv: String = g("colInv")
    val colSales: String = g("colSales")
    val colGross: String = g("colGross")
    val colExp: String = g("colExp")
    val colNet: String = g("colNet")
    val topSellingItems: String = g("topSellingItems")
    val salesByCategory: String = g("salesByCategory")
    val noSalesInPeriod: String = g("noSalesInPeriod")
    val lowStockItems: String = g("lowStockItems")
    val noLowStock: String = g("noLowStock")
    val outOfStockItems: String = g("outOfStockItems")
    val noOutOfStock: String = g("noOutOfStock")
    val detailedInventory: String = g("detailedInventory")
    val noProducts: String = g("noProducts")
    val leftPrefix: String = g("leftPrefix")
    val totalLabel: String = g("totalLabel")

    // Manage Screen
    val debts: String = g("debts")
    val name: String = g("name")
    val amount: String = g("amount")
    val addDebt: String = g("addDebt")
    val noDebts: String = g("noDebts")
    val noDebtsSub: String = g("noDebtsSub")
    val description: String = g("description")
    val addExpense: String = g("addExpense")
    val noExpenses: String = g("noExpenses")
    val noExpensesSub: String = g("noExpensesSub")
    val settings: String = g("settings")
    val organizationName: String = g("organizationName")
    val address: String = g("address")
    val addressPlaceholder: String = g("addressPlaceholder")
    val phoneNumber: String = g("phoneNumber")
    val currency: String = g("currency")
    val selectWorldwideCurrency: String = g("selectWorldwideCurrency")
    val selectWorldwideLanguage: String = g("selectWorldwideLanguage")
    val languageLabel: String = g("languageLabel")
    val saveSettings: String = g("saveSettings")
    val settingsNote: String = g("settingsNote")
    val backupRestore: String = g("backupRestore")
    val backupDesc: String = g("backupDesc")
    val pdfBackup: String = g("pdfBackup")
    val jsonBackup: String = g("jsonBackup")
    val restoreJson: String = g("restoreJson")
    val backupHint: String = g("backupHint")
    val resetSales: String = g("resetSales")
    val resetSalesDesc: String = g("resetSalesDesc")
    val resetSalesConfirm: String = g("resetSalesConfirm")
    val yesResetSales: String = g("yesResetSales")
    val subscription: String = g("subscription")
    val expiresOn: String = g("expiresOn")
    val subExpiredContact: String = g("subExpiredContact")
    val deviceIdLabel: String = g("deviceIdLabel")
    val freeTrial: String = g("freeTrial")
    val freeTrialDesc: String = g("freeTrialDesc")
    val startTrial: String = g("startTrial")
    val planMonthly: String = g("planMonthly")
    val planYearly: String = g("planYearly")
    val subTrialEndedTitle: String = g("subTrialEndedTitle")
    val subTrialEndedMsg: String = g("subTrialEndedMsg")
    val subWhatsappTitle: String = g("subWhatsappTitle")
    val subWhatsappMsg: String = g("subWhatsappMsg")
    val contactWhatsappBtn: String = g("contactWhatsappBtn")
    val paymentCurrency: String = g("paymentCurrency")
    val choosePaymentCurrency: String = g("choosePaymentCurrency")
    val amountDue: String = g("amountDue")
    val perMonth: String = g("perMonth")
    val perYear: String = g("perYear")
    val saveYearlyBadge: String = g("saveYearlyBadge")
    val baseUsdRateNote: String = g("baseUsdRateNote")
    val paymentMethodTitle: String = g("paymentMethodTitle")
    val iburaqLabel: String = g("iburaqLabel")
    val westBankLocalLabel: String = g("westBankLocalLabel")
    val iburaqBadge: String = g("iburaqBadge")
    val iburaqDesc: String = g("iburaqDesc")
    val iburaqNoIntermediaryTag: String = g("iburaqNoIntermediaryTag")
    val iburaqStep1: String = g("iburaqStep1")
    val iburaqStep2: String = g("iburaqStep2")
    val iburaqStep3: String = g("iburaqStep3")
    val iburaqAliasLabel: String = g("iburaqAliasLabel")
    val iburaqIbanLabel: String = g("iburaqIbanLabel")
    val iburaqBankLabel: String = g("iburaqBankLabel")
    val iburaqAccountHolderLabel: String = g("iburaqAccountHolderLabel")
    val iburaqDetailsPendingMsg: String = g("iburaqDetailsPendingMsg")
    val iburaqCopyBtn: String = g("iburaqCopyBtn")
    val iburaqCopiedMsg: String = g("iburaqCopiedMsg")
    val iburaqSenderLabel: String = g("iburaqSenderLabel")
    val iburaqSenderPlaceholder: String = g("iburaqSenderPlaceholder")
    val iburaqWhatsappConfirmBtn: String = g("iburaqWhatsappConfirmBtn")
    val westBankLocalDesc: String = g("westBankLocalDesc")
    val westBankWhatsappBtn: String = g("westBankWhatsappBtn")
    val subscriptionPassword: String = g("subscriptionPassword")
    val passwordPlaceholder: String = g("passwordPlaceholder")
    val activate: String = g("activate")
    val stop: String = g("stop")
    val confirmStopPrompt: String = g("confirmStopPrompt")
    val confirmStop: String = g("confirmStop")

    // Dialogs, Exports & Footer
    val worldwideCurrencyTitle: String = g("worldwideCurrencyTitle")
    val searchCurrencyHint: String = g("searchCurrencyHint")
    val symbolModeLabel: String = g("symbolModeLabel")
    val isoModeLabel: String = g("isoModeLabel")
    val symbolPrefix: String = g("symbolPrefix")
    val customLabel: String = g("customLabel")
    val apply: String = g("apply")
    val close: String = g("close")
    val noCurrencyFound: String = g("noCurrencyFound")
    val worldwideLanguageTitle: String = g("worldwideLanguageTitle")
    val searchLanguageHint: String = g("searchLanguageHint")
    val noLanguageFound: String = g("noLanguageFound")
    val primaryEnglishBadge: String = g("primaryEnglishBadge")
    val resetToEnglish: String = g("resetToEnglish")
    val footerCopyright: String = g("footerCopyright")
    val connectionError: String = g("connectionError")
    val itemCol: String = g("itemCol")
    val valueCol: String = g("valueCol")
    val noData: String = g("noData")
    val dateLabel: String = g("dateLabel")
    val periodLabel: String = g("periodLabel")
    val thankYouFooter: String = g("thankYouFooter")
    val inventoryReportTitle: String = g("inventoryReportTitle")
    val backupSummaryTitle: String = g("backupSummaryTitle")
    val overviewLabel: String = g("overviewLabel")
    val productsStockLabel: String = g("productsStockLabel")
    val salesInvoiceTitle: String = g("salesInvoiceTitle")
    val pageLabel: String = g("pageLabel")

    // Flash / Notification Messages
    val msgItemOutOfStock: String = g("msgItemOutOfStock")
    val msgMaxStockReached: String = g("msgMaxStockReached")
    val msgMaxStockForItem: String = g("msgMaxStockForItem")
    val msgAddedToInvoice: String = g("msgAddedToInvoice")
    val msgInvoiceCleared: String = g("msgInvoiceCleared")
    val msgSelectProductFirst: String = g("msgSelectProductFirst")
    val msgIssuedInvoicePdf: String = g("msgIssuedInvoicePdf")
    val msgMaxProductsReached: String = g("msgMaxProductsReached")
    val msgProductNameRequired: String = g("msgProductNameRequired")
    val msgAddedProduct: String = g("msgAddedProduct")
    val msgPresetLoaded: String = g("msgPresetLoaded")
    val msgProductDeleted: String = g("msgProductDeleted")
    val msgAllProductsDeleted: String = g("msgAllProductsDeleted")
    val msgDebtAdded: String = g("msgDebtAdded")
    val msgExpenseAdded: String = g("msgExpenseAdded")
    val msgOrgNameRequired: String = g("msgOrgNameRequired")
    val msgSettingsSaved: String = g("msgSettingsSaved")
    val msgCurrencyUpdated: String = g("msgCurrencyUpdated")
    val msgSalesReset: String = g("msgSalesReset")
    val msgTrialStarted: String = g("msgTrialStarted")
    val msgInvalidSubPassword: String = g("msgInvalidSubPassword")
    val msgSubActivated: String = g("msgSubActivated")
    val msgInvalidStopPassword: String = g("msgInvalidStopPassword")
    val msgSubStopped: String = g("msgSubStopped")
    val msgBackupRestored: String = g("msgBackupRestored")
    val msgInvalidBackupFile: String = g("msgInvalidBackupFile")
    val msgJsonBackupSaved: String = g("msgJsonBackupSaved")
    val msgCsvSaved: String = g("msgCsvSaved")
    val msgInventoryPdfGenerated: String = g("msgInventoryPdfGenerated")
    val msgPdfBackupGenerated: String = g("msgPdfBackupGenerated")

    override fun equals(other: Any?): Boolean = (other is AppStrings) && values == other.values

    override fun hashCode(): Int = values.hashCode()

    companion object {
        val DEFAULTS: Map<String, String> = LinkedHashMap<String, String>(300).apply {
            put("navPos", "POS")
            put("navInvoices", "Invoices")
            put("navInventory", "Inventory")
            put("navReports", "Reports")
            put("navManage", "Manage")
            put("tabDebts", "Debts")
            put("tabExpenses", "Expenses")
            put("tabSettings", "Settings")
            put("tabSubscription", "Subscription")

            put("authSubtitle", "Integrated Point of Sale, Inventory & Financial Ledger")
            put("featurePosTitle", "Instant Register & PDF Invoices")
            put("featurePosDesc", "Calculate subtotals, discounts, and generate crisp A4 PDF receipts.")
            put("featureStockTitle", "Smart Stock & Catalog")
            put("featureStockDesc", "Track unit costs, sale prices, and low-stock alerts automatically.")
            put("featureReportsTitle", "Financial & Monthly Reports")
            put("featureReportsDesc", "Real-time profit margins, expenses, debts, and CSV/PDF exports.")
            put("featureCloudTitle", "Private Cloud Sync")
            put("featureCloudDesc", "Sign in with Google to keep your business records backed up safely.")
            put("signInWithGoogle", "Sign in with Google")
            put("signingIn", "Signing in...")

            put("createAccountTitle", "Create Business Account")
            put("createAccountSubtitle", "Enter your details to set up your store workspace.")
            put("createAccountFullName", "Full Name")
            put("createAccountCity", "City")
            put("createAccountDob", "Date of Birth")
            put("createAccountDobSelect", "Select date of birth")
            put("createAccountSubmit", "Create Account & Start")
            put("createAccountLocalNote", "All data is stored locally on your device.")
            put("createAccountNameRequired", "Full name is required.")
            put("createAccountPhoneRequired", "Phone number is required.")
            put("createAccountCityRequired", "City is required.")
            put("createAccountDobRequired", "Date of birth is required.")
            put("backWord", "Back")

            put("headerFallbackSubtitle", "Integrated P.O.S · Trust Software")
            put("signOut", "Sign out")
            put("subActivePrefix", "Active")
            put("subInactive", "Subscription Inactive")
            put("subExpired", "Subscription Expired")
            put("daysWord", "days")
            put("subLockedExpiredMsg", "Your subscription period has ended and access is locked. Please contact the developer to reactivate or start an eligible plan.")
            put("subLockedInactiveMsg", "The register is currently locked. Activate your free 7-day trial or enter your subscription password to unlock all features.")
            put("contactLabel", "Contact")
            put("goToSubscription", "Go to Subscription")

            put("pointOfSale", "Point of Sale")
            put("selectProduct", "Select Product")
            put("chooseProduct", "-- Choose a product --")
            put("selectedItem", "Selected Item")
            put("category", "Category")
            put("price", "Price")
            put("availableStock", "Available Stock")
            put("addToInvoice", "Add to Invoice")
            put("outOfStock", "Out of Stock")
            put("selectProductHint", "Select a product to view its details before adding it to the invoice.")
            put("invoiceDraft", "Invoice Draft")
            put("noItemsAdded", "No items added yet")
            put("noItemsAddedSub", "Choose items from the left to build an invoice.")
            put("subtotal", "Subtotal")
            put("discount", "Discount")
            put("netDue", "Net Due")
            put("issueAndPdf", "Issue & PDF")
            put("issuing", "Issuing...")
            put("clear", "Clear")
            put("inventoryEmptyPos", "Your inventory is currently empty. Add products or load the grocery preset in Inventory to start ringing up sales.")
            put("openInventory", "Open Inventory")
            put("inStockPrefix", "In stock")
            put("decreaseQty", "Decrease quantity")
            put("increaseQty", "Increase quantity")

            put("invoicesHistory", "Invoices History")
            put("invoicesWord", "invoices")
            put("noInvoicesRecorded", "No invoices recorded")
            put("noInvoicesSub", "Invoices issued from Point of Sale will appear here.")
            put("invoiceHash", "Invoice #")
            put("itemsWord", "items")
            put("print", "Print")
            put("pdf", "PDF")

            put("inventoryCatalog", "Inventory & Catalog")
            put("groceryPreset", "Grocery Preset")
            put("deleteAll", "Delete All")
            put("deleteAllConfirm", "Delete all products?")
            put("confirm", "Confirm")
            put("cancel", "Cancel")
            put("addNewProduct", "Add New Product")
            put("productName", "Product Name")
            put("productPlaceholder", "e.g., Fresh Milk 1 L")
            put("cost", "Cost")
            put("salePrice", "Sale Price")
            put("stock", "Stock")
            put("addProduct", "Add Product")
            put("noProductsAdded", "No products added")
            put("noProductsAddedSub", "Load the grocery preset or add products manually above.")
            put("qtyPrefix", "Qty")
            put("maxWord", "max")
            put("deleteWord", "Delete")

            put("inventoryFinancialReports", "Inventory & Financial Reports")
            put("rangeToday", "Today")
            put("rangeWeek", "Last 7 Days")
            put("rangeMonth", "Last 30 Days")
            put("rangeQuarter", "Last 3 Months")
            put("rangeYear", "This Year")
            put("rangeAll", "All Time")
            put("csv", "CSV")
            put("salesProfitSummary", "Sales & Profit Summary")
            put("invoicesCount", "Invoices Count")
            put("unitsSold", "Units Sold")
            put("totalSales", "Total Sales")
            put("costOfGoods", "Cost of Goods")
            put("grossProfit", "Gross Profit")
            put("expenses", "Expenses")
            put("netProfit", "Net Profit")
            put("currentStockSummary", "Current Stock Summary")
            put("productsWord", "Products")
            put("totalUnits", "Total Units")
            put("stockValueCost", "Stock Value (Cost)")
            put("stockValueSale", "Stock Value (Sale)")
            put("expectedProfit", "Expected Profit")
            put("totalDebts", "Total Debts")
            put("monthlySales", "Monthly Sales")
            put("colMonth", "Month")
            put("colInv", "Inv")
            put("colSales", "Sales")
            put("colGross", "Gross")
            put("colExp", "Exp")
            put("colNet", "Net")
            put("topSellingItems", "Top Selling Items")
            put("salesByCategory", "Sales by Category")
            put("noSalesInPeriod", "No sales in this period")
            put("lowStockItems", "Low Stock Items (10 or less)")
            put("noLowStock", "No low-stock items")
            put("outOfStockItems", "Out of Stock Items")
            put("noOutOfStock", "No out-of-stock items")
            put("detailedInventory", "Detailed Inventory")
            put("noProducts", "No products")
            put("leftPrefix", "Left")
            put("totalLabel", "Total")

            put("debts", "Debts")
            put("name", "Name")
            put("amount", "Amount")
            put("addDebt", "Add Debt")
            put("noDebts", "No debts recorded")
            put("noDebtsSub", "Track customer or supplier balances above.")
            put("description", "Description")
            put("addExpense", "Add Expense")
            put("noExpenses", "No expenses recorded")
            put("noExpensesSub", "Log store rent, utilities, or supply costs above.")
            put("settings", "Settings")
            put("organizationName", "Trust Software")
            put("address", "Address")
            put("addressPlaceholder", "e.g., Main Street")
            put("phoneNumber", "Phone Number")
            put("currency", "Currency")
            put("selectWorldwideCurrency", "Select Worldwide Currency (160+ Countries)")
            put("selectWorldwideLanguage", "Select Worldwide Language (57 Languages)")
            put("languageLabel", "Language")
            put("saveSettings", "Save Settings")
            put("settingsNote", "These details appear in the app header, invoices, and PDF reports.")
            put("backupRestore", "Backup & Restore")
            put("backupDesc", "Download a copy of your program data (products, invoices, expenses, debts) or restore from a JSON backup file.")
            put("pdfBackup", "PDF Backup")
            put("jsonBackup", "JSON Backup")
            put("restoreJson", "Restore from JSON File")
            put("backupHint", "PDF files are for archiving. JSON files restore inside Trust POS (max 10 products) and replace current records without changing subscription status.")
            put("resetSales", "Reset Sales")
            put("resetSalesDesc", "Deletes all invoices and resets sales totals in invoice history and reports. Inventory, expenses, and debts remain unchanged.")
            put("resetSalesConfirm", "Are you sure you want to delete all sales?")
            put("yesResetSales", "Yes, Reset Sales")
            put("subscription", "Subscription")
            put("expiresOn", "Expires on")
            put("subExpiredContact", "Subscription period has ended. Contact the developer for an activation password")
            put("deviceIdLabel", "Device ID")
            put("freeTrial", "Free Trial")
            put("freeTrialDesc", "7 days, one-time only")
            put("startTrial", "Start Trial")
            put("planMonthly", "Monthly Plan")
            put("planYearly", "Yearly Plan")
            put("subTrialEndedTitle", "Free Trial Ended — Choose a Plan")
            put("subTrialEndedMsg", "Your 7-day free trial has ended. Select Monthly ($10) or Yearly ($100) in any worldwide currency to continue.")
            put("subWhatsappTitle", "Program Locked — Contact Developer on WhatsApp")
            put("subWhatsappMsg", "Your free trial has ended and the program is locked. Please contact the program developer via WhatsApp: +970 595108052")
            put("contactWhatsappBtn", "WhatsApp Developer (+970 595108052)")
            put("paymentCurrency", "Payment Currency (Worldwide)")
            put("choosePaymentCurrency", "All Worldwide Currencies (160+)")
            put("amountDue", "Amount Due")
            put("perMonth", "/ month")
            put("perYear", "/ year")
            put("saveYearlyBadge", "Save $20")
            put("baseUsdRateNote", "Base price: {usd} USD · Worldwide currency payment")
            put("paymentMethodTitle", "Payment Method")
            put("iburaqLabel", "iBURAQ Transfer")
            put("westBankLocalLabel", "West Bank Local Payment")
            put("iburaqBadge", "iBURAQ · Instant Bank Transfer (24/7)")
            put("iburaqDesc", "Direct transfer from any Palestinian bank or wallet (USD, ILS, JOD) with no intermediary.")
            put("iburaqNoIntermediaryTag", "No Middleman")
            put("iburaqStep1", "1. Choose your plan and currency (USD, ILS, or JOD).")
            put("iburaqStep2", "2. Transfer the exact amount via iBURAQ from your bank or wallet app.")
            put("iburaqStep3", "3. Enter the sender name or reference below and confirm via WhatsApp to get your activation password.")
            put("iburaqAliasLabel", "iBURAQ Alias")
            put("iburaqIbanLabel", "IBAN")
            put("iburaqBankLabel", "Bank")
            put("iburaqAccountHolderLabel", "Account Holder")
            put("iburaqDetailsPendingMsg", "Tap below to request the active iBURAQ Alias or IBAN on WhatsApp ({phone}) and transfer instantly in USD, ILS, or JOD.")
            put("iburaqCopyBtn", "Copy")
            put("iburaqCopiedMsg", "Copied {label}")
            put("iburaqSenderLabel", "Sender Name / Transfer Reference (Optional)")
            put("iburaqSenderPlaceholder", "e.g., Ahmad Hasan · Ref #12345")
            put("iburaqWhatsappConfirmBtn", "Confirm iBURAQ Transfer on WhatsApp ({amount})")
            put("westBankLocalDesc", "For West Bank customers: pay locally via bank transfer, Jawwal Pay, PalPay, Reflect, or cash by contacting the developer on WhatsApp ({phone}).")
            put("westBankWhatsappBtn", "West Bank Local Pay via WhatsApp ({phone})")
            put("subscriptionPassword", "Subscription Password")
            put("passwordPlaceholder", "Password")
            put("activate", "Activate")
            put("stop", "Stop")
            put("confirmStopPrompt", "Enter password to confirm stopping")
            put("confirmStop", "Confirm Stop")

            put("worldwideCurrencyTitle", "Worldwide Currency")
            put("searchCurrencyHint", "Search currency (USD, Euro, SAR, ₹...)")
            put("symbolModeLabel", "Symbol ($, €)")
            put("isoModeLabel", "ISO Code (USD, EUR)")
            put("symbolPrefix", "Symbol")
            put("customLabel", "Custom")
            put("apply", "Apply")
            put("close", "Close")
            put("noCurrencyFound", "No matching currency found.")
            put("worldwideLanguageTitle", "Worldwide Language")
            put("searchLanguageHint", "Search language (English, العربية, Español, Français...)")
            put("noLanguageFound", "No matching language found.")
            put("primaryEnglishBadge", "Primary")
            put("resetToEnglish", "English (Default)")
            put("footerCopyright", "All rights reserved © Trust Software Company")
            put("connectionError", "Connection Error")
            put("itemCol", "Item")
            put("valueCol", "Value")
            put("noData", "No data available")
            put("dateLabel", "Date")
            put("periodLabel", "Period")
            put("thankYouFooter", "Thank you for your business · Trust Software Company")
            put("inventoryReportTitle", "Inventory Report")
            put("backupSummaryTitle", "Backup Summary")
            put("overviewLabel", "Overview")
            put("productsStockLabel", "Products & Stock")
            put("salesInvoiceTitle", "Sales Invoice")
            put("pageLabel", "Page")

            put("msgItemOutOfStock", "Item is out of stock.")
            put("msgMaxStockReached", "Reached maximum available stock for this item.")
            put("msgMaxStockForItem", "Reached maximum available stock for {name}.")
            put("msgAddedToInvoice", "Added {name} to the invoice.")
            put("msgInvoiceCleared", "Invoice cleared.")
            put("msgSelectProductFirst", "Select a product and add it to the invoice first.")
            put("msgIssuedInvoicePdf", "Issued Invoice #{no} and generated PDF.")
            put("msgMaxProductsReached", "Maximum limit of {max} products reached.")
            put("msgProductNameRequired", "Product name is required.")
            put("msgAddedProduct", "Added product: {name}")
            put("msgPresetLoaded", "Updated stock and added {added} preset items (max {max} products).")
            put("msgProductDeleted", "Product deleted.")
            put("msgAllProductsDeleted", "All products deleted.")
            put("msgDebtAdded", "Debt added.")
            put("msgExpenseAdded", "Expense added.")
            put("msgOrgNameRequired", "Organization name is required.")
            put("msgSettingsSaved", "Settings saved.")
            put("msgCurrencyUpdated", "Currency updated to {cur}.")
            put("msgSalesReset", "Sales reset and all invoices deleted.")
            put("msgTrialStarted", "Subscription activated (7-day free trial).")
            put("msgInvalidSubPassword", "Invalid subscription password.")
            put("msgSubActivated", "Subscription activated ({plan}).")
            put("msgInvalidStopPassword", "Invalid password to stop subscription.")
            put("msgSubStopped", "Subscription stopped.")
            put("msgBackupRestored", "Backup restored (subscription status unchanged; capped at {max} products).")
            put("msgInvalidBackupFile", "Invalid file. Select a JSON backup file created by this program.")
            put("msgJsonBackupSaved", "Restorable JSON backup saved.")
            put("msgCsvSaved", "CSV report saved.")
            put("msgInventoryPdfGenerated", "Inventory PDF report generated.")
            put("msgPdfBackupGenerated", "PDF backup generated.")
        }

        fun fromMap(map: Map<String, String>): AppStrings = AppStrings(map)
    }
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings() }
val LocalLanguageCode = staticCompositionLocalOf { WorldLanguages.DEFAULT_CODE }
