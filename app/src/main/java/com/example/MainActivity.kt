package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.LocalPosRepository
import com.example.data.PosRepository
import com.example.model.AppStrings
import com.example.model.AppTranslations
import com.example.model.LocalAppStrings
import com.example.model.LocalLanguageCode
import com.example.model.PosCalculators
import com.example.model.ReportRange
import com.example.model.WorldLanguages
import com.example.ui.components.CurrencyPickerDialog
import com.example.ui.components.FlashMessageBanner
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.LedgerCard
import com.example.ui.components.PosTopHeader
import com.example.ui.components.SubscriptionLockedCard
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateAccountScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ManageScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PinSetupScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SubscriptionSection
import com.example.ui.theme.TrustPosTheme
import com.example.util.PdfAndExportHelper
import com.example.util.PinSecurity
import com.example.util.isDeviceOnline
import com.example.util.observeNetworkOnline
import com.example.viewmodel.FlashKey
import com.example.viewmodel.MainDestination
import com.example.viewmodel.ManageSection
import com.example.viewmodel.PosDashboardData
import com.example.viewmodel.PosViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrustPosTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val rootContext = LocalContext.current
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    var localModeEnabled by remember { mutableStateOf(getSavedLocalMode(rootContext)) }
    var localProfileCreated by remember { mutableStateOf(getSavedLocalProfileCreated(rootContext)) }
    var showCreateAccount by remember { mutableStateOf(false) }
    var hasPin by remember { mutableStateOf(PinSecurity.hasPin(rootContext)) }
    var isPinUnlocked by remember { mutableStateOf(!hasPin) }
    var languageCode by remember { mutableStateOf(getSavedLanguageCode(rootContext)) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    val strings = remember(languageCode) { AppTranslations.forCode(rootContext, languageCode) }
    val layoutDirection = if (WorldLanguages.isRtl(languageCode)) LayoutDirection.Rtl else LayoutDirection.Ltr
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, user?.uid, localModeEnabled, localProfileCreated, hasPin) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val suppressed = PinSecurity.consumeSuppressAutoLock()
                if (!suppressed && user == null && localModeEnabled && localProfileCreated && (hasPin || PinSecurity.hasPin(rootContext))) {
                    hasPin = PinSecurity.hasPin(rootContext)
                    isPinUnlocked = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(user?.uid) {
        if (user != null && localModeEnabled) {
            localModeEnabled = false
            showCreateAccount = false
            saveLocalMode(rootContext, false)
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLanguageCode provides languageCode,
        LocalLayoutDirection provides layoutDirection
    ) {
        if (user == null && !localModeEnabled && showCreateAccount) {
            CreateAccountScreen(
                languageCode = languageCode,
                onOpenLanguagePicker = { showLanguagePicker = true },
                onBack = { showCreateAccount = false },
                onCreateAccount = { ownerName, businessName, phone, city, birthDate, pinCode ->
                    LocalPosRepository(rootContext).saveBusinessProfile(
                        ownerName = ownerName,
                        businessName = businessName,
                        phone = phone,
                        city = city,
                        birthDate = birthDate
                    )
                    PinSecurity.savePin(rootContext, pinCode)
                    hasPin = true
                    saveLocalProfileCreated(rootContext, true)
                    saveLocalMode(rootContext, true)
                    isPinUnlocked = true
                    localProfileCreated = true
                    showCreateAccount = false
                    localModeEnabled = true
                }
            )
        } else if (user == null && (!localModeEnabled || !localProfileCreated)) {
            AuthScreen(
                languageCode = languageCode,
                onOpenLanguagePicker = { showLanguagePicker = true },
                onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ },
                onContinueLocal = {
                    if (localProfileCreated) {
                        localModeEnabled = true
                        saveLocalMode(rootContext, true)
                        hasPin = PinSecurity.hasPin(rootContext)
                        isPinUnlocked = !hasPin
                    } else {
                        showCreateAccount = true
                    }
                }
            )
        } else if (user == null && !hasPin) {
            val savedBusinessName = remember(localModeEnabled, localProfileCreated) {
                LocalPosRepository.readSavedBusinessName(rootContext)
            }
            PinSetupScreen(
                businessName = savedBusinessName,
                languageCode = languageCode,
                onOpenLanguagePicker = { showLanguagePicker = true },
                onPinSet = { newPin ->
                    PinSecurity.savePin(rootContext, newPin)
                    hasPin = true
                    isPinUnlocked = true
                }
            )
        } else if (user == null && hasPin && !isPinUnlocked) {
            val savedBusinessName = remember(localModeEnabled, localProfileCreated) {
                LocalPosRepository.readSavedBusinessName(rootContext)
            }
            PinLockScreen(
                businessName = savedBusinessName,
                languageCode = languageCode,
                onOpenLanguagePicker = { showLanguagePicker = true },
                onUnlocked = { isPinUnlocked = true }
            )
        } else if (user == null) {
            val localUid = LocalPosRepository.LOCAL_USER_ID
            androidx.compose.runtime.key(localUid) {
                val viewModel: PosViewModel = viewModel(
                    key = localUid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val devId = getOrCreateDeviceId(app)
                            PosViewModel(
                                repository = LocalPosRepository(app),
                                currentUserId = localUid,
                                deviceId = devId
                            )
                        }
                    }
                )
                TrustPosShell(
                    viewModel = viewModel,
                    languageCode = languageCode,
                    isLocalMode = true,
                    onExitLocalMode = {
                        hasPin = PinSecurity.hasPin(rootContext)
                        if (hasPin) {
                            isPinUnlocked = false
                        } else {
                            localModeEnabled = false
                            saveLocalMode(rootContext, false)
                        }
                    },
                    onOpenLanguagePicker = { showLanguagePicker = true }
                )
            }
        } else {
            val uid = user.uid
            androidx.compose.runtime.key(uid) {
                val viewModel: PosViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            try {
                                db.firestoreSettings = firestoreSettings {
                                    setLocalCacheSettings(
                                        persistentCacheSettings {
                                            setSizeBytes(100L * 1024L * 1024L)
                                        }
                                    )
                                }
                            } catch (_: IllegalStateException) {
                                // Already started with existing settings
                            }
                            val devId = getOrCreateDeviceId(app)
                            PosViewModel(
                                repository = PosRepository(db, isOnline = { isDeviceOnline(app) }),
                                currentUserId = uid,
                                deviceId = devId
                            )
                        }
                    }
                )
                TrustPosShell(
                    viewModel = viewModel,
                    languageCode = languageCode,
                    isLocalMode = false,
                    onExitLocalMode = {},
                    onOpenLanguagePicker = { showLanguagePicker = true }
                )
            }
        }

        if (showLanguagePicker) {
            LanguagePickerDialog(
                currentLanguageCode = languageCode,
                onSelectLanguage = { selected ->
                    val norm = WorldLanguages.normalizeCode(selected)
                    languageCode = norm
                    saveLanguageCode(rootContext, norm)
                    showLanguagePicker = false
                },
                onDismiss = { showLanguagePicker = false }
            )
        }
    }
}

private fun getSavedLanguageCode(context: Context): String {
    val prefs = context.getSharedPreferences("trust_pos_prefs", Context.MODE_PRIVATE)
    val saved = prefs.getString("app_language", WorldLanguages.DEFAULT_CODE)
    return WorldLanguages.normalizeCode(saved ?: WorldLanguages.DEFAULT_CODE)
}

private fun saveLanguageCode(context: Context, code: String) {
    val prefs = context.getSharedPreferences("trust_pos_prefs", Context.MODE_PRIVATE)
    prefs.edit().putString("app_language", WorldLanguages.normalizeCode(code)).apply()
}

private fun getSavedLocalMode(context: Context): Boolean {
    val prefs = context.getSharedPreferences("trust_pos_prefs", Context.MODE_PRIVATE)
    return prefs.getBoolean("local_mode_enabled", false)
}

private fun saveLocalMode(context: Context, enabled: Boolean) {
    val prefs = context.getSharedPreferences("trust_pos_prefs", Context.MODE_PRIVATE)
    prefs.edit().putBoolean("local_mode_enabled", enabled).apply()
}

private fun getSavedLocalProfileCreated(context: Context): Boolean {
    val prefs = context.getSharedPreferences("trust_pos_prefs", Context.MODE_PRIVATE)
    return prefs.getBoolean("local_profile_created", false)
}

private fun saveLocalProfileCreated(context: Context, created: Boolean) {
    val prefs = context.getSharedPreferences("trust_pos_prefs", Context.MODE_PRIVATE)
    prefs.edit().putBoolean("local_profile_created", created).apply()
}

private fun localizedDestLabel(dest: MainDestination, s: AppStrings): String = when (dest) {
    MainDestination.POS -> s.navPos
    MainDestination.INVOICES -> s.navInvoices
    MainDestination.INVENTORY -> s.navInventory
    MainDestination.REPORTS -> s.navReports
    MainDestination.MANAGE -> s.navManage
}

private fun localizedRangeText(range: ReportRange, s: AppStrings): String = when (range) {
    ReportRange.TODAY -> s.rangeToday
    ReportRange.WEEK -> s.rangeWeek
    ReportRange.MONTH -> s.rangeMonth
    ReportRange.QUARTER -> s.rangeQuarter
    ReportRange.YEAR -> s.rangeYear
    ReportRange.ALL -> s.rangeAll
}

private fun getOrCreateDeviceId(context: Context): String {
    val prefs = context.getSharedPreferences("trust_pos_prefs", Context.MODE_PRIVATE)
    val existing = prefs.getString("device_id", null)
    if (!existing.isNullOrBlank()) return existing
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    val suffix = (1..6).map { chars.random() }.joinToString("")
    val created = "THQ-$suffix"
    prefs.edit().putString("device_id", created).apply()
    return created
}

@Composable
private fun TrustPosShell(
    viewModel: PosViewModel,
    languageCode: String,
    isLocalMode: Boolean,
    onExitLocalMode: () -> Unit,
    onOpenLanguagePicker: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val isOnline by remember(context) { observeNetworkOnline(context) }
        .collectAsStateWithLifecycle(initialValue = isDeviceOnline(context))

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    var pendingJsonBackup by remember { mutableStateOf<String?>(null) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showPaymentCurrencyPicker by remember { mutableStateOf(false) }

    val createJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingJsonBackup
        pendingJsonBackup = null
        if (uri != null && json != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                viewModel.showFlashKey(FlashKey.JSON_BACKUP_SAVED)
            } catch (e: Exception) {
                viewModel.showFlash(e.message ?: "Error", isError = true)
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && csv != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                viewModel.showFlashKey(FlashKey.CSV_SAVED)
            } catch (e: Exception) {
                viewModel.showFlash(e.message ?: "Error", isError = true)
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val data = (uiState as? UiState.Success<PosDashboardData>)?.data ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                viewModel.restoreBackup(data, text)
            } catch (e: Exception) {
                viewModel.showFlashKey(FlashKey.INVALID_BACKUP_FILE, isError = true)
            }
        }
    }

    val loadedData = (uiState as? UiState.Success<PosDashboardData>)?.data
    val loadedSubStatus = loadedData?.let { PosCalculators.getSubscriptionStatus(it.config, nowMs) }
    val isSubInactive = loadedData != null && loadedSubStatus != null && !loadedSubStatus.active

    BackHandler(enabled = !isSubInactive && draft.activeDestination != MainDestination.POS) {
        viewModel.selectDestination(MainDestination.POS)
    }

    val navItems = listOf(
        NavTabItem(MainDestination.POS, Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
        NavTabItem(MainDestination.INVOICES, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
        NavTabItem(MainDestination.INVENTORY, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
        NavTabItem(MainDestination.REPORTS, Icons.Filled.Assessment, Icons.Outlined.Assessment),
        NavTabItem(MainDestination.MANAGE, Icons.Filled.Tune, Icons.Outlined.Tune)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !isSubInactive) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navItems.forEach { item ->
                            val selected = draft.activeDestination == item.dest
                            val destLabel = localizedDestLabel(item.dest, s)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.filledIcon else item.outlinedIcon,
                                        contentDescription = destLabel
                                    )
                                },
                                label = { Text(destLabel) },
                                modifier = Modifier.testTag("nav_${item.dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isSubInactive) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        navItems.forEach { item ->
                            val selected = draft.activeDestination == item.dest
                            val destLabel = localizedDestLabel(item.dest, s)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(item.dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.filledIcon else item.outlinedIcon,
                                        contentDescription = destLabel
                                    )
                                },
                                label = { Text(destLabel) },
                                modifier = Modifier.testTag("rail_${item.dest.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LedgerCard(title = s.connectionError) {
                                    Text(state.message, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            val subStatus = PosCalculators.getSubscriptionStatus(data.config, nowMs)
                            val trialEndedOrExpired = !subStatus.active && (subStatus.expired || data.config.trialUsed)
                            val scrollState = rememberScrollState()

                            LaunchedEffect(data.config.subActive, data.config.subExpiresAt, subStatus.expired) {
                                if (data.config.subActive && subStatus.expired) {
                                    viewModel.expireSubscriptionPermanently(data.config)
                                }
                            }

                            LaunchedEffect(subStatus.active) {
                                if (!subStatus.active &&
                                    (draft.activeDestination != MainDestination.MANAGE || draft.activeManageSection != ManageSection.SUBSCRIPTION)
                                ) {
                                    viewModel.openSubscription()
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .widthIn(max = 920.dp)
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PosTopHeader(
                                    config = data.config,
                                    subStatus = subStatus,
                                    languageCode = languageCode,
                                    allowCurrencyEdit = !trialEndedOrExpired,
                                    onLanguageClick = onOpenLanguagePicker,
                                    onCurrencyClick = { showCurrencyPicker = true },
                                    onBadgeClick = { viewModel.openSubscription() },
                                    onSignOutClick = {
                                        if (isLocalMode) {
                                            onExitLocalMode()
                                        } else {
                                            signOut(credentialManager, scope)
                                        }
                                    }
                                )

                                if (isLocalMode) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("local_mode_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CloudOff,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Text(
                                                text = "All data is stored locally on your device.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                } else if (!isOnline) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("offline_mode_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CloudOff,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Text(
                                                text = if (languageCode.startsWith("ar")) {
                                                    "وضع عدم الاتصال — التعديلات والفواتير تُحفظ على الجهاز وتُزامَن تلقائياً عند عودة الإنترنت."
                                                } else {
                                                    "Offline mode — changes are saved locally and sync automatically when back online."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }

                                FlashMessageBanner(
                                    banner = draft.flashBanner,
                                    onDismiss = viewModel::clearFlash
                                )

                                val isSubscriptionScreen = draft.activeDestination == MainDestination.MANAGE &&
                                    draft.activeManageSection == ManageSection.SUBSCRIPTION

                                if (!subStatus.active && !isSubscriptionScreen) {
                                    SubscriptionSection(
                                        config = data.config,
                                        subStatus = subStatus,
                                        deviceId = viewModel.deviceId,
                                        paymentCurrencyCode = draft.paymentCurrencyCode,
                                        onSelectPaymentCurrency = viewModel::selectPaymentCurrency,
                                        onOpenPaymentCurrencyPicker = { showPaymentCurrencyPicker = true },
                                        onStartTrial = { viewModel.startTrial(data.config) },
                                        onActivateSub = { plan, pw -> viewModel.activateSubscription(data.config, plan, pw) },
                                        onStopSub = { pw, onDone -> viewModel.stopSubscription(data.config, pw, onDone) }
                                    )
                                } else {
                                    when (draft.activeDestination) {
                                        MainDestination.POS -> PosScreen(
                                            config = data.config,
                                            products = data.products,
                                            draft = draft,
                                            subStatus = subStatus,
                                            onSelectProduct = viewModel::selectProductForPos,
                                            onAddToCart = viewModel::addProductToCart,
                                            onUpdateCartQty = viewModel::updateCartItemQty,
                                            onDiscountChange = viewModel::updateDiscountText,
                                            onClearCart = viewModel::clearCart,
                                            onIssueAndPdf = {
                                                viewModel.issueInvoice(data) { issued ->
                                                    val pdfFile = PdfAndExportHelper.generateInvoicePdf(context, data.config, issued, s)
                                                    PinSecurity.suppressNextAutoLock()
                                                    PdfAndExportHelper.shareFile(
                                                        context,
                                                        pdfFile,
                                                        "application/pdf",
                                                        "${s.invoiceHash}${issued.formattedNo()}"
                                                    )
                                                }
                                            },
                                            onQuickGoInventory = { viewModel.selectDestination(MainDestination.INVENTORY) }
                                        )

                                        MainDestination.INVOICES -> InvoicesScreen(
                                            config = data.config,
                                            invoices = data.invoices,
                                            onExportInvoicePdf = { inv ->
                                                val file = PdfAndExportHelper.generateInvoicePdf(context, data.config, inv, s)
                                                PinSecurity.suppressNextAutoLock()
                                                PdfAndExportHelper.shareFile(
                                                    context,
                                                    file,
                                                    "application/pdf",
                                                    "${s.invoiceHash}${inv.formattedNo()}"
                                                )
                                            },
                                            onPrintInvoice = { inv ->
                                                val file = PdfAndExportHelper.generateInvoicePdf(context, data.config, inv, s)
                                                PinSecurity.suppressNextAutoLock()
                                                PdfAndExportHelper.printPdfFile(context, file, "Invoice-${inv.formattedNo()}")
                                            }
                                        )

                                        MainDestination.INVENTORY -> InventoryScreen(
                                            config = data.config,
                                            products = data.products,
                                            isBusy = draft.isBusy,
                                            onLoadGroceryPreset = { viewModel.loadGroceryPreset(data.products) },
                                            onDeleteAllProducts = { viewModel.deleteAllProducts(data.products) },
                                            onAddProduct = { name, cat, cost, price, stock ->
                                                viewModel.addProduct(name, cat, cost, price, stock, data.products.size)
                                            },
                                            onDeleteProduct = viewModel::deleteProduct
                                        )

                                        MainDestination.REPORTS -> ReportsScreen(
                                            config = data.config,
                                            products = data.products,
                                            invoices = data.invoices,
                                            expenses = data.expenses,
                                            debts = data.debts,
                                            selectedRange = draft.reportRange,
                                            onSelectRange = viewModel::setReportRange,
                                            onExportPdf = {
                                                val yr = Calendar.getInstance().get(Calendar.YEAR)
                                                val rep = PosCalculators.buildInventoryReport(
                                                    draft.reportRange, data.products, data.invoices, data.expenses, data.debts
                                                )
                                                val (mRows, mTotal) = PosCalculators.buildMonthlySales(
                                                    yr, data.products, data.invoices, data.expenses
                                                )
                                                val rLabel = localizedRangeText(draft.reportRange, s)
                                                val file = PdfAndExportHelper.generateInventoryReportPdf(
                                                    context, data.config, rep, data.products, mRows, mTotal, rLabel, yr, s, languageCode
                                                )
                                                PinSecurity.suppressNextAutoLock()
                                                PdfAndExportHelper.shareFile(context, file, "application/pdf", s.inventoryReportTitle)
                                                viewModel.showFlashKey(FlashKey.INVENTORY_PDF_GENERATED)
                                            },
                                            onExportCsv = {
                                                val yr = Calendar.getInstance().get(Calendar.YEAR)
                                                val rep = PosCalculators.buildInventoryReport(
                                                    draft.reportRange, data.products, data.invoices, data.expenses, data.debts
                                                )
                                                val (mRows, mTotal) = PosCalculators.buildMonthlySales(
                                                    yr, data.products, data.invoices, data.expenses
                                                )
                                                val rLabel = localizedRangeText(draft.reportRange, s)
                                                pendingCsvContent = PdfAndExportHelper.buildInventoryCsv(
                                                    data.config, rep, data.products, mRows, mTotal, rLabel, yr, s, languageCode
                                                )
                                                val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                                PinSecurity.suppressNextAutoLock()
                                                createCsvLauncher.launch("inventory-report-$dateTag.csv")
                                            },
                                            onPrintReport = {
                                                val yr = Calendar.getInstance().get(Calendar.YEAR)
                                                val rep = PosCalculators.buildInventoryReport(
                                                    draft.reportRange, data.products, data.invoices, data.expenses, data.debts
                                                )
                                                val (mRows, mTotal) = PosCalculators.buildMonthlySales(
                                                    yr, data.products, data.invoices, data.expenses
                                                )
                                                val rLabel = localizedRangeText(draft.reportRange, s)
                                                val file = PdfAndExportHelper.generateInventoryReportPdf(
                                                    context, data.config, rep, data.products, mRows, mTotal, rLabel, yr, s, languageCode
                                                )
                                                PinSecurity.suppressNextAutoLock()
                                                PdfAndExportHelper.printPdfFile(context, file, "TrustPOS-Inventory-Report")
                                            }
                                        )

                                        MainDestination.MANAGE -> ManageScreen(
                                            activeSection = draft.activeManageSection,
                                            subStatus = subStatus,
                                            config = data.config,
                                            debts = data.debts,
                                            expenses = data.expenses,
                                            invoices = data.invoices,
                                            deviceId = viewModel.deviceId,
                                            languageCode = languageCode,
                                            paymentCurrencyCode = draft.paymentCurrencyCode,
                                            isBusy = draft.isBusy,
                                            onSelectSection = viewModel::openManageSection,
                                            onAddDebt = viewModel::addDebt,
                                            onDeleteDebt = viewModel::deleteDebt,
                                            onAddExpense = viewModel::addExpense,
                                            onDeleteExpense = viewModel::deleteExpense,
                                            onSaveSettings = viewModel::saveSettings,
                                            onOpenCurrencyPicker = { showCurrencyPicker = true },
                                            onOpenLanguagePicker = onOpenLanguagePicker,
                                            onSelectPaymentCurrency = viewModel::selectPaymentCurrency,
                                            onOpenPaymentCurrencyPicker = { showPaymentCurrencyPicker = true },
                                            onExportBackupPdf = {
                                                val file = PdfAndExportHelper.generateBackupPdf(
                                                    context, data.config, data.products, data.invoices, data.expenses, data.debts, s
                                                )
                                                PinSecurity.suppressNextAutoLock()
                                                PdfAndExportHelper.shareFile(context, file, "application/pdf", s.pdfBackup)
                                                viewModel.showFlashKey(FlashKey.PDF_BACKUP_GENERATED)
                                            },
                                            onExportBackupJson = {
                                                pendingJsonBackup = viewModel.buildBackupJson(data)
                                                val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                                PinSecurity.suppressNextAutoLock()
                                                createJsonLauncher.launch("Backup-$dateTag.json")
                                            },
                                            onRestoreBackupJson = {
                                                PinSecurity.suppressNextAutoLock()
                                                openJsonLauncher.launch(arrayOf("application/json", "*/*"))
                                            },
                                            onResetSales = { viewModel.resetSales(data.invoices) },
                                            onStartTrial = { viewModel.startTrial(data.config) },
                                            onActivateSub = { plan, pw -> viewModel.activateSubscription(data.config, plan, pw) },
                                            onStopSub = { pw, onDone -> viewModel.stopSubscription(data.config, pw, onDone) }
                                        )
                                    }
                                }

                                Text(
                                    text = s.footerCopyright,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .padding(top = 6.dp, bottom = 12.dp)
                                )
                            }

                            if (showCurrencyPicker) {
                                CurrencyPickerDialog(
                                    currentCurrency = data.config.currency,
                                    onSelectCurrency = { selected ->
                                        viewModel.updateCurrency(data.config, selected)
                                        showCurrencyPicker = false
                                    },
                                    onDismiss = { showCurrencyPicker = false }
                                )
                            }

                            if (showPaymentCurrencyPicker) {
                                CurrencyPickerDialog(
                                    currentCurrency = draft.paymentCurrencyCode,
                                    onSelectCurrency = { selected ->
                                        viewModel.selectPaymentCurrency(selected)
                                        showPaymentCurrencyPicker = false
                                    },
                                    onDismiss = { showPaymentCurrencyPicker = false },
                                    titleOverride = s.paymentCurrency,
                                    initialIsoCodeMode = true,
                                    showPlanEquivalent = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NavTabItem(
    val dest: MainDestination,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
)
