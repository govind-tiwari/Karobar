package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.local.LekhaDatabase
import com.example.data.local.PartyEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.domain.GstCalculator
import com.example.ui.LekhaViewModel
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.CreateInvoiceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InvoiceDetailScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ItemsScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.PartyDetailScreen
import com.example.ui.screens.RecordPaymentBottomSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LekhaBillTheme
import com.google.firebase.Firebase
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

private data class TopTabItem(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { LekhaRoot() }
  }
}

@Composable
fun LekhaRoot() {
  val context = LocalContext.current
  val prefs = remember(context) { UserPreferences(context.applicationContext) }
  val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = "SYSTEM")
  val darkTheme =
    when (themeMode) {
      "LIGHT" -> false
      "DARK" -> true
      else -> isSystemInDarkTheme()
    }

  val authFlow = remember { Firebase.auth.authStateFlow() }
  val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

  LekhaBillTheme(darkTheme = darkTheme) {
    val user = currentUser
    if (user == null) {
      AuthScreen(onAuthSuccess = {})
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
  prefs: UserPreferences,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val businesses by viewModel.businesses.collectAsStateWithLifecycle()
  val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
  val partiesWithBalance by viewModel.partiesWithBalance.collectAsStateWithLifecycle()
  val items by viewModel.items.collectAsStateWithLifecycle()
  val invoices by viewModel.invoices.collectAsStateWithLifecycle()
  val payments by viewModel.payments.collectAsStateWithLifecycle()
  val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val syncState by viewModel.syncState.collectAsStateWithLifecycle()
  val lastSyncMs by viewModel.lastSyncMs.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(snackbarMessage) {
    val msg = snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearSnackbar()
  }

  val activeBiz = activeBusiness
  if (activeBiz == null) {
    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        BusinessSetupScreen(
          existingBusiness = null,
          canNavigateBack = false,
          onNavigateBack = {},
          onSave = { legalName, tradeName, phone, email, gstin, gstReg, stateCode, address, prefix, nextNum, upi, terms ->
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
            )
          },
        )
      }
    }
    return
  }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

  var openAddPartyOnTab by remember { mutableStateOf(false) }
  var openAddItemOnTab by remember { mutableStateOf(false) }
  var itemsInitialFilter by remember { mutableStateOf("ALL") }
  var editingBusinessId by remember { mutableStateOf<String?>(null) }
  var quickPaymentParty by remember { mutableStateOf<PartyEntity?>(null) }
  var showQuickPaymentPartyPicker by remember { mutableStateOf(false) }

  val topTabs =
    remember {
      listOf(
        TopTabItem(ROUTE_DASHBOARD, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        TopTabItem(ROUTE_PARTIES, "Parties", Icons.Filled.People, Icons.Outlined.People, "nav_parties"),
        TopTabItem(ROUTE_ITEMS, "Items", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_items"),
        TopTabItem(
          ROUTE_INVOICES,
          "Bills",
          Icons.AutoMirrored.Filled.ReceiptLong,
          Icons.AutoMirrored.Outlined.ReceiptLong,
          "nav_bills",
        ),
        TopTabItem(ROUTE_SETTINGS, "More", Icons.Filled.Tune, Icons.Outlined.Tune, "nav_more"),
      )
    }

  val showChrome = currentRoute in topTabs.map { it.route }

  fun navigateTab(route: String) {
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
            NavigationRailItem(
              selected = selected,
              onClick = { navigateTab(tab.route) },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = tab.label,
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
              text = { Text("Create Bill") },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.testTag("fab_create_bill"),
            )
          }
        },
        bottomBar = {
          if (!useRail && showChrome) {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
              topTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = tab.label,
                    )
                  },
                  label = { Text(tab.label) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        NavHost(
          navController = navController,
          startDestination = ROUTE_DASHBOARD,
          modifier = Modifier.fillMaxSize(),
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
                editingBusinessId = null
                navController.navigate(ROUTE_BUSINESS_SETUP)
              },
              onSyncNow = { viewModel.syncNow(silent = false) },
              onCreateInvoice = { navController.navigate(ROUTE_CREATE_INVOICE) },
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
            )
          }

          composable(ROUTE_PARTIES) {
            PartiesScreen(
              parties = partiesWithBalance,
              defaultStateCode = activeBiz.stateCode,
              openAddSheetInitially = openAddPartyOnTab,
              onConsumeInitialAddSheet = { openAddPartyOnTab = false },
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
              )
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
            )
          }

          composable(ROUTE_INVOICES) {
            InvoicesScreen(
              invoices = invoices,
              onCreateInvoice = { navController.navigate(ROUTE_CREATE_INVOICE) },
              onOpenInvoice = { invId -> navController.navigate("$ROUTE_INVOICE_DETAIL/$invId") },
              contentPadding = innerPadding,
            )
          }

          composable(ROUTE_CREATE_INVOICE) {
            CreateInvoiceScreen(
              business = activeBiz,
              parties = partiesWithBalance.map { it.party },
              items = items,
              onBack = { navController.popBackStack() },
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
              onSaveInvoice = { party, lines, gstInvoice, invDisc, extraCharges, autoRound, paidPaise, mode, notes ->
                viewModel.createInvoice(
                  party = party,
                  lines = lines,
                  gstInvoice = gstInvoice,
                  invoiceDiscountPaise = invDisc,
                  additionalChargesPaise = extraCharges,
                  autoRoundOff = autoRound,
                  paidAtCreationPaise = paidPaise,
                  paymentMode = mode,
                  notes = notes,
                ) { createdInvId ->
                  navController.navigate("$ROUTE_INVOICE_DETAIL/$createdInvId") {
                    popUpTo(ROUTE_CREATE_INVOICE) { inclusive = true }
                  }
                }
              },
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
              )
            }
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
                editingBusinessId = null
                navController.navigate(ROUTE_BUSINESS_SETUP)
              },
              onSyncNow = { viewModel.syncNow(silent = false) },
              onBuildBackupJson = { viewModel.buildJsonBackup() },
              onSignOut = { signOut(credentialManager = credentialManager, scope = scope) },
              contentPadding = innerPadding,
            )
          }

          composable(ROUTE_BUSINESS_SETUP) {
            val targetBiz = businesses.firstOrNull { it.id == editingBusinessId }
            BusinessSetupScreen(
              existingBusiness = targetBiz,
              canNavigateBack = true,
              onNavigateBack = { navController.popBackStack() },
              onSave = { legalName, tradeName, phone, email, gstin, gstReg, stateCode, address, prefix, nextNum, upi, terms ->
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
                  onDone = { navController.popBackStack() },
                )
              },
            )
          }
        }
      }
    }
  }

  if (showQuickPaymentPartyPicker) {
    ModalBottomSheet(onDismissRequest = { showQuickPaymentPartyPicker = false }) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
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
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(item.party.name, style = MaterialTheme.typography.titleMedium)
                Text(
                  text = GstCalculator.formatInr(kotlin.math.abs(item.balancePaise)),
                  style = MaterialTheme.typography.labelLarge,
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
      onSave = { invoiceId, direction, mode, amountPaise, refNo, notes ->
        viewModel.recordPayment(selected, invoiceId, direction, mode, amountPaise, refNo, notes)
        quickPaymentParty = null
      },
    )
  }
}
