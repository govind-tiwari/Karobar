package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import com.example.notifications.KarobarMessagingService
import com.example.notifications.NotificationHelper
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import com.example.auth.AuthScreen
import com.example.auth.BiometricLockHelper
import com.example.auth.authStateFlow
import com.example.ui.theme.KarobarHaptics
import com.example.ui.theme.KarobarMotion
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.leftEdgeSwipeBack
import com.example.auth.reauthenticateWithGoogle
import com.example.auth.signOut
import com.example.data.local.LekhaDatabase
import com.example.data.local.PartyEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.domain.GstCalculator
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.VoucherType
import com.example.notifications.NotificationScheduler
import com.example.ocr.ParsedBillDraft
import com.example.ui.AppLocalization
import com.example.ui.LekhaViewModel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.pdf.InvoicePdfGenerator
import com.example.ui.screens.BulkRemindersScreen
import com.example.ui.screens.BusinessCardScreen
import com.example.ui.screens.RecurringBillsScreen
import com.example.ui.screens.StaffAndAuditScreen
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.CashBankScreen
import com.example.ui.screens.ContactSupportScreen
import com.example.ui.screens.CreateInvoiceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.GodownsScreen
import com.example.ui.screens.InvoiceDetailScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ItemsScreen
import com.example.ui.screens.OcrBillScannerSheet
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.PartyDetailScreen
import com.example.ui.screens.RecordPaymentBottomSheet
import com.example.ui.screens.RecycleBinScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.LekhaBillTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_PARTIES = "parties"
const val ROUTE_PARTY_DETAIL = "party_detail"
const val ROUTE_ITEMS = "items"
const val ROUTE_INVOICES = "invoices"
const val ROUTE_CREATE_INVOICE = "create_invoice"
const val ROUTE_INVOICE_DETAIL = "invoice_detail"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_BUSINESS_SETUP = "business_setup"
const val ROUTE_TOOLS = "tools"
const val ROUTE_REPORTS = "reports"
const val ROUTE_CASH_BANK = "cash_bank"
const val ROUTE_EXPENSES = "expenses"
const val ROUTE_GODOWNS = "godowns"
const val ROUTE_RECYCLE_BIN = "recycle_bin"
const val ROUTE_RECURRING = "recurring"
const val ROUTE_BUSINESS_CARD = "business_card"
const val ROUTE_BULK_REMINDERS = "bulk_reminders"
const val ROUTE_STAFF = "staff"
const val ROUTE_ITEM_DETAIL = "item_detail"
const val ROUTE_STAFF_ATTENDANCE = "staff_attendance"
const val ROUTE_LOYALTY = "loyalty"
const val ROUTE_INVOICE_SETTINGS = "invoice_settings"
const val ROUTE_GST_FINDER = "gst_finder"
const val ROUTE_CA_EXPORT = "ca_export"
const val ROUTE_PRICING = "pricing"
const val ROUTE_CONTACT_SUPPORT = "contact_support"

private data class TopTabItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : FragmentActivity() {
  private val sharedImageUriState = mutableStateOf<Uri?>(null)
  private val notificationRouteState = mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    extractSharedImageUri(intent)?.let { sharedImageUriState.value = it }
    extractNotificationRoute(intent)?.let { notificationRouteState.value = it }
    enableEdgeToEdge()
    setContent {
      LekhaRoot(
        sharedImageUri = sharedImageUriState.value,
        onConsumeSharedImageUri = { sharedImageUriState.value = null },
        notificationRoute = notificationRouteState.value,
        onConsumeNotificationRoute = { notificationRouteState.value = null },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    extractSharedImageUri(intent)?.let { sharedImageUriState.value = it }
    extractNotificationRoute(intent)?.let { notificationRouteState.value = it }
  }

  private fun extractNotificationRoute(intent: Intent?): String? {
    val route = intent?.getStringExtra(NotificationHelper.EXTRA_NAV_ROUTE)?.trim()
    return route?.takeIf { it.isNotBlank() }
  }

  private fun extractSharedImageUri(intent: Intent?): Uri? {
    if (intent?.action != Intent.ACTION_SEND) return null
    return if (Build.VERSION.SDK_INT >= 33) {
      intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
      @Suppress("DEPRECATION")
      intent.getParcelableExtra(Intent.EXTRA_STREAM)
    }
  }
}

@Composable
fun LekhaRoot(
  sharedImageUri: Uri? = null,
  onConsumeSharedImageUri: () -> Unit = {},
  notificationRoute: String? = null,
  onConsumeNotificationRoute: () -> Unit = {},
) {
  val context = LocalContext.current
  val prefs = remember(context) { UserPreferences(context.applicationContext) }
  val themeModeOrNull by prefs.themeMode.collectAsStateWithLifecycle(initialValue = null)
  val appLanguageOrNull by prefs.appLanguage.collectAsStateWithLifecycle(initialValue = null)
  val biometricEnabledOrNull by prefs.biometricLockEnabled.collectAsStateWithLifecycle(initialValue = null)
  val prefsReady = themeModeOrNull != null && appLanguageOrNull != null && biometricEnabledOrNull != null
  val themeMode = themeModeOrNull ?: "LIGHT"
  val appLanguage = appLanguageOrNull ?: "en"
  val biometricEnabled = biometricEnabledOrNull ?: false
  val strings = remember(appLanguage) { AppLocalization.forLang(appLanguage) }
  var biometricUnlocked by rememberSaveable { mutableStateOf(false) }

  val darkTheme =
    when (themeMode) {
      "LIGHT" -> false
      "DARK" -> true
      else -> isSystemInDarkTheme()
    }

  val hostActivity = context as? FragmentActivity
  LaunchedEffect(darkTheme, hostActivity) {
    hostActivity?.enableEdgeToEdge(
      statusBarStyle =
        if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
      navigationBarStyle =
        if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
    )
  }

  val firebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
  val authFlow = remember(firebaseReady) {
    if (firebaseReady) Firebase.auth.authStateFlow() else kotlinx.coroutines.flow.flowOf<FirebaseUser?>(null)
  }
  val currentUser by authFlow.collectAsStateWithLifecycle(
    initialValue = if (firebaseReady) Firebase.auth.currentUser else null,
  )

  LekhaBillTheme(darkTheme = darkTheme) {
    if (!prefsReady) {
      KarobarSplashLoadingScreen()
      return@LekhaBillTheme
    }
    val activity = context as? FragmentActivity
    val needsBioGate =
      biometricEnabled && !biometricUnlocked && BiometricLockHelper.isBiometricAvailable(context) && activity != null

    if (needsBioGate) {
      LaunchedEffect(Unit) {
        BiometricLockHelper.promptUnlock(
          activity = activity,
          onSuccess = { biometricUnlocked = true },
          onError = {},
        )
      }
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(24.dp),
        ) {
          Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("Karobar is Locked", style = MaterialTheme.typography.headlineSmall)
          Button(
            onClick = {
              BiometricLockHelper.promptUnlock(
                activity = activity,
                onSuccess = { biometricUnlocked = true },
                onError = {},
              )
            }
          ) { Text("Unlock with Biometrics") }
        }
      }
      return@LekhaBillTheme
    }

    val user = currentUser
    if (user == null) {
      val uiScope = rememberCoroutineScope()
      AuthScreen(
        onAuthSuccess = {},
        appLanguage = appLanguage,
        onSetLanguage = { lang -> uiScope.launch { prefs.setAppLanguage(lang) } },
      )
    } else {
      key(user.uid) {
        val viewModel: LekhaViewModel =
          viewModel(
            key = user.uid,
            factory =
              viewModelFactory {
                initializer {
                  val app = context.applicationContext
                  val firestoreDbId = app.getString(R.string.firestore_database_id)
                  val firestore = FirebaseFirestore.getInstance(firestoreDbId)
                  val dao = LekhaDatabase.getInstance(app).lekhaDao()
                  val syncRepo = FirestoreSyncRepository(firestore, dao)
                  LekhaViewModel(
                    dao = dao,
                    syncRepo = syncRepo,
                    prefs = prefs,
                    currentUserId = user.uid,
                  )
                }
              },
          )
        LekhaAuthenticatedShell(
          viewModel = viewModel,
          userEmail = user.email,
          themeMode = themeMode,
          appLanguage = appLanguage,
          biometricEnabled = biometricEnabled,
          strings = strings,
          sharedImageUri = sharedImageUri,
          onConsumeSharedImageUri = onConsumeSharedImageUri,
          notificationRoute = notificationRoute,
          onConsumeNotificationRoute = onConsumeNotificationRoute,
          prefs = prefs,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LekhaAuthenticatedShell(
  viewModel: LekhaViewModel,
  userEmail: String?,
  themeMode: String,
  appLanguage: String,
  biometricEnabled: Boolean,
  strings: com.example.ui.AppStrings,
  sharedImageUri: Uri?,
  onConsumeSharedImageUri: () -> Unit,
  notificationRoute: String?,
  onConsumeNotificationRoute: () -> Unit,
  prefs: UserPreferences,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val businessesLoaded by viewModel.businessesLoaded.collectAsStateWithLifecycle()
  val initialCloudSyncDone by viewModel.initialCloudSyncDone.collectAsStateWithLifecycle()
  val businesses by viewModel.businesses.collectAsStateWithLifecycle()
  val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
  val partiesWithBalance by viewModel.partiesWithBalance.collectAsStateWithLifecycle()
  val items by viewModel.items.collectAsStateWithLifecycle()
  val invoices by viewModel.invoices.collectAsStateWithLifecycle()
  val deletedInvoices by viewModel.deletedInvoices.collectAsStateWithLifecycle()
  val payments by viewModel.payments.collectAsStateWithLifecycle()
  val categories by viewModel.categories.collectAsStateWithLifecycle()
  val godowns by viewModel.godowns.collectAsStateWithLifecycle()
  val itemGodownStocks by viewModel.itemGodownStocks.collectAsStateWithLifecycle()
  val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
  val partyItemPrices by viewModel.partyItemPrices.collectAsStateWithLifecycle()
  val bankAccounts by viewModel.bankAccounts.collectAsStateWithLifecycle()
  val cashBankTxns by viewModel.cashBankTxns.collectAsStateWithLifecycle()
  val expenses by viewModel.expenses.collectAsStateWithLifecycle()
  val partyReminders by viewModel.partyReminders.collectAsStateWithLifecycle()
  val itemSerials by viewModel.itemSerials.collectAsStateWithLifecycle()
  val fxRates by viewModel.fxRates.collectAsStateWithLifecycle()
  val recurringTemplates by viewModel.recurringTemplates.collectAsStateWithLifecycle()
  val staffMembers by viewModel.staffMembers.collectAsStateWithLifecycle()
  val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
  val staffAttendance by viewModel.staffAttendance.collectAsStateWithLifecycle()
  val staffSalaryPayments by viewModel.staffSalaryPayments.collectAsStateWithLifecycle()
  val partyAddresses by viewModel.partyAddresses.collectAsStateWithLifecycle()
  val itemVariants by viewModel.itemVariants.collectAsStateWithLifecycle()
  val itemBatches by viewModel.itemBatches.collectAsStateWithLifecycle()
  val expenseLines by viewModel.expenseLines.collectAsStateWithLifecycle()
  val voucherSequences by viewModel.voucherSequences.collectAsStateWithLifecycle()
  val overdueAlertsEnabled by viewModel.overdueAlertsEnabled.collectAsStateWithLifecycle()
  val dailySummaryEnabled by viewModel.dailySummaryEnabled.collectAsStateWithLifecycle()
  val staffReminderEnabled by viewModel.staffReminderEnabled.collectAsStateWithLifecycle()
  val showHsnOnInvoice by viewModel.showHsnOnInvoice.collectAsStateWithLifecycle()
  val showBankOnInvoice by viewModel.showBankOnInvoice.collectAsStateWithLifecycle()
  val showSignatureOnInvoice by viewModel.showSignatureOnInvoice.collectAsStateWithLifecycle()
  val showFreeQtyColumn by viewModel.showFreeQtyColumn.collectAsStateWithLifecycle()
  val entitlement by viewModel.entitlementState.collectAsStateWithLifecycle()
  val accountDeletionState by viewModel.accountDeletionState.collectAsStateWithLifecycle()
  val staffInheritedPlanTier by viewModel.staffInheritedPlanTier.collectAsStateWithLifecycle()
  val inboxNotifications by viewModel.inboxNotifications.collectAsStateWithLifecycle()
  var activeUpgradeFeature by remember { mutableStateOf<com.example.domain.GatedFeature?>(null) }
  var pricingFocusTier by remember { mutableStateOf(com.example.domain.PlanTier.PLUS) }
  val appPinLockEnabled by viewModel.appPinLockEnabled.collectAsStateWithLifecycle()
  val activeStaffMember by viewModel.activeStaffMember.collectAsStateWithLifecycle()
  val activeStaffRole by viewModel.activeStaffRole.collectAsStateWithLifecycle()
  val isJoinedStaffDevice by viewModel.isJoinedStaffDevice.collectAsStateWithLifecycle()
  val thermalWidthMm by prefs.thermalWidthMm.collectAsStateWithLifecycle(initialValue = 80)
  val printerMac by prefs.printerMac.collectAsStateWithLifecycle(initialValue = "")
  val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val syncState by viewModel.syncState.collectAsStateWithLifecycle()
  val lastSyncMs by viewModel.lastSyncMs.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
  var pinUnlocked by androidx.compose.runtime.saveable.rememberSaveable(activeBusiness?.id) { mutableStateOf(false) }
  var pinEntry by remember { mutableStateOf("") }
  var pinEntryError by remember { mutableStateOf<String?>(null) }

  val snackbarHostState = remember { SnackbarHostState() }
  val appScope = rememberCoroutineScope()
  val appHaptic = LocalHapticFeedback.current
  val appView = LocalView.current
  LaunchedEffect(snackbarMessage) {
    val msg = snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearSnackbar()
  }

  val postNotifLauncher =
    androidx.activity.compose.rememberLauncherForActivityResult(
      androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { /* handled gracefully; user can always allow later in Settings */ }

  LaunchedEffect(activeBusiness?.id) {
    if (activeBusiness != null) {
      NotificationScheduler.schedulePeriodic(context)
      KarobarMessagingService.syncCurrentToken(context)
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
          context,
          android.Manifest.permission.POST_NOTIFICATIONS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val notifPrefs = context.getSharedPreferences("karobar_notif_perm", android.content.Context.MODE_PRIVATE)
        val alreadyPrompted = notifPrefs.getBoolean("prompted_once", false)
        if (!granted && !alreadyPrompted) {
          notifPrefs.edit().putBoolean("prompted_once", true).apply()
          postNotifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
      }
    }
  }

  // Prevent flashing BusinessSetupScreen before Room emits OR before reinstall cloud restore finishes
  if (!businessesLoaded || (businesses.isEmpty() && !initialCloudSyncDone)) {
    KarobarSplashLoadingScreen(
      subtitle = if (businessesLoaded && businesses.isEmpty()) "Restoring your workspace…" else null,
    )
    return
  }

  val activeBiz = activeBusiness
  if (activeBiz == null) {
    var pendingTemplates by remember { mutableStateOf<List<com.example.domain.StarterProductTemplate>>(emptyList()) }
    var pendingTypedSig by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    BusinessSetupScreen(
      existingBusiness = null,
      canNavigateBack = false,
      onNavigateBack = {},
      strings = strings,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      onLookupGstin = { gstin, cb -> viewModel.lookupGstin(gstin, cb) },
      onImportStarterCatalog = { templates -> pendingTemplates = templates },
      onSaveTypedSignatureSetup = { text, styleId, colorHex ->
        pendingTypedSig = if (text.isBlank()) null else Triple(text, styleId, colorHex)
      },
      onSaveFullSetup = { legalName, tradeName, phone, email, gstin, gstReg, stateCode, address, prefix, nextNum, upi, terms, refBy, bizType, logoPath, sigPath ->
        val typedTriple = pendingTypedSig
        viewModel.saveBusiness(
          existingId = null,
          legalName = legalName,
          tradeName = tradeName,
          phone = phone,
          email = email,
          gstin = gstin,
          gstRegistered = gstReg,
          stateCode = stateCode,
          address = address,
          invoicePrefix = prefix,
          nextInvoiceNumber = nextNum,
          upiId = upi,
          terms = terms,
          referredByCode = refBy,
          initialStarterTemplates = pendingTemplates,
          businessType = bizType,
          logoPath = logoPath,
          signaturePath = sigPath,
          typedSignatureText = typedTriple?.first,
          typedSignatureStyle = typedTriple?.second,
          typedSignatureColorHex = typedTriple?.third,
          signatureMode = if (typedTriple != null) "TYPED" else if (sigPath.isNotBlank()) "IMAGE" else null,
        )
        pendingTemplates = emptyList()
        pendingTypedSig = null
      },
      onJoinByCode = { code, onDone -> viewModel.joinBusinessWithCode(code, onDone) },
    )
    return
  }

  if (appPinLockEnabled && activeBiz.pinHash.isNotBlank() && !pinUnlocked) {
    var showForgotPinDialog by remember { mutableStateOf(false) }
    var recoveryEmailInput by remember { mutableStateOf("") }
    var recoveryError by remember { mutableStateOf<String?>(null) }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.padding(24.dp),
        ) {
          Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("${activeBiz.legalName} Locked", style = MaterialTheme.typography.headlineSmall)
          OutlinedTextField(
            value = pinEntry,
            onValueChange = { if (it.length <= 6) { pinEntry = it; pinEntryError = null } },
            label = { Text("Enter App PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            isError = pinEntryError != null,
            supportingText = pinEntryError?.let { msg -> { Text(msg) } },
            singleLine = true,
            modifier = Modifier.testTag("app_pin_input"),
          )
          Button(
            onClick = {
              if (viewModel.verifyBusinessPin(pinEntry)) {
                pinUnlocked = true
                pinEntry = ""
              } else {
                pinEntryError = "Incorrect PIN"
              }
            },
            modifier = Modifier.testTag("app_pin_unlock_btn"),
          ) { Text("Unlock") }
          TextButton(
            onClick = {
              recoveryEmailInput = ""
              recoveryError = null
              showForgotPinDialog = true
            },
            modifier = Modifier.testTag("forgot_pin_btn"),
          ) { Text("Forgot PIN?") }
        }
      }
    }
    if (showForgotPinDialog) {
      val acctEmail = userEmail.orEmpty()
      AlertDialog(
        onDismissRequest = { showForgotPinDialog = false },
        title = { Text("Recover App PIN") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (acctEmail.isNotBlank()) {
              Text("To reset your local App PIN, confirm your signed-in account email ($acctEmail) or sign out.")
              OutlinedTextField(
                value = recoveryEmailInput,
                onValueChange = { recoveryEmailInput = it; recoveryError = null },
                label = { Text("Confirm Email") },
                isError = recoveryError != null,
                supportingText = recoveryError?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pin_recovery_email_input"),
              )
            } else {
              Text("Confirm signing out to clear local App PIN lock.")
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (acctEmail.isNotBlank()) {
                if (recoveryEmailInput.trim().equals(acctEmail, ignoreCase = true)) {
                  viewModel.resetPinAfterRecovery()
                  pinUnlocked = true
                  showForgotPinDialog = false
                } else {
                  recoveryError = "Email does not match $acctEmail"
                }
              } else {
                viewModel.resetPinAfterRecovery()
                signOut(credentialManager = credentialManager, scope = scope)
              }
            },
            modifier = Modifier.testTag("confirm_pin_reset_btn"),
          ) { Text("Reset PIN") }
        },
        dismissButton = {
          TextButton(onClick = { showForgotPinDialog = false }) { Text("Cancel") }
        },
      )
    }
    return
  }

  val bizCustomConfig = remember(activeBiz.customFieldsConfigJson) {
    com.example.domain.BusinessConfigCodec.parseCustomConfig(activeBiz.customFieldsConfigJson)
  }
  var pendingThermalPrintInvoiceId by remember { mutableStateOf<String?>(null) }
  var settingsHelpTrigger by remember { mutableStateOf(0) }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

  var openAddPartyOnTab by remember { mutableStateOf(false) }
  var openAddItemOnTab by remember { mutableStateOf(false) }
  var itemsInitialFilter by remember { mutableStateOf("ALL") }
  var partiesInitialFilter by remember { mutableStateOf("ALL") }
  var editingBusinessId by remember { mutableStateOf<String?>(null) }
  var quickPaymentParty by remember { mutableStateOf<PartyEntity?>(null) }
  var showQuickPaymentPartyPicker by remember { mutableStateOf(false) }
  var showOcrSheet by remember { mutableStateOf(false) }
  var pendingOcrImageUri by remember { mutableStateOf<Uri?>(null) }
  var pendingBillDraft by remember { mutableStateOf<ParsedBillDraft?>(null) }

  LaunchedEffect(sharedImageUri) {
    if (sharedImageUri != null) {
      if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.OCR_SCAN, entitlement)) {
        activeUpgradeFeature = com.example.domain.GatedFeature.OCR_SCAN
      } else {
        pendingOcrImageUri = sharedImageUri
        showOcrSheet = true
      }
      onConsumeSharedImageUri()
    }
  }

  LaunchedEffect(notificationRoute) {
    val target = notificationRoute ?: return@LaunchedEffect
    val allowedRoutes = setOf(
      ROUTE_DASHBOARD,
      ROUTE_PARTIES,
      ROUTE_ITEMS,
      ROUTE_INVOICES,
      ROUTE_TOOLS,
      ROUTE_PRICING,
      ROUTE_STAFF_ATTENDANCE,
    )
    if (target in allowedRoutes) {
      runCatching { navController.navigate(target) { launchSingleTop = true } }
    }
    onConsumeNotificationRoute()
  }

  val topTabs =
    remember(strings) {
      listOf(
        TopTabItem(ROUTE_DASHBOARD, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        TopTabItem(ROUTE_PARTIES, strings.navParties, Icons.Filled.People, Icons.Outlined.People, "nav_parties"),
        TopTabItem(ROUTE_ITEMS, strings.navItems, Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_items"),
        TopTabItem(
          ROUTE_INVOICES,
          strings.navBills,
          Icons.AutoMirrored.Filled.ReceiptLong,
          Icons.AutoMirrored.Outlined.ReceiptLong,
          "nav_bills",
        ),
        TopTabItem(ROUTE_TOOLS, strings.navTools, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_more"),
      )
    }

  val showChrome = currentRoute in topTabs.map { it.route }

  val navHaptic = LocalHapticFeedback.current
  val navReducedMotion = LocalReducedMotion.current

  fun navigateTab(route: String) {
    KarobarHaptics.tap(navHaptic)
    navController.navigate(route) {
      popUpTo(ROUTE_DASHBOARD) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useRail && showChrome) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          Spacer(modifier = Modifier.height(12.dp))
          topTabs.forEach { tab ->
            val selected = currentRoute == tab.route
            val iconScale by animateFloatAsState(
              targetValue = if (selected) 1.12f else 1f,
              animationSpec = spring(dampingRatio = 0.58f, stiffness = 460f),
              label = "rail_icon_scale_${tab.route}",
            )
            NavigationRailItem(
              selected = selected,
              onClick = { navigateTab(tab.route) },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = tab.label,
                  modifier = if (navReducedMotion) Modifier else Modifier.graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                  },
                )
              },
              label = { Text(tab.label) },
              modifier = Modifier.testTag(tab.testTag),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f).fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
          if (currentRoute == ROUTE_DASHBOARD) {
            ExtendedFloatingActionButton(
              onClick = { navController.navigate(ROUTE_CREATE_INVOICE) },
              icon = { Icon(Icons.Filled.Add, contentDescription = null) },
              text = { Text(strings.createBill) },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.testTag("fab_create_bill"),
            )
          }
        },
        bottomBar = {
          if (!useRail && showChrome) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 0.dp,
            ) {
              topTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val iconScale by animateFloatAsState(
                  targetValue = if (selected) 1.12f else 1f,
                  animationSpec = spring(dampingRatio = 0.58f, stiffness = 460f),
                  label = "nav_icon_scale_${tab.route}",
                )
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                      modifier = if (navReducedMotion) Modifier else Modifier.graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                      },
                    )
                  },
                  label = {
                    Text(
                      tab.label,
                      maxLines = 1,
                      softWrap = false,
                      overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                  },
                  colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        val reducedMotion = LocalReducedMotion.current
        NavHost(
          navController = navController,
          startDestination = ROUTE_DASHBOARD,
          enterTransition = {
            if (reducedMotion) EnterTransition.None
            else fadeIn(tween(KarobarMotion.DURATION_STANDARD, easing = FastOutSlowInEasing)) +
              scaleIn(
                initialScale = 0.94f,
                animationSpec = tween(KarobarMotion.DURATION_STANDARD, easing = FastOutSlowInEasing),
              )
          },
          exitTransition = {
            if (reducedMotion) ExitTransition.None
            else fadeOut(tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing)) +
              scaleOut(
                targetScale = 1.03f,
                animationSpec = tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing),
              )
          },
          popEnterTransition = {
            if (reducedMotion) EnterTransition.None
            else fadeIn(tween(KarobarMotion.DURATION_STANDARD, easing = FastOutSlowInEasing)) +
              scaleIn(
                initialScale = 0.97f,
                animationSpec = tween(KarobarMotion.DURATION_STANDARD, easing = FastOutSlowInEasing),
              )
          },
          popExitTransition = {
            if (reducedMotion) ExitTransition.None
            else fadeOut(tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing)) +
              scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(KarobarMotion.DURATION_FAST, easing = FastOutSlowInEasing),
              )
          },
          modifier = Modifier
            .fillMaxSize()
            .leftEdgeSwipeBack(
              enabled = !showChrome && navController.previousBackStackEntry != null,
              onBack = { navController.popBackStack() },
            ),
        ) {
          composable(ROUTE_DASHBOARD) {
            DashboardScreen(
              activeBusiness = activeBiz,
              businesses = businesses,
              metrics = metrics,
              recentInvoices = invoices.take(8),
              syncState = syncState,
              onSelectBusiness = { id -> viewModel.selectBusiness(id) },
              onAddNewBusiness = {
                val maxBiz = com.example.domain.FeatureGate.maxBusinessesAllowed(entitlement)
                if (businesses.size >= maxBiz) {
                  activeUpgradeFeature =
                    if (maxBiz <= 1) com.example.domain.GatedFeature.SECOND_BUSINESS
                    else com.example.domain.GatedFeature.UNLIMITED_BUSINESSES
                } else {
                  editingBusinessId = null
                  navController.navigate(ROUTE_BUSINESS_SETUP)
                }
              },
              onSyncNow = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.AUTO_CLOUD_SYNC, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.AUTO_CLOUD_SYNC
                } else {
                  viewModel.syncNow(silent = false)
                }
              },
              onCreateInvoice = { navController.navigate(ROUTE_CREATE_INVOICE) },
              entitlement = entitlement,
              isJoinedStaffDevice = isJoinedStaffDevice,
              staffInheritedPlanTier = staffInheritedPlanTier,
              inboxNotifications = inboxNotifications,
              onMarkNotificationRead = { id -> viewModel.markNotificationRead(id) },
              onDeleteInboxNotification = { id -> viewModel.deleteInboxNotification(id) },
              showKarobarFooter = com.example.domain.FeatureGate.showKarobarFooter(entitlement),
              onPdfShared = {
                viewModel.onBillShared {
                  if (activeUpgradeFeature == null) {
                    activeUpgradeFeature = com.example.domain.GatedFeature.PRO_THEMES
                  }
                }
              },
              onQuickAddParty = {
                openAddPartyOnTab = true
                navigateTab(ROUTE_PARTIES)
              },
              onQuickAddItem = {
                itemsInitialFilter = "ALL"
                openAddItemOnTab = true
                navigateTab(ROUTE_ITEMS)
              },
              onQuickRecordPayment = {
                if (partiesWithBalance.isEmpty()) {
                  viewModel.postMessage("Add a party first to record a payment")
                  openAddPartyOnTab = true
                  navigateTab(ROUTE_PARTIES)
                } else {
                  showQuickPaymentPartyPicker = true
                }
              },
              onOpenInvoice = { invId -> navController.navigate("$ROUTE_INVOICE_DETAIL/$invId") },
              onOpenLowStockItems = {
                itemsInitialFilter = "LOW_STOCK"
                navigateTab(ROUTE_ITEMS)
              },
              contentPadding = innerPadding,
              onOpenCashBank = { navController.navigate(ROUTE_CASH_BANK) },
              onOpenExpenses = { navController.navigate(ROUTE_EXPENSES) },
              onOpenReports = { navController.navigate(ROUTE_REPORTS) },
              onOpenOcrScan = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.OCR_SCAN, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.OCR_SCAN
                } else {
                  pendingOcrImageUri = null
                  showOcrSheet = true
                }
              },
              onOpenPosCounter = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.POS_COUNTER, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.POS_COUNTER
                } else {
                  navController.navigate("$ROUTE_CREATE_INVOICE?pos=true")
                }
              },
              onOpenRecurring = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.RECURRING_SCHEDULES, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.RECURRING_SCHEDULES
                } else {
                  navController.navigate(ROUTE_RECURRING)
                }
              },
              onOpenBusinessCard = { navController.navigate(ROUTE_BUSINESS_CARD) },
              onShareCataloguePdf = {
                InvoicePdfGenerator.generateAndShareCatalogPdf(context, activeBiz, items).onFailure {
                  viewModel.postMessage("Catalogue PDF failed: ${it.message}")
                }
              },
              onQuickPayInvoice = { iw ->
                partiesWithBalance.firstOrNull { it.party.id == iw.invoice.partyId }?.party?.let {
                  quickPaymentParty = it
                }
              },
              partiesById = partiesWithBalance.associate { it.party.id to it.party },
              onOpenPartiesFiltered = { filterKey ->
                partiesInitialFilter = filterKey
                navigateTab(ROUTE_PARTIES)
              },
              onOpenInvoices = { navigateTab(ROUTE_INVOICES) },
              strings = strings,
              onOpenCaExport = { navController.navigate(ROUTE_CA_EXPORT) },
              canViewFinancials = activeStaffRole.canViewFinancialReports,
              dueChequesTodayCount = payments.count { !it.deleted && it.paymentMode == "CHEQUE" && it.chequeStatus == "PENDING" && (it.chequeDateMs ?: Long.MAX_VALUE) <= System.currentTimeMillis() },
              dueRemindersCount = partyReminders.count { !it.deleted && !it.completed && it.remindAtMs <= System.currentTimeMillis() },
              onMarkReminded = { pid -> viewModel.markPartyReminded(pid) },
            )
          }

          composable(ROUTE_PARTIES) {
            PartiesScreen(
              parties = partiesWithBalance,
              defaultStateCode = activeBiz.stateCode,
              openAddSheetInitially = openAddPartyOnTab,
              onConsumeInitialAddSheet = {
                openAddPartyOnTab = false
                partiesInitialFilter = "ALL"
              },
              initialFilter = partiesInitialFilter,
              onSendQuickReminder = { p ->
                InvoicePdfGenerator.sharePaymentReminder(context, activeBiz, p.party, p.balancePaise)
                viewModel.markPartyReminded(p.party.id)
              },
              onOpenPartyDetail = { partyId -> navController.navigate("$ROUTE_PARTY_DETAIL/$partyId") },
              onSaveParty = { existingId, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit ->
                viewModel.saveParty(
                  existingId = existingId,
                  name = name,
                  partyType = type,
                  phone = phone,
                  email = email,
                  gstin = gstin,
                  stateCode = stateCode,
                  billingAddress = addr,
                  openingBalancePaise = openBal,
                  creditLimitPaise = creditLimit,
                )
              },
              contentPadding = innerPadding,
              categories = categories,
              onSavePartyExtended = { existingId, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes ->
                viewModel.saveParty(
                  existingId = existingId,
                  name = name,
                  partyType = type,
                  phone = phone,
                  email = email,
                  gstin = gstin,
                  stateCode = stateCode,
                  billingAddress = addr,
                  openingBalancePaise = openBal,
                  creditLimitPaise = creditLimit,
                  pan = pan,
                  creditPeriodDays = days,
                  categoryId = catId,
                  shippingAddress = shipAddr,
                  notes = notes,
                )
              },
              onSavePartyFull = { existingId, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes, dobMs, contactPerson, customFieldsJson ->
                viewModel.saveParty(
                  existingId = existingId,
                  name = name,
                  partyType = type,
                  phone = phone,
                  email = email,
                  gstin = gstin,
                  stateCode = stateCode,
                  billingAddress = addr,
                  openingBalancePaise = openBal,
                  creditLimitPaise = creditLimit,
                  pan = pan,
                  creditPeriodDays = days,
                  categoryId = catId,
                  shippingAddress = shipAddr,
                  notes = notes,
                  dobMs = dobMs,
                  contactPerson = contactPerson,
                  customFieldsJson = customFieldsJson,
                )
              },
              onImportDeviceContacts = { contacts -> viewModel.importDeviceContacts(contacts) },
              onImportPartiesCsv = { csv -> viewModel.importPartiesCsv(csv) },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              onCreateCategory = { name -> viewModel.saveCategory(name, "PARTY") },
              strings = strings,
              defaultCreditPeriodDays = bizCustomConfig.defaultCreditDays,
              templateCustomFieldLabels = bizCustomConfig.partyFieldNames,
            )
          }

          composable(
            route = "$ROUTE_PARTY_DETAIL/{partyId}",
            arguments = listOf(navArgument("partyId") { type = NavType.StringType }),
          ) { entry ->
            val partyId = entry.arguments?.getString("partyId").orEmpty()
            val pwb = partiesWithBalance.firstOrNull { it.party.id == partyId }
            if (pwb != null) {
              PartyDetailScreen(
                business = activeBiz,
                partyWithBalance = pwb,
                invoices = invoices.filter { it.invoice.partyId == partyId },
                payments = payments.filter { it.partyId == partyId },
                onBack = { navController.popBackStack() },
                onOpenInvoice = { invId -> navController.navigate("$ROUTE_INVOICE_DETAIL/$invId") },
                onUpdateParty = { id, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit ->
                  viewModel.saveParty(
                    existingId = id,
                    name = name,
                    partyType = type,
                    phone = phone,
                    email = email,
                    gstin = gstin,
                    stateCode = stateCode,
                    billingAddress = addr,
                    openingBalancePaise = openBal,
                    creditLimitPaise = creditLimit,
                  )
                },
                onDeleteParty = { party -> viewModel.deleteParty(party) },
                onRecordPayment = { party, invoiceId, direction, mode, amountPaise, refNo, notes ->
                  viewModel.recordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes)
                },
                loyaltyEnabled = activeBiz.loyaltyEnabled,
                reminders = partyReminders.filter { it.partyId == partyId },
                onAddReminder = { title, dueDateMs ->
                  val daysAhead = ((dueDateMs - System.currentTimeMillis()) / 86_400_000L).toInt().coerceAtLeast(0)
                  viewModel.savePartyReminder(pwb.party, title, "", daysAhead)
                },
                onToggleReminder = { reminderId, _ ->
                  partyReminders.firstOrNull { it.id == reminderId }?.let { viewModel.toggleReminderCompleted(it) }
                },
                onRecordMultiPayment = { party, direction, mode, totalPaise, allocs, refNo, notes ->
                  viewModel.recordMultiInvoicePayment(party, direction, mode, totalPaise, allocs, refNo, notes)
                },
                items = items,
                partyItemPrices = partyItemPrices,
                onSavePartyItemPrice = { pid, iid, pricePaise -> viewModel.savePartyItemPrice(pid, iid, pricePaise) },
                onDeletePartyItemPrice = { priceId -> viewModel.deletePartyItemPrice(priceId) },
                categories = categories,
                bankAccounts = bankAccounts,
                onUpdatePartyFull = { id, name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, pan, days, catId, shipAddr, notes, dobMs, contactPerson, customFieldsJson ->
                  viewModel.saveParty(
                    existingId = id,
                    name = name,
                    partyType = type,
                    phone = phone,
                    email = email,
                    gstin = gstin,
                    stateCode = stateCode,
                    billingAddress = addr,
                    openingBalancePaise = openBal,
                    creditLimitPaise = creditLimit,
                    pan = pan,
                    creditPeriodDays = days,
                    categoryId = catId,
                    shippingAddress = shipAddr,
                    notes = notes,
                    dobMs = dobMs,
                    contactPerson = contactPerson,
                    customFieldsJson = customFieldsJson,
                  )
                },
                onRecordPaymentFull = { party, invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chequeStatus, chequeDateMs, bankName ->
                  viewModel.recordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chequeStatus, chequeDateMs, bankName)
                },
                onRecordPaymentWithDiscount = { party, invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chequeStatus, chequeDateMs, bankName, discPaise ->
                  viewModel.recordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chequeStatus, chequeDateMs, bankName, discPaise)
                },
                partyAddresses = partyAddresses.filter { it.partyId == partyId },
                onSavePartyAddress = { pid, label, addrLine, city, stCode, pin, isDef ->
                  viewModel.savePartyAddress(pid, label, addrLine, city, stCode, pin, isDef)
                },
                onDeletePartyAddress = { addr -> viewModel.deletePartyAddress(addr) },
                onShowMessage = { msg -> viewModel.postMessage(msg) },
                strings = strings,
                onDeletePayment = { payment -> viewModel.deletePayment(payment) },
                onUpdatePayment = { oldPayment, amountPaise, mode, refNo, notes, discPaise ->
                  viewModel.updatePayment(oldPayment, amountPaise, mode, refNo, notes, discPaise)
                },
                onUpdatePartyAddress = { exId, pid, label, addrLine, city, stCode, pin, isDef ->
                  viewModel.savePartyAddress(pid, label, addrLine, city, stCode, pin, isDef, existingId = exId)
                },
                onMarkReminded = { pid -> viewModel.markPartyReminded(pid) },
              )
            } else {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Text("Party record not found or deleted", style = MaterialTheme.typography.titleMedium)
                  OutlinedButton(onClick = { navController.popBackStack() }) { Text("Go Back") }
                }
              }
            }
          }

          composable(ROUTE_ITEMS) {
            ItemsScreen(
              items = items,
              initialFilter = itemsInitialFilter,
              openAddSheetInitially = openAddItemOnTab,
              onConsumeInitialFlags = {
                openAddItemOnTab = false
                itemsInitialFilter = "ALL"
              },
              onSaveItem = { existingId, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM ->
                viewModel.saveItem(
                  existingId = existingId,
                  name = name,
                  itemType = type,
                  sku = sku,
                  hsnSac = hsn,
                  unit = unit,
                  salePricePaise = saleP,
                  purchasePricePaise = purchP,
                  taxRateBps = taxBps,
                  taxInclusive = inclusive,
                  stockQtyMilli = stockM,
                  lowStockAlertMilli = alertM,
                )
              },
              onAdjustStock = { item, deltaMilli -> viewModel.adjustItemStock(item, deltaMilli) },
              onDeleteItem = { item -> viewModel.deleteItem(item) },
              contentPadding = innerPadding,
              business = activeBiz,
              categories = categories,
              stockMovements = stockMovements,
              onSaveItemExtended = { existingId, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack ->
                viewModel.saveItem(
                  existingId = existingId,
                  name = name,
                  itemType = type,
                  sku = sku,
                  hsnSac = hsn,
                  unit = unit,
                  salePricePaise = saleP,
                  purchasePricePaise = purchP,
                  taxRateBps = taxBps,
                  taxInclusive = inclusive,
                  stockQtyMilli = stockM,
                  lowStockAlertMilli = alertM,
                  categoryId = catId,
                  mrpPaise = mrpP,
                  wholesalePricePaise = wholeP,
                  wholesaleMinQtyMilli = wholeMinM,
                  cessRateBps = cessBps,
                  barcodeValue = barcodeVal,
                  altUnit = altUnit,
                  altUnitConversionMilli = altConvM,
                  batchNo = batch,
                  serialTracking = serialTrack,
                )
              },
              onBulkUpdateGst = { ids, rateBps -> viewModel.bulkUpdateItemsGstRate(ids.toSet(), rateBps) },
              onImportItemsCsv = { csv -> viewModel.importItemsCsv(csv) },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              itemSerials = itemSerials,
              onCreateCategory = { name -> viewModel.saveCategory(name, "ITEM") },
              strings = strings,
              onSaveItemFull = { existingId, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive ->
                viewModel.saveItem(
                  existingId = existingId,
                  name = name,
                  itemType = type,
                  sku = sku,
                  hsnSac = hsn,
                  unit = unit,
                  salePricePaise = saleP,
                  purchasePricePaise = purchP,
                  taxRateBps = taxBps,
                  taxInclusive = inclusive,
                  stockQtyMilli = stockM,
                  lowStockAlertMilli = alertM,
                  categoryId = catId,
                  mrpPaise = mrpP,
                  wholesalePricePaise = wholeP,
                  wholesaleMinQtyMilli = wholeMinM,
                  cessRateBps = cessBps,
                  barcodeValue = barcodeVal,
                  altUnit = altUnit,
                  altUnitConversionMilli = altConvM,
                  batchNo = batch,
                  serialTracking = serialTrack,
                  expiryMs = expiryMs,
                  imageUri = imageUri,
                  purchaseTaxInclusive = purchInclusive,
                )
              },
              onBulkUpdateItems = { ids, rateBps, pctDelta ->
                viewModel.bulkUpdateItems(ids.toSet(), rateBps, pctDelta)
              },
              onOpenItemDetail = { itemId ->
                navController.navigate("$ROUTE_ITEM_DETAIL/$itemId")
              },
              onImportStarterTemplates = { templates ->
                viewModel.importStarterTemplates(templates)
              },
              canViewPurchasePrice = activeStaffRole.canViewFinancialReports,
              showPurchasePricePref = bizCustomConfig.showPurchasePriceInItems,
              showGstBadgePref = bizCustomConfig.showGstInItems,
              defaultLowStockMilli = bizCustomConfig.defaultLowStockQty,
              templateItemFieldLabels = bizCustomConfig.itemFieldNames,
              onSaveItemWithCustomFields = { existingId, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive, customJson ->
                viewModel.saveItem(
                  existingId = existingId,
                  name = name,
                  itemType = type,
                  sku = sku,
                  hsnSac = hsn,
                  unit = unit,
                  salePricePaise = saleP,
                  purchasePricePaise = purchP,
                  taxRateBps = taxBps,
                  taxInclusive = inclusive,
                  stockQtyMilli = stockM,
                  lowStockAlertMilli = alertM,
                  categoryId = catId,
                  mrpPaise = mrpP,
                  wholesalePricePaise = wholeP,
                  wholesaleMinQtyMilli = wholeMinM,
                  cessRateBps = cessBps,
                  barcodeValue = barcodeVal,
                  altUnit = altUnit,
                  altUnitConversionMilli = altConvM,
                  batchNo = batch,
                  serialTracking = serialTrack,
                  expiryMs = expiryMs,
                  imageUri = imageUri,
                  purchaseTaxInclusive = purchInclusive,
                  customFieldsJson = customJson,
                )
              },
              entitlement = entitlement,
              onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
            )
          }

          composable(ROUTE_INVOICES) {
            InvoicesScreen(
              invoices = invoices,
              onCreateInvoice = {
                pendingBillDraft = null
                navController.navigate(ROUTE_CREATE_INVOICE)
              },
              onOpenInvoice = { invId -> navController.navigate("$ROUTE_INVOICE_DETAIL/$invId") },
              contentPadding = innerPadding,
              onOpenRecycleBin = { navController.navigate(ROUTE_RECYCLE_BIN) },
              strings = strings,
              payments = payments,
              expenses = expenses,
              staffMembers = staffMembers,
              onOpenExpenses = { navController.navigate(ROUTE_EXPENSES) },
              onOpenPartyDetail = { pid -> navController.navigate("$ROUTE_PARTY_DETAIL/$pid") },
              business = activeBiz,
              parties = partiesWithBalance.map { it.party },
              onMergeChallans = { challanIds ->
                viewModel.mergeChallansToInvoice(challanIds) { newId ->
                  navController.navigate("$ROUTE_INVOICE_DETAIL/$newId")
                }
              },
            )
          }

          composable(
            route = "$ROUTE_CREATE_INVOICE?editId={editId}&pos={pos}",
            arguments = listOf(
              navArgument("editId") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
              },
              navArgument("pos") {
                type = NavType.BoolType
                defaultValue = false
              },
            ),
          ) { entry ->
            val editId = entry.arguments?.getString("editId")
            val posMode = entry.arguments?.getBoolean("pos") == true
            val editingInv = editId?.let { id -> invoices.firstOrNull { it.invoice.id == id } }
            CreateInvoiceScreen(
              business = activeBiz,
              parties = partiesWithBalance.map { it.party },
              items = items,
              onBack = {
                pendingBillDraft = null
                navController.popBackStack()
              },
              onQuickCreateParty = { name, type, phone, email, gstin, stateCode, addr, openBal, creditLimit, onCreated ->
                viewModel.saveParty(
                  existingId = null,
                  name = name,
                  partyType = type,
                  phone = phone,
                  email = email,
                  gstin = gstin,
                  stateCode = stateCode,
                  billingAddress = addr,
                  openingBalancePaise = openBal,
                  creditLimitPaise = creditLimit,
                  onDone = onCreated,
                )
              },
              initialDraft = if (editingInv == null) pendingBillDraft else null,
              godowns = godowns,
              partyItemPrices = partyItemPrices,
              fxRates = fxRates,
              onRefreshFxRates = { viewModel.refreshFxRates() },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              itemSerials = itemSerials,
              itemBatches = itemBatches,
              strings = strings,
              editingInvoice = editingInv,
              initialPosMode = posMode,
              bankAccounts = bankAccounts,
              existingVouchers = invoices,
              partiesWithBalance = partiesWithBalance,
              onSaveVoucherFull = { vTypeCode, party, lines, gstInvoice, invDisc, extraCharges, autoRound, paidPaise, mode, notes, tdsBps, tcsBps, taxSrc, curCode, exRate, godownId, accountId, srcVoucherId, redeemedPts, invDateMs, dueDateMs, shipAddr, poNo, ewayNo, vehNo, transName, distKm, chqStatus, chqDateMs, chqBank ->
                pendingBillDraft = null
                viewModel.createVoucher(
                  voucherType = VoucherType.fromCode(vTypeCode),
                  party = party,
                  lines = lines,
                  gstInvoice = gstInvoice,
                  invoiceDiscountPaise = invDisc,
                  additionalChargesPaise = extraCharges,
                  autoRoundOff = autoRound,
                  paidAtCreationPaise = paidPaise,
                  paymentMode = mode,
                  notes = notes,
                  tdsRateBps = tdsBps,
                  tcsRateBps = tcsBps,
                  taxSourceName = taxSrc,
                  currencyCode = curCode,
                  exchangeRate = exRate,
                  godownId = godownId,
                  accountId = accountId,
                  sourceVoucherId = srcVoucherId,
                  redeemedLoyaltyPoints = redeemedPts,
                  invoiceDateMs = invDateMs,
                  dueDateMs = dueDateMs,
                  shippingAddress = shipAddr,
                  poNumber = poNo,
                  ewayBillNo = ewayNo,
                  vehicleNo = vehNo,
                  transporterName = transName,
                  transportDistanceKm = distKm,
                  chequeStatus = chqStatus,
                  chequeDateMs = chqDateMs,
                  bankName = chqBank,
                ) { createdInvId ->
                  navController.navigate("$ROUTE_INVOICE_DETAIL/$createdInvId") {
                    popUpTo(ROUTE_CREATE_INVOICE) { inclusive = true }
                  }
                }
              },
              partyAddresses = partyAddresses,
              itemVariants = itemVariants,
              onUpdateVoucherFull = { invoiceId, party, lines, gstInvoice, invDisc, extraCharges, autoRound, notes, tdsBps, tcsBps, taxSrc, curCode, exRate, godownId, invDateMs, dueDateMs, shipAddr, poNo, ewayNo, vehNo, transName, distKm ->
                viewModel.updateVoucher(
                  invoiceId = invoiceId,
                  party = party,
                  lines = lines,
                  gstInvoice = gstInvoice,
                  invoiceDiscountPaise = invDisc,
                  additionalChargesPaise = extraCharges,
                  autoRoundOff = autoRound,
                  notes = notes,
                  tdsRateBps = tdsBps,
                  tcsRateBps = tcsBps,
                  taxSourceName = taxSrc,
                  currencyCode = curCode,
                  exchangeRate = exRate,
                  godownId = godownId,
                  invoiceDateMs = invDateMs,
                  dueDateMs = dueDateMs,
                  shippingAddress = shipAddr,
                  poNumber = poNo,
                  ewayBillNo = ewayNo,
                  vehicleNo = vehNo,
                  transporterName = transName,
                  transportDistanceKm = distKm,
                ) {
                  navController.popBackStack()
                }
              },
              onSaveVoucherWithExtras = { vTypeCode, party, lines, gstInvoice, invDisc, extraCharges, autoRound, paidPaise, mode, notes, tdsBps, tcsBps, taxSrc, curCode, exRate, godownId, accountId, srcVoucherId, redeemedPts, invDateMs, dueDateMs, shipAddr, poNo, ewayNo, vehNo, transName, distKm, chqStatus, chqDateMs, chqBank, extraChargesJson, customColsJson, printAfter ->
                pendingBillDraft = null
                viewModel.createVoucher(
                  voucherType = VoucherType.fromCode(vTypeCode),
                  party = party,
                  lines = lines,
                  gstInvoice = gstInvoice,
                  invoiceDiscountPaise = invDisc,
                  additionalChargesPaise = extraCharges,
                  autoRoundOff = autoRound,
                  paidAtCreationPaise = paidPaise,
                  paymentMode = mode,
                  notes = notes,
                  tdsRateBps = tdsBps,
                  tcsRateBps = tcsBps,
                  taxSourceName = taxSrc,
                  currencyCode = curCode,
                  exchangeRate = exRate,
                  godownId = godownId,
                  accountId = accountId,
                  sourceVoucherId = srcVoucherId,
                  redeemedLoyaltyPoints = redeemedPts,
                  invoiceDateMs = invDateMs,
                  dueDateMs = dueDateMs,
                  shippingAddress = shipAddr,
                  poNumber = poNo,
                  ewayBillNo = ewayNo,
                  vehicleNo = vehNo,
                  transporterName = transName,
                  transportDistanceKm = distKm,
                  chequeStatus = chqStatus,
                  chequeDateMs = chqDateMs,
                  bankName = chqBank,
                  extraChargesJson = extraChargesJson,
                  customColumnsJson = customColsJson,
                ) { createdInvId ->
                  if (printAfter) {
                    if (com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.THERMAL_PRINT, entitlement)) {
                      pendingThermalPrintInvoiceId = createdInvId
                    } else {
                      activeUpgradeFeature = com.example.domain.GatedFeature.THERMAL_PRINT
                    }
                  }
                  navController.navigate("$ROUTE_INVOICE_DETAIL/$createdInvId") {
                    popUpTo(ROUTE_CREATE_INVOICE) { inclusive = true }
                  }
                }
              },
              onUpdateVoucherWithExtras = { invoiceId, party, lines, gstInvoice, invDisc, extraCharges, autoRound, notes, tdsBps, tcsBps, taxSrc, curCode, exRate, godownId, invDateMs, dueDateMs, shipAddr, poNo, ewayNo, vehNo, transName, distKm, extraChargesJson, customColsJson ->
                viewModel.updateVoucher(
                  invoiceId = invoiceId,
                  party = party,
                  lines = lines,
                  gstInvoice = gstInvoice,
                  invoiceDiscountPaise = invDisc,
                  additionalChargesPaise = extraCharges,
                  autoRoundOff = autoRound,
                  notes = notes,
                  tdsRateBps = tdsBps,
                  tcsRateBps = tcsBps,
                  taxSourceName = taxSrc,
                  currencyCode = curCode,
                  exchangeRate = exRate,
                  godownId = godownId,
                  invoiceDateMs = invDateMs,
                  dueDateMs = dueDateMs,
                  shippingAddress = shipAddr,
                  poNumber = poNo,
                  ewayBillNo = ewayNo,
                  vehicleNo = vehNo,
                  transporterName = transName,
                  transportDistanceKm = distKm,
                  extraChargesJson = extraChargesJson,
                  customColumnsJson = customColsJson,
                ) {
                  navController.popBackStack()
                }
              },
              onSaveTermsTemplate = { tpl ->
                val cfg = com.example.domain.BusinessConfigCodec.parseInvoiceConfig(activeBiz.invoiceSettingsJson)
                val sameType = cfg.termsTemplates.filter { it.docType == tpl.docType }
                val isNew = sameType.none { it.id == tpl.id }
                if (isNew && sameType.size >= com.example.domain.FeatureGate.maxTermsTemplatesAllowed(entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.EXTRA_TERMS_TEMPLATES
                } else {
                  viewModel.saveTermsTemplate(tpl)
                }
              },
              entitlement = entitlement,
              onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
            )
          }

          composable(
            route = "$ROUTE_INVOICE_DETAIL/{invoiceId}",
            arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
          ) { entry ->
            val invId = entry.arguments?.getString("invoiceId").orEmpty()
            val invWithLines = invoices.firstOrNull { it.invoice.id == invId }
            if (invWithLines != null) {
              val invParty =
                partiesWithBalance.firstOrNull { it.party.id == invWithLines.invoice.partyId }?.party
              InvoiceDetailScreen(
                business = activeBiz,
                party = invParty,
                invoiceWithLines = invWithLines,
                onBack = { navController.popBackStack() },
                onRecordPayment = { party, invoiceId, direction, mode, amountPaise, refNo, notes ->
                  viewModel.recordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes)
                },
                onCancelInvoice = { id -> viewModel.cancelInvoice(id) },
                onShowMessage = { msg -> viewModel.postMessage(msg) },
                onConvertVoucher = { srcId, targetCode ->
                  viewModel.convertVoucherToTarget(srcId, VoucherType.fromCode(targetCode)) { newId ->
                    navController.navigate("$ROUTE_INVOICE_DETAIL/$newId")
                  }
                },
                onMoveToRecycleBin = { id ->
                  viewModel.moveToRecycleBin(id)
                  KarobarHaptics.tap(appHaptic)
                  appScope.launch {
                    val res = snackbarHostState.showSnackbar(
                      message = "Moved to Recycle Bin",
                      actionLabel = "UNDO",
                      withDismissAction = true,
                      duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                      viewModel.recoverFromRecycleBin(id)
                      KarobarHaptics.success(appHaptic, appView)
                    }
                  }
                },
                printerPaperWidthMm = thermalWidthMm,
                savedPrinterMac = printerMac,
                strings = strings,
                payments = payments,
                bankAccounts = bankAccounts,
                invoiceRenderOptions = com.example.pdf.InvoiceRenderOptions(
                  showHsn = showHsnOnInvoice,
                  showBank = showBankOnInvoice,
                  showSignature = showSignatureOnInvoice,
                  showFreeQty = showFreeQtyColumn,
                  languageCode = if (com.example.domain.BusinessConfigCodec.parseInvoiceConfig(activeBiz.invoiceSettingsJson).useAppLanguageOnPdf) appLanguage else "en",
                  showKarobarFooter = com.example.domain.FeatureGate.showKarobarFooter(entitlement),
                ),
                entitlement = entitlement,
                onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
                onPdfShared = {
                  viewModel.onBillShared {
                    if (activeUpgradeFeature == null) {
                      activeUpgradeFeature = com.example.domain.GatedFeature.PRO_THEMES
                    }
                  }
                },
                allInvoices = invoices,
                onOpenVoucher = { targetId -> navController.navigate("$ROUTE_INVOICE_DETAIL/$targetId") },
                onEditInvoice = { editInvId ->
                  navController.navigate("$ROUTE_CREATE_INVOICE?editId=$editInvId")
                },
                onDuplicateInvoice = { srcId ->
                  viewModel.duplicateVoucher(srcId) { newId ->
                    navController.navigate("$ROUTE_INVOICE_DETAIL/$newId")
                  }
                },
                onRecordPaymentFull = { party, invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chequeStatus, chequeDateMs, bankName ->
                  viewModel.recordPayment(party, invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chequeStatus, chequeDateMs, bankName)
                },
                initialOpenThermal = pendingThermalPrintInvoiceId == invId,
                onDeletePayment = { pay -> viewModel.deletePayment(pay) },
                onUpdatePayment = { oldPay, amt, mode, ref, note, disc ->
                  viewModel.updatePayment(oldPay, amt, mode, ref, note, disc)
                },
                onConvertVoucherPartial = { srcId, targetVt, selectedLines, reason ->
                  viewModel.convertVoucherPartial(srcId, targetVt, selectedLines, reason) { newId ->
                    navController.navigate("$ROUTE_INVOICE_DETAIL/$newId")
                  }
                },
              )
            } else {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Text("Voucher not found or moved to Recycle Bin", style = MaterialTheme.typography.titleMedium)
                  OutlinedButton(onClick = { navController.popBackStack() }) { Text("Go Back") }
                }
              }
            }
          }

          composable(ROUTE_TOOLS) {
            ToolsHubScreen(
              deletedCount = deletedInvoices.size,
              onOpenReports = { navController.navigate(ROUTE_REPORTS) },
              onOpenCashBank = { navController.navigate(ROUTE_CASH_BANK) },
              onOpenExpenses = { navController.navigate(ROUTE_EXPENSES) },
              onOpenGodowns = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.MULTI_GODOWN, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.MULTI_GODOWN
                } else {
                  navController.navigate(ROUTE_GODOWNS)
                }
              },
              onOpenRecycleBin = { navController.navigate(ROUTE_RECYCLE_BIN) },
              onOpenOcrScan = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.OCR_SCAN, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.OCR_SCAN
                } else {
                  pendingOcrImageUri = null
                  showOcrSheet = true
                }
              },
              onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
              contentPadding = innerPadding,
              strings = strings,
              onOpenPosCounter = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.POS_COUNTER, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.POS_COUNTER
                } else {
                  navController.navigate("$ROUTE_CREATE_INVOICE?pos=true")
                }
              },
              onOpenRecurring = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.RECURRING_SCHEDULES, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.RECURRING_SCHEDULES
                } else {
                  navController.navigate(ROUTE_RECURRING)
                }
              },
              onOpenBusinessCard = { navController.navigate(ROUTE_BUSINESS_CARD) },
              onShareCataloguePdf = {
                InvoicePdfGenerator.generateAndShareCatalogPdf(context, activeBiz, items).onFailure {
                  viewModel.postMessage("Catalogue PDF failed: ${it.message}")
                }
              },
              onOpenBulkReminders = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.BULK_REMINDERS, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.BULK_REMINDERS
                } else {
                  navController.navigate(ROUTE_BULK_REMINDERS)
                }
              },
              onOpenStaffAndAudit = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.STAFF_RBAC_AUDIT, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.STAFF_RBAC_AUDIT
                } else {
                  navController.navigate(ROUTE_STAFF)
                }
              },
              staffRoleLabel = "${activeStaffMember?.name ?: "Owner"} • ${activeStaffRole.label}",
              onOpenStaffAttendance = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.STAFF_PAYROLL, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.STAFF_PAYROLL
                } else {
                  navController.navigate(ROUTE_STAFF_ATTENDANCE)
                }
              },
              onOpenLoyalty = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.LOYALTY_REWARDS, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.LOYALTY_REWARDS
                } else {
                  navController.navigate(ROUTE_LOYALTY)
                }
              },
              onOpenGstFinder = { navController.navigate(ROUTE_GST_FINDER) },
              onOpenInvoiceSettings = { navController.navigate(ROUTE_INVOICE_SETTINGS) },
              onOpenCaExport = { navController.navigate(ROUTE_CA_EXPORT) },
              staffRole = activeStaffRole,
              onOpenHelp = {
                settingsHelpTrigger++
                navController.navigate(ROUTE_SETTINGS)
              },
              onOpenContactSupport = { navController.navigate(ROUTE_CONTACT_SUPPORT) },
              onOpenPricing = if (com.example.domain.KarobarBillingConfig.PAID_PLANS_ENABLED) {
                {
                  pricingFocusTier = com.example.domain.PlanTier.PLUS
                  navController.navigate(ROUTE_PRICING)
                }
              } else null,
              currentPlanBadge = "",
            )
          }

          composable(ROUTE_RECURRING) {
            RecurringBillsScreen(
              templates = recurringTemplates,
              parties = partiesWithBalance.map { it.party },
              items = items,
              onBack = { navController.popBackStack() },
              onSaveTemplate = { title, party, vt, freq, interval, lines, notes ->
                viewModel.saveRecurringTemplate(title, party, vt, freq, interval, lines, notes)
              },
              onToggleTemplate = { tpl -> viewModel.toggleRecurringTemplate(tpl) },
              onDeleteTemplate = { tpl -> viewModel.deleteRecurringTemplate(tpl) },
              onRunNow = { tpl -> viewModel.runRecurringTemplateNow(tpl) },
              strings = strings,
              onUpdateTemplate = { exId, title, party, vt, freq, interval, lines, notes ->
                viewModel.saveRecurringTemplate(title, party, vt, freq, interval, lines, notes, existingId = exId)
              },
              onSaveTemplateWithType = { exId, title, party, typeCode, freq, interval, lines, notes ->
                viewModel.saveRecurringTemplate(
                  title = title,
                  party = party,
                  voucherType = VoucherType.fromCode(typeCode),
                  frequency = freq,
                  intervalCount = interval,
                  lines = lines,
                  notes = notes,
                  existingId = exId,
                  typeCodeOverride = typeCode,
                )
              },
            )
          }

          composable(ROUTE_BUSINESS_CARD) {
            BusinessCardScreen(
              business = activeBiz,
              onBack = { navController.popBackStack() },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              strings = strings,
            )
          }

          composable(ROUTE_BULK_REMINDERS) {
            BulkRemindersScreen(
              business = activeBiz,
              partiesWithBalance = partiesWithBalance,
              onBack = { navController.popBackStack() },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              onMarkReminded = { pid -> viewModel.markPartyReminded(pid) },
              strings = strings,
            )
          }

          composable(ROUTE_STAFF) {
            StaffAndAuditScreen(
              business = activeBiz,
              staffMembers = staffMembers,
              activeStaffMember = activeStaffMember,
              activeStaffRole = activeStaffRole,
              auditLogs = auditLogs,
              onBack = { navController.popBackStack() },
              onSaveStaff = { existing, name, phone, role, pin ->
                viewModel.saveStaffMember(existing, name, phone, role, pin)
              },
              onSaveStaffWithRate = { existing, name, phone, role, pin, ratePaise, cycle ->
                viewModel.saveStaffMember(existing, name, phone, role, pin, ratePaise, cycle)
              },
              onOpenAttendance = { navController.navigate(ROUTE_STAFF_ATTENDANCE) },
              onDeleteStaff = { s -> viewModel.deleteStaffMember(s) },
              onSwitchStaff = { s, pin, cb -> viewModel.switchStaff(s, pin, cb) },
              strings = strings,
              isJoinedStaffDevice = isJoinedStaffDevice,
              onSaveStaffFull = { existing, name, phone, email, role, pin, ratePaise, cycle ->
                viewModel.saveStaffMember(existing, name, phone, role, pin, ratePaise, cycle, email)
              },
              onGenerateInvite = { s, email, cb -> viewModel.generateStaffInvite(s, email, cb) },
              onRevokeAccess = { s -> viewModel.revokeStaffRemoteAccess(s) },
              onJoinByCode = { code -> viewModel.joinBusinessWithCode(code) },
            )
          }

          composable(
            route = "$ROUTE_ITEM_DETAIL/{itemId}",
            arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
          ) { entry ->
            val itemId = entry.arguments?.getString("itemId").orEmpty()
            val targetItem = items.firstOrNull { it.id == itemId }
            com.example.ui.screens.ItemDetailScreen(
              item = targetItem,
              categories = categories,
              godowns = godowns,
              itemGodownStocks = itemGodownStocks,
              stockMovements = stockMovements,
              itemSerials = itemSerials,
              partyItemPrices = partyItemPrices,
              parties = partiesWithBalance.map { it.party },
              invoices = invoices,
              onBack = { navController.popBackStack() },
              onEditItem = { navController.popBackStack() },
              onDeleteItem = { item -> viewModel.deleteItem(item) },
              onAdjustStock = { item, delta -> viewModel.adjustItemStock(item, delta) },
              onAddSerial = { id, sn -> viewModel.addItemSerial(id, sn) },
              onOpenGodowns = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.MULTI_GODOWN, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.MULTI_GODOWN
                } else {
                  navController.navigate(ROUTE_GODOWNS)
                }
              },
              variants = itemVariants.filter { it.itemId == itemId },
              onSaveVariant = { iid, vName, sku, bar, sPaise, pPaise, stkM ->
                viewModel.saveItemVariant(iid, vName, sku, bar, sPaise, pPaise, stkM)
              },
              onDeleteVariant = { variant -> viewModel.deleteItemVariant(variant) },
              onEditVariant = { exId, iid, vName, sku, bar, sPaise, pPaise, stkM ->
                viewModel.saveItemVariant(iid, vName, sku, bar, sPaise, pPaise, stkM, existingId = exId)
              },
              onAdjustStockWithGodown = { item, delta, godownId ->
                viewModel.adjustItemStock(item, delta, remarks = "Manual stock adjustment", godownId = godownId)
              },
              canViewPurchasePrice = activeStaffRole.canViewFinancialReports,
              templateItemFieldLabels = bizCustomConfig.itemFieldNames,
              onSaveItemWithCustomFields = { existingId, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive, customJson ->
                viewModel.saveItem(
                  existingId = existingId,
                  name = name,
                  itemType = type,
                  sku = sku,
                  hsnSac = hsn,
                  unit = unit,
                  salePricePaise = saleP,
                  purchasePricePaise = purchP,
                  taxRateBps = taxBps,
                  taxInclusive = inclusive,
                  stockQtyMilli = stockM,
                  lowStockAlertMilli = alertM,
                  categoryId = catId,
                  mrpPaise = mrpP,
                  wholesalePricePaise = wholeP,
                  wholesaleMinQtyMilli = wholeMinM,
                  cessRateBps = cessBps,
                  barcodeValue = barcodeVal,
                  altUnit = altUnit,
                  altUnitConversionMilli = altConvM,
                  batchNo = batch,
                  serialTracking = serialTrack,
                  expiryMs = expiryMs,
                  imageUri = imageUri,
                  purchaseTaxInclusive = purchInclusive,
                  customFieldsJson = customJson,
                )
              },
              onSaveItemFull = { existingId, name, type, sku, hsn, unit, saleP, purchP, taxBps, inclusive, stockM, alertM, catId, mrpP, wholeP, wholeMinM, cessBps, barcodeVal, altUnit, altConvM, batch, serialTrack, expiryMs, imageUri, purchInclusive ->
                viewModel.saveItem(
                  existingId = existingId,
                  name = name,
                  itemType = type,
                  sku = sku,
                  hsnSac = hsn,
                  unit = unit,
                  salePricePaise = saleP,
                  purchasePricePaise = purchP,
                  taxRateBps = taxBps,
                  taxInclusive = inclusive,
                  stockQtyMilli = stockM,
                  lowStockAlertMilli = alertM,
                  categoryId = catId,
                  mrpPaise = mrpP,
                  wholesalePricePaise = wholeP,
                  wholesaleMinQtyMilli = wholeMinM,
                  cessRateBps = cessBps,
                  barcodeValue = barcodeVal,
                  altUnit = altUnit,
                  altUnitConversionMilli = altConvM,
                  batchNo = batch,
                  serialTracking = serialTrack,
                  expiryMs = expiryMs,
                  imageUri = imageUri,
                  purchaseTaxInclusive = purchInclusive,
                )
              },
              onCreateCategory = { name -> viewModel.saveCategory(name, "ITEM") },
              batches = itemBatches,
              onSaveBatch = { iid, batchNo, expMs, qtyM, mrpP, purchP, saleP, exId ->
                viewModel.saveItemBatch(iid, batchNo, expMs, qtyM, mrpP, purchP, saleP, exId)
              },
              onDeleteBatch = { batch -> viewModel.deleteItemBatch(batch) },
              strings = strings,
              entitlement = entitlement,
              onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
            )
          }

          composable(ROUTE_STAFF_ATTENDANCE) {
            com.example.ui.screens.StaffAttendanceScreen(
              business = activeBiz,
              staffMembers = staffMembers,
              attendanceList = staffAttendance,
              salaryPayments = staffSalaryPayments,
              bankAccounts = bankAccounts,
              onMarkAttendance = { staff, dateKey, status, otMin, otPay, notes ->
                viewModel.markStaffAttendance(staff, dateKey, status, otMin, otPay, notes)
              },
              onMarkAllPresent = { dateKey -> viewModel.markAllActiveStaffPresentForDay(dateKey) },
              onRecordSalaryEntry = { staff, monthKey, type, amt, mode, accId, notes ->
                viewModel.recordStaffSalaryEntry(staff, monthKey, type, amt, mode, accId, notes)
              },
              onUpdateStaffRate = { member, ratePaise, cycle ->
                viewModel.saveStaffMember(
                  member,
                  member.name,
                  member.phone,
                  com.example.domain.StaffRole.fromCode(member.role),
                  "",
                  ratePaise,
                  cycle,
                )
              },
              onOpenStaffManager = { navController.navigate(ROUTE_STAFF) },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              onBack = { navController.popBackStack() },
              strings = strings,
            )
          }

          composable(ROUTE_LOYALTY) {
            com.example.ui.screens.LoyaltyDashboardScreen(
              business = activeBiz,
              parties = partiesWithBalance,
              invoices = invoices,
              onUpdateLoyalty = { enabled, pts ->
                viewModel.updateBusinessBranding(loyaltyEnabled = enabled, loyaltyPointsPer100Rs = pts)
              },
              onOpenPartyDetail = { partyId -> navController.navigate("$ROUTE_PARTY_DETAIL/$partyId") },
              onBack = { navController.popBackStack() },
              strings = strings,
            )
          }

          composable(ROUTE_INVOICE_SETTINGS) {
            com.example.ui.screens.InvoiceSettingsScreen(
              business = activeBiz,
              initialShowHsn = showHsnOnInvoice,
              initialShowBank = showBankOnInvoice,
              initialShowSignature = showSignatureOnInvoice,
              initialShowFreeQty = showFreeQtyColumn,
              onSaveSettings = { prefix, terms, hsn, bank, sig, freeQty, themeId, colorHex ->
                viewModel.updateInvoiceSettings(prefix, terms, hsn, bank, sig, freeQty, themeId, colorHex)
              },
              onOpenSignaturePad = { navController.navigate(ROUTE_SETTINGS) },
              onBack = { navController.popBackStack() },
              voucherSequences = voucherSequences,
              onSaveVoucherPrefix = { vt, pfx, nextSeq ->
                viewModel.saveVoucherPrefixRule(vt, pfx, nextSeq)
              },
              strings = strings,
              onSaveSettingsWithConfig = { prefix, terms, hsn, bank, sig, freeQty, themeId, colorHex, extJson ->
                viewModel.updateInvoiceSettings(prefix, terms, hsn, bank, sig, freeQty, themeId, colorHex, extJson)
              },
              onSaveSignaturePath = { path ->
                if (path.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.SIGNATURE_EMBED
                } else {
                  viewModel.updateBusinessBranding(signaturePath = path)
                }
              },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              showKarobarFooter = com.example.domain.FeatureGate.showKarobarFooter(entitlement),
              onSaveTermsTemplate = { tpl ->
                val cfg = com.example.domain.BusinessConfigCodec.parseInvoiceConfig(activeBiz.invoiceSettingsJson)
                val sameType = cfg.termsTemplates.filter { it.docType == tpl.docType }
                val isNew = sameType.none { it.id == tpl.id }
                if (isNew && sameType.size >= com.example.domain.FeatureGate.maxTermsTemplatesAllowed(entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.EXTRA_TERMS_TEMPLATES
                } else {
                  viewModel.saveTermsTemplate(tpl)
                }
              },
              onDeleteTermsTemplate = { id -> viewModel.deleteTermsTemplate(id) },
              onSetDefaultTermsTemplate = { id, docType -> viewModel.setDefaultTermsTemplate(id, docType) },
              entitlement = entitlement,
              onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
            )
          }

          composable(ROUTE_GST_FINDER) {
            com.example.ui.screens.GstRateFinderScreen(
              onBack = { navController.popBackStack() },
              strings = strings,
            )
          }

          composable(ROUTE_CA_EXPORT) {
            com.example.ui.screens.CaExportScreen(
              business = activeBiz,
              parties = partiesWithBalance,
              items = items,
              invoices = invoices,
              expenses = expenses,
              bankAccounts = bankAccounts,
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              onBack = { navController.popBackStack() },
              strings = strings,
              entitlement = entitlement,
              onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
            )
          }

          composable(ROUTE_REPORTS) {
            ReportsScreen(
              business = activeBiz,
              parties = partiesWithBalance,
              items = items,
              invoices = invoices,
              payments = payments,
              expenses = expenses,
              bankAccounts = bankAccounts,
              onBack = { navController.popBackStack() },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              staffMembers = staffMembers,
              cashTxns = cashBankTxns,
              strings = strings,
              staffRole = activeStaffRole,
              entitlement = entitlement,
              itemBatches = itemBatches,
              onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
            )
          }

          composable(ROUTE_CASH_BANK) {
            CashBankScreen(
              accounts = bankAccounts,
              txns = cashBankTxns,
              onBack = { navController.popBackStack() },
              onSaveAccount = { accType, alias, masked, ifsc, bank, branch, upi, openBal ->
                viewModel.saveBankAccount(accType, alias, masked, ifsc, bank, branch, upi, openBal)
              },
              onRecordTxn = { accId, counterId, txnType, amtPaise, notes ->
                viewModel.recordCashBankTxn(accId, counterId, txnType, amtPaise, notes)
              },
              strings = strings,
              payments = payments,
              business = activeBiz,
              onUpdateAccount = { existing, accType, alias, masked, ifsc, bank, branch, upi ->
                viewModel.updateBankAccount(existing, accType, alias, masked, ifsc, bank, branch, upi)
              },
              onDeleteAccount = { acc -> viewModel.deleteBankAccount(acc) },
              onUpdateChequeStatus = { pid, st -> viewModel.updateChequeStatus(pid, st) },
              onParseBankCsv = { csv -> viewModel.parseBankStatementRows(csv) },
              onAdjustBalance = { acc, newBalPaise, notes ->
                viewModel.adjustCashBankBalance(acc, newBalPaise, notes)
              },
              onLinkPaymentsToAccount = { pids, targetAccId ->
                viewModel.linkPaymentsToAccount(pids, targetAccId)
              },
              onShowMessage = { msg -> viewModel.postMessage(msg) },
              onDeleteCashBankTxn = { txnId -> viewModel.deleteCashBankTxn(txnId) },
              onUpdateCashBankTxn = { oldTxn, newAmt, newNotes ->
                viewModel.updateCashBankTxn(oldTxn, newAmt, newNotes)
              },
              onRecordLoanEmi = { loanAcc, srcAccId, principalPaise, interestPaise, notes ->
                viewModel.recordLoanEmiPayment(loanAcc, srcAccId, principalPaise, interestPaise, notes)
              },
              onSaveAccountWithLoanTerms = { accType, alias, masked, ifsc, bank, branch, upi, openBal, rateBps, tenureMo, emiDay ->
                viewModel.saveBankAccount(accType, alias, masked, ifsc, bank, branch, upi, openBal, rateBps, tenureMo, emiDay)
              },
              onUpdateAccountWithLoanTerms = { existing, accType, alias, masked, ifsc, bank, branch, upi, rateBps, tenureMo, emiDay ->
                viewModel.updateBankAccount(existing, accType, alias, masked, ifsc, bank, branch, upi, rateBps, tenureMo, emiDay)
              },
              entitlement = entitlement,
              onRequestUpgrade = { feat -> activeUpgradeFeature = feat },
            )
          }

          composable(ROUTE_EXPENSES) {
            ExpensesScreen(
              expenses = expenses,
              accounts = bankAccounts,
              onBack = { navController.popBackStack() },
              onSaveExpense = { cat, partyName, mode, accId, amtPaise, gstBps, notes ->
                viewModel.saveExpense(cat, partyName, mode, accId, amtPaise, gstBps, notes)
              },
              onDeleteExpense = { exp -> viewModel.deleteExpense(exp) },
              savedCategories = categories,
              onCreateCategory = { name -> viewModel.saveCategory(name, "EXPENSE") },
              expenseLines = expenseLines,
              business = activeBiz,
              onSaveExpenseWithLines = { cat, partyName, mode, accId, flatPaise, gstBps, notes, expLines ->
                viewModel.saveExpenseWithLines(cat, partyName, mode, accId, flatPaise, gstBps, notes, expLines)
              },
              strings = strings,
              onUpdateExpenseWithLines = { existing, cat, partyName, mode, accId, flatPaise, gstBps, notes, expLines ->
                viewModel.updateExpenseWithLines(existing, cat, partyName, mode, accId, flatPaise, gstBps, notes, expLines)
              },
            )
          }

          composable(ROUTE_GODOWNS) {
            GodownsScreen(
              godowns = godowns,
              items = items,
              godownStocks = itemGodownStocks,
              movements = stockMovements,
              onBack = { navController.popBackStack() },
              onSaveGodown = { name, addr -> viewModel.saveGodown(name, addr) },
              onTransferStock = { itemId, fromId, toId, qtyM, remarks ->
                viewModel.transferGodownStock(itemId, fromId, toId, qtyM, remarks)
              },
              business = activeBiz,
              onBulkTransferStock = { transfers, fromId, toId, remarks ->
                viewModel.transferBulkGodownStock(transfers, fromId, toId, remarks)
              },
              strings = strings,
              onUpdateGodown = { godown, name, addr -> viewModel.updateGodown(godown, name, addr) },
              onDeleteGodown = { godown -> viewModel.deleteGodown(godown) },
            )
          }

          composable(ROUTE_RECYCLE_BIN) {
            RecycleBinScreen(
              deletedInvoices = deletedInvoices,
              onBack = { navController.popBackStack() },
              onRecover = { id -> viewModel.recoverFromRecycleBin(id) },
              onPurge = { id -> viewModel.purgeFromRecycleBin(id) },
              strings = strings,
            )
          }

          composable(ROUTE_SETTINGS) {
            SettingsScreen(
              activeBusiness = activeBiz,
              userEmail = userEmail,
              lastSyncMs = lastSyncMs,
              pendingSyncCount = metrics.pendingSyncCount,
              syncState = syncState,
              themeMode = themeMode,
              onSetThemeMode = { mode -> scope.launch { prefs.setThemeMode(mode) } },
              onEditBusiness = {
                editingBusinessId = activeBiz.id
                navController.navigate(ROUTE_BUSINESS_SETUP)
              },
              onAddBusiness = {
                val maxBiz = com.example.domain.FeatureGate.maxBusinessesAllowed(entitlement)
                if (businesses.size >= maxBiz) {
                  activeUpgradeFeature =
                    if (maxBiz <= 1) com.example.domain.GatedFeature.SECOND_BUSINESS
                    else com.example.domain.GatedFeature.UNLIMITED_BUSINESSES
                } else {
                  editingBusinessId = null
                  navController.navigate(ROUTE_BUSINESS_SETUP)
                }
              },
              onSyncNow = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.AUTO_CLOUD_SYNC, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.AUTO_CLOUD_SYNC
                } else {
                  viewModel.syncNow(silent = false)
                }
              },
              onBuildBackupJson = { viewModel.buildJsonBackup() },
              onSignOut = { signOut(credentialManager = credentialManager, scope = scope) },
              onDeleteAccount = { onResult ->
                reauthenticateWithGoogle(
                  context = context,
                  credentialManager = credentialManager,
                  scope = scope,
                ) { reauthError ->
                  if (reauthError != null) {
                    onResult(Result.failure(IllegalStateException(reauthError)))
                  } else {
                    viewModel.deleteAccount(
                      clearLocalFiles = {
                        listOf("branding", "invoices", "exports", "barcodes").forEach { dir ->
                          java.io.File(context.filesDir, dir).deleteRecursively()
                        }
                      },
                      onComplete = onResult,
                    )
                  }
                }
              },
              accountDeletionInProgress = accountDeletionState is com.example.ui.AccountDeletionState.InProgress,
              contentPadding = innerPadding,
              appLanguage = appLanguage,
              onSetLanguage = { lang -> scope.launch { prefs.setAppLanguage(lang) } },
              biometricEnabled = biometricEnabled,
              onSetBiometric = { enabled -> scope.launch { prefs.setBiometricLockEnabled(enabled) } },
              onUpdateBranding = { logo, sig, themeId, colorHex, loyaltyOn, loyaltyRate, godownOn, gstType ->
                if (sig != null && sig.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.SIGNATURE_EMBED
                  return@SettingsScreen
                }
                if (themeId != null && !com.example.domain.FeatureGate.isThemeAllowed(themeId, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.PRO_THEMES
                  return@SettingsScreen
                }
                if (godownOn == true && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.MULTI_GODOWN, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.MULTI_GODOWN
                  return@SettingsScreen
                }
                if (loyaltyOn == true && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.LOYALTY_REWARDS, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.LOYALTY_REWARDS
                  return@SettingsScreen
                }
                viewModel.updateBusinessBranding(
                  logoPath = logo,
                  signaturePath = sig,
                  selectedThemeId = themeId,
                  themeColorHex = colorHex,
                  isGodownEnabled = godownOn,
                  loyaltyEnabled = loyaltyOn,
                  loyaltyPointsPer100Rs = loyaltyRate,
                  gstRegType = gstType,
                )
              },
              onCloseFiscalYear = { prefix -> viewModel.closeFinancialYear(prefix) },
              onRestoreJsonBackup = { json -> viewModel.restoreFromJsonBackup(json) },
              onBuildItemsCsv = { ReportsAndComplianceEngine.buildItemsCsv(items) },
              onBuildPartiesCsv = {
                ReportsAndComplianceEngine.buildPartiesCsv(partiesWithBalance.map { it.party })
              },
              thermalWidthMm = thermalWidthMm,
              onSetThermalWidth = { mm -> scope.launch { prefs.setThermalWidthMm(mm) } },
              printerMac = printerMac,
              onSetPrinterMac = { mac -> scope.launch { prefs.setPrinterMac(mac) } },
              strings = strings,
              pinLockEnabled = appPinLockEnabled,
              hasPinConfigured = activeBiz.pinHash.isNotBlank(),
              onSetBusinessPin = { pin -> viewModel.setBusinessPinLock(pin); pinUnlocked = true },
              onDisableBusinessPin = { viewModel.disableBusinessPinLock() },
              onSetAllowNegativeStock = { allow ->
                viewModel.updateBusinessBranding(allowNegativeStock = allow)
              },
              onUpdateReferredByCode = { code ->
                viewModel.updateBusinessBranding(referredByCode = code)
              },
              onResetBusinessData = { viewModel.resetActiveBusinessData() },
              onDeleteBusiness = { bizId -> viewModel.deleteBusiness(bizId) },
              onSaveTypedSignature = { text, styleId, colorHex ->
                if (text.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.SIGNATURE_EMBED
                } else {
                  viewModel.saveBusinessTypedSignature(text, styleId, colorHex)
                }
              },
              onClearTypedSignature = { viewModel.clearBusinessTypedSignature() },
              onOpenInvoiceSettings = { navController.navigate(ROUTE_INVOICE_SETTINGS) },
              onOpenStaffAttendance = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.STAFF_PAYROLL, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.STAFF_PAYROLL
                } else {
                  navController.navigate(ROUTE_STAFF_ATTENDANCE)
                }
              },
              onOpenLoyalty = {
                if (!com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.LOYALTY_REWARDS, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.LOYALTY_REWARDS
                } else {
                  navController.navigate(ROUTE_LOYALTY)
                }
              },
              onOpenGstFinder = { navController.navigate(ROUTE_GST_FINDER) },
              onOpenRecycleBin = { navController.navigate(ROUTE_RECYCLE_BIN) },
              onOpenContactSupport = { navController.navigate(ROUTE_CONTACT_SUPPORT) },
              overdueAlertsEnabled = overdueAlertsEnabled,
              onToggleOverdueAlerts = { viewModel.setOverdueAlertsEnabled(it) },
              dailySummaryEnabled = dailySummaryEnabled,
              onToggleDailySummary = { viewModel.setDailySummaryEnabled(it) },
              staffReminderEnabled = staffReminderEnabled,
              onToggleStaffReminder = { viewModel.setStaffReminderEnabled(it) },
              onSaveCustomFieldsConfig = { cfgJson -> viewModel.updateCustomFieldsConfig(cfgJson) },
              canResetData = activeStaffRole.canDeleteOrReset,
              openHelpTrigger = settingsHelpTrigger,
              categories = categories,
              onSaveCategory = { name, catType -> viewModel.saveCategory(name, catType) },
              onRenameCategory = { cat, newName -> viewModel.renameCategory(cat, newName) },
              onDeleteCategory = { cat -> viewModel.deleteCategory(cat) },
              isJoinedStaffDevice = isJoinedStaffDevice,
              onJoinByCode = { code -> viewModel.joinBusinessWithCode(code) },
              entitlement = entitlement,
              staffInheritedPlanTier = staffInheritedPlanTier,
              onOpenPricing = if (com.example.domain.KarobarBillingConfig.PAID_PLANS_ENABLED) {
                {
                  pricingFocusTier = com.example.domain.PlanTier.PLUS
                  navController.navigate(ROUTE_PRICING)
                }
              } else null,
            )
          }

          composable(ROUTE_CONTACT_SUPPORT) {
            ContactSupportScreen(
              strings = strings,
              onBack = { navController.popBackStack() },
            )
          }

          composable(ROUTE_PRICING) {
            if (!com.example.domain.KarobarBillingConfig.PAID_PLANS_ENABLED) {
              // Play build: no pricing or purchase route exists.
              androidx.compose.material3.AlertDialog(
                onDismissRequest = { navController.popBackStack() },
                title = { Text("Not available in this version") },
                text = { Text("This feature is not available in this version of Karobar.") },
                confirmButton = {
                  androidx.compose.material3.TextButton(onClick = { navController.popBackStack() }) {
                    Text("OK")
                  }
                },
              )
            } else {
              // Legacy pricing UI is unreachable in the Play build
              // (PAID_PLANS_ENABLED=false) and checkout is a no-op.
              androidx.compose.material3.AlertDialog(
                onDismissRequest = { navController.popBackStack() },
                title = { Text("Not available in this version") },
                text = { Text("This feature is not available in this version of Karobar.") },
                confirmButton = {
                  androidx.compose.material3.TextButton(onClick = { navController.popBackStack() }) {
                    Text("OK")
                  }
                },
              )
            }
          }

          composable(ROUTE_BUSINESS_SETUP) {
            val targetBiz = businesses.firstOrNull { it.id == editingBusinessId }
            var pendingTemplates by remember { mutableStateOf<List<com.example.domain.StarterProductTemplate>>(emptyList()) }
            var pendingTypedSig by remember { mutableStateOf<Triple<String, String, String>?>(null) }
            BusinessSetupScreen(
              existingBusiness = targetBiz,
              canNavigateBack = true,
              onNavigateBack = { navController.popBackStack() },
              strings = strings,
              onLookupGstin = { gstin, cb -> viewModel.lookupGstin(gstin, cb) },
              onImportStarterCatalog = { templates -> pendingTemplates = templates },
              onSaveTypedSignatureSetup = { text, styleId, colorHex ->
                if (text.isNotBlank() && !com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)) {
                  activeUpgradeFeature = com.example.domain.GatedFeature.SIGNATURE_EMBED
                  pendingTypedSig = null
                } else {
                  pendingTypedSig = if (text.isBlank()) null else Triple(text, styleId, colorHex)
                }
              },
              onSaveFullSetup = { legalName, tradeName, phone, email, gstin, gstReg, stateCode, address, prefix, nextNum, upi, terms, refBy, bizType, logoPath, sigPath ->
                val allowSig = com.example.domain.FeatureGate.isAllowed(com.example.domain.GatedFeature.SIGNATURE_EMBED, entitlement)
                val typedTriple = if (allowSig) pendingTypedSig else null
                val safeSigPath = if (allowSig) sigPath else (targetBiz?.signaturePath.orEmpty())
                viewModel.saveBusiness(
                  existingId = targetBiz?.id,
                  legalName = legalName,
                  tradeName = tradeName,
                  phone = phone,
                  email = email,
                  gstin = gstin,
                  gstRegistered = gstReg,
                  stateCode = stateCode,
                  address = address,
                  invoicePrefix = prefix,
                  nextInvoiceNumber = nextNum,
                  upiId = upi,
                  terms = terms,
                  referredByCode = refBy,
                  initialStarterTemplates = pendingTemplates,
                  businessType = bizType,
                  logoPath = logoPath,
                  signaturePath = safeSigPath,
                  typedSignatureText = typedTriple?.first,
                  typedSignatureStyle = typedTriple?.second,
                  typedSignatureColorHex = typedTriple?.third,
                  signatureMode = if (typedTriple != null) "TYPED" else if (safeSigPath.isNotBlank()) "IMAGE" else null,
                  onDone = { navController.popBackStack() },
                )
                pendingTemplates = emptyList()
                pendingTypedSig = null
              },
              onJoinByCode = { code, onDone ->
                viewModel.joinBusinessWithCode(code) {
                  onDone()
                  navController.popBackStack()
                }
              },
            )
          }
        }
      }
    }
  }

  if (showQuickPaymentPartyPicker) {
    ModalBottomSheet(onDismissRequest = { showQuickPaymentPartyPicker = false }) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp)) {
        Text("Select Party for Payment", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(
          modifier = Modifier.height(300.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(partiesWithBalance, key = { it.party.id }) { item ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier =
                Modifier.fillMaxWidth().clickable {
                  quickPaymentParty = item.party
                  showQuickPaymentPartyPicker = false
                },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = item.party.name,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = GstCalculator.formatInr(kotlin.math.abs(item.balancePaise)),
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  quickPaymentParty?.let { selected ->
    RecordPaymentBottomSheet(
      party = selected,
      unpaidInvoices =
        invoices.filter {
          it.invoice.partyId == selected.id &&
            it.invoice.status != "CANCELLED" &&
            it.invoice.paidPaise < it.invoice.grandTotalPaise
        },
      onDismiss = { quickPaymentParty = null },
      bankAccounts = bankAccounts,
      onSaveExtended = { invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chqStatus, chqDateMs, chqBank ->
        viewModel.recordPayment(selected, invoiceId, direction, mode, amountPaise, refNo, notes, accountId, chqStatus, chqDateMs, chqBank)
        quickPaymentParty = null
      },
    )
  }

  if (showOcrSheet) {
    OcrBillScannerSheet(
      initialImageUri = pendingOcrImageUri,
      onDismiss = { showOcrSheet = false; pendingOcrImageUri = null },
      onApplyDraft = { draft ->
        showOcrSheet = false
        pendingOcrImageUri = null
        pendingBillDraft = draft
        navController.navigate(ROUTE_CREATE_INVOICE)
      },
      strings = strings,
    )
  }

  activeUpgradeFeature?.let {
    // Locked features in the Play build show a neutral message only:
    // no plan names, prices, trial, or purchase route.
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { activeUpgradeFeature = null },
      title = { Text("Not available in this version") },
      text = { Text("This feature is not available in this version of Karobar.") },
      confirmButton = {
        androidx.compose.material3.TextButton(onClick = { activeUpgradeFeature = null }) {
          Text("OK")
        }
      },
    )
  }
}

@Composable
private fun KarobarSplashLoadingScreen(subtitle: String? = null) {
  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        modifier = Modifier.size(68.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = "₹",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
      Text(
        text = "Karobar",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
      )
      androidx.compose.material3.CircularProgressIndicator(
        modifier = Modifier.size(24.dp),
        strokeWidth = 2.5.dp,
        color = MaterialTheme.colorScheme.primary,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
