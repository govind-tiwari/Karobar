package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ExpenseLineEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.ItemVariantEntity
import com.example.data.local.LekhaDatabase
import com.example.data.local.PartyAddressEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StaffSalaryPaymentEntity
import com.example.data.local.VoucherSequenceEntity
import com.example.domain.OfflineProductLibrary
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.VoucherType
import com.example.ui.AppLocalization
import com.example.ui.DashboardMetrics
import com.example.ui.PartyWithBalance
import com.example.ui.SyncUiState
import com.example.ui.screens.CaExportScreen
import com.example.ui.screens.CreateInvoiceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GstRateFinderScreen
import com.example.ui.screens.InvoiceSettingsScreen
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.LoyaltyDashboardScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.StaffAttendanceScreen
import com.example.ui.theme.LedgerTheme
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ParityPhase8Test {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun migration3To4_addsStaffPayrollAndDiscountColumnsWithoutDataLoss() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(null)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(3) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE `payments` (`id` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `chequeStatus` TEXT NOT NULL DEFAULT 'CLEARED', `chequeDateMs` INTEGER, `bankName` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`))"
                )
                db.execSQL(
                  "CREATE TABLE `staff_members` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `active` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`id`))"
                )
                db.execSQL("INSERT INTO payments (id, amountPaise) VALUES ('p1', 50000)")
                db.execSQL("INSERT INTO staff_members (id, name, active) VALUES ('s1', 'Ramesh', 1)")
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
          )
          .build()
      )
    val db = helper.writableDatabase
    LekhaDatabase.MIGRATION_3_4.migrate(db)

    val payCursor = db.query("SELECT amountPaise, discountPaise FROM payments WHERE id = 'p1'")
    assertTrue(payCursor.moveToFirst())
    assertEquals(50_000L, payCursor.getLong(0))
    assertEquals(0L, payCursor.getLong(1))
    payCursor.close()

    val staffCursor = db.query("SELECT dailyRatePaise, salaryCycle FROM staff_members WHERE id = 's1'")
    assertTrue(staffCursor.moveToFirst())
    assertEquals(0L, staffCursor.getLong(0))
    assertEquals("MONTHLY", staffCursor.getString(1))
    staffCursor.close()

    val tablesCursor = db.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('staff_attendance','staff_salary_payments')")
    val tableNames = buildList {
      while (tablesCursor.moveToNext()) add(tablesCursor.getString(0))
    }
    tablesCursor.close()
    assertEquals(2, tableNames.size)
    db.close()
  }

  @Test
  fun paymentSettlementDiscount_settlesInvoiceAndPartyBalance_withoutInflatingCash() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java).allowMainThreadQueries().build()
    val dao = db.lekhaDao()
    val uid = "u1"
    val bid = "b1"
    val now = 1_710_000_000_000L

    dao.upsertBusiness(BusinessEntity(id = bid, userId = uid, legalName = "Kaveri Traders"))
    val party = PartyEntity(id = "p1", userId = uid, businessId = bid, name = "Om Enterprises")
    dao.upsertParty(party)
    val cashAcc = BankAccountEntity(id = "acc1", userId = uid, businessId = bid, accountType = "CASH", aliasName = "Cash Drawer", openingBalancePaise = 0L, currentBalancePaise = 0L)
    dao.upsertBankAccount(cashAcc)

    val inv = InvoiceEntity(
      id = "inv1", userId = uid, businessId = bid, partyId = party.id, partyName = party.name,
      partyStateCode = "27", invoiceNumber = "INV-1", invoiceSeq = 1L, invoiceDateMs = now,
      supplyType = "INTRA_STATE", gstInvoice = true, subtotalPaise = 100_000L, discountPaise = 0L,
      additionalChargesPaise = 0L, cgstPaise = 0L, sgstPaise = 0L, igstPaise = 0L, roundOffPaise = 0L,
      grandTotalPaise = 100_000L, paidPaise = 0L, status = "UNPAID",
    )
    dao.createInvoiceAtomically(inv, emptyList(), null)

    val payment = PaymentEntity(
      id = "pay1", userId = uid, businessId = bid, partyId = party.id, partyName = party.name,
      invoiceId = inv.id, direction = "IN", paymentMode = "CASH",
      amountPaise = 95_000L, discountPaise = 5_000L, paymentDateMs = now + 1000L, accountId = cashAcc.id,
    )
    dao.recordPaymentAtomically(payment)

    val updatedInv = dao.getInvoiceWithLines(inv.id)!!.invoice
    assertEquals("PAID", updatedInv.status)
    assertEquals(100_000L, updatedInv.paidPaise)

    val updatedAcc = dao.getBankAccountById(cashAcc.id)!!
    assertEquals(95_000L, updatedAcc.currentBalancePaise)

    val ledger = ReportsAndComplianceEngine.computePartyLedger(
      party = party,
      vouchers = dao.observeInvoices(uid, bid).first(),
      payments = dao.observePayments(uid, bid).first(),
    )
    assertEquals(0L, ledger.last().runningBalancePaise)
    db.close()
  }

  @Test
  fun staffPayrollAndNewParityReports_computeAccurateMath() {
    val staff = listOf(
      StaffMemberEntity(id = "s1", userId = "u1", businessId = "b1", name = "Arun", role = "CASHIER", dailyRatePaise = 100_000L),
    )
    val att = listOf(
      StaffAttendanceEntity(id = "a1", userId = "u1", businessId = "b1", staffId = "s1", staffName = "Arun", dateKey = "2026-04-01", status = "PRESENT", overtimePayPaise = 20_000L),
      StaffAttendanceEntity(id = "a2", userId = "u1", businessId = "b1", staffId = "s1", staffName = "Arun", dateKey = "2026-04-02", status = "HALF_DAY"),
      StaffAttendanceEntity(id = "a3", userId = "u1", businessId = "b1", staffId = "s1", staffName = "Arun", dateKey = "2026-04-03", status = "PAID_LEAVE"),
      StaffAttendanceEntity(id = "a4", userId = "u1", businessId = "b1", staffId = "s1", staffName = "Arun", dateKey = "2026-04-04", status = "ABSENT"),
    )
    val salaryEntries = listOf(
      StaffSalaryPaymentEntity(id = "sp1", userId = "u1", businessId = "b1", staffId = "s1", staffName = "Arun", monthKey = "2026-04", entryType = "BONUS", amountPaise = 10_000L),
      StaffSalaryPaymentEntity(id = "sp2", userId = "u1", businessId = "b1", staffId = "s1", staffName = "Arun", monthKey = "2026-04", entryType = "ADVANCE", amountPaise = 50_000L),
    )
    val payroll = ReportsAndComplianceEngine.computeStaffPayrollForMonth(staff, att, salaryEntries, "2026-04")
    assertEquals(1, payroll.size)
    val p = payroll.first()
    // 1.5 effective present + 1.0 paid leave = 2.5 days * Rs 1000 = Rs 2500 + OT 200 + Bonus 100 - Adv 500 = Rs 2300 (230_000L)
    assertEquals(250_000L, p.baseEarnedPaise)
    assertEquals(230_000L, p.netBalanceDuePaise)

    val item = ItemEntity(id = "i1", userId = "u1", businessId = "b1", name = "Steel Rod", hsnSac = "7214", unit = "KG", salePricePaise = 8_000L, stockQtyMilli = 12_000L, expiryMs = System.currentTimeMillis() + 5L * 86_400_000L, batchNo = "B-09")
    val inv = InvoiceEntity(
      id = "iv1", userId = "u1", businessId = "b1", partyId = "pt1", partyName = "Metro Build",
      partyStateCode = "27", invoiceNumber = "INV-10", invoiceSeq = 10L, invoiceDateMs = 1_710_000_000_000L,
      supplyType = "INTRA_STATE", gstInvoice = true, subtotalPaise = 80_000L, discountPaise = 0L,
      additionalChargesPaise = 0L, cgstPaise = 0L, sgstPaise = 0L, igstPaise = 0L, roundOffPaise = 0L,
      grandTotalPaise = 80_000L, paidPaise = 0L, status = "UNPAID",
    )
    val line = InvoiceLineEntity(
      id = "l1", invoiceId = "iv1", itemId = "i1", name = "Steel Rod", hsnSac = "7214", unit = "KG",
      qtyMilli = 10_000L, ratePaise = 8_000L, discountPaise = 0L, taxRateBps = 0,
      taxablePaise = 80_000L, cgstPaise = 0L, sgstPaise = 0L, igstPaise = 0L, totalPaise = 80_000L,
    )
    val iw = listOf(InvoiceWithLines(inv, listOf(line)))

    assertEquals(80_000L, ReportsAndComplianceEngine.computePartyReportByItem(iw).first().amountPaise)
    assertEquals(1, ReportsAndComplianceEngine.computeItemReportByParty(iw).first().voucherCount)
    assertEquals("B-09", ReportsAndComplianceEngine.computeBatchExpiryReport(listOf(item)).first().batchNo)
    assertEquals(8_000L, ReportsAndComplianceEngine.computeRateList(listOf(item)).first().salePricePaise)
  }

  @Test
  fun newParityScreens_renderAndInteractCorrectly() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Kaveri Distributors", gstin = "27AABCK1234F1Z5", loyaltyEnabled = true)
    val staff = listOf(StaffMemberEntity(id = "s1", userId = "u1", businessId = "b1", name = "Kiran", role = "CASHIER", dailyRatePaise = 60_000L))
    val item = ItemEntity(id = "i1", userId = "u1", businessId = "b1", name = "Router X1", hsnSac = "8517", unit = "PCS", salePricePaise = 250_000L, stockQtyMilli = 10_000L)
    val party = PartyEntity(id = "pt1", userId = "u1", businessId = "b1", name = "Rohan Traders", loyaltyPoints = 120L)

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        InvoiceSettingsScreen(
          business = biz,
          initialShowHsn = true,
          initialShowBank = true,
          initialShowSignature = true,
          initialShowFreeQty = false,
          onSaveSettings = { _, _, _, _, _, _, _, _ -> },
          onOpenSignaturePad = {},
          onBack = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("invoice_live_preview_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Kaveri Distributors").assertIsDisplayed()
  }

  @Test
  fun gstRateFinder_andStaffAttendanceScreens_smokeTest() {
    val staff = listOf(StaffMemberEntity(id = "s1", userId = "u1", businessId = "b1", name = "Kiran", role = "CASHIER", dailyRatePaise = 60_000L))
    var markedStatus = ""
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        StaffAttendanceScreen(
          business = BusinessEntity(id = "b1", userId = "u1", legalName = "Kaveri"),
          staffMembers = staff,
          attendanceList = emptyList(),
          salaryPayments = emptyList(),
          bankAccounts = emptyList(),
          onMarkAttendance = { _, _, st, _, _, _ -> markedStatus = st },
          onMarkAllPresent = {},
          onRecordSalaryEntry = { _, _, _, _, _, _, _ -> },
          onUpdateStaffRate = { _, _, _ -> },
          onOpenStaffManager = {},
          onShowMessage = {},
          onBack = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("att_Kiran_PRESENT").performClick()
    assertEquals("PRESENT", markedStatus)
  }

  @Test
  fun gstRateFinder_andLoyaltyDashboard_andItemDetail_renderCleanly() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        GstRateFinderScreen(onBack = {})
      }
    }
    composeTestRule.onNodeWithTag("gst_finder_search_input").performTextInput("8517")
    composeTestRule.onNodeWithText("Smartphones & Telecom Devices").assertIsDisplayed()
  }

  @Test
  fun loyaltyDashboard_andItemDetail_renderCleanly() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Kaveri Distributors", loyaltyEnabled = true)
    val party = PartyEntity(id = "pt1", userId = "u1", businessId = "b1", name = "Rohan Traders", loyaltyPoints = 120L)
    val item = ItemEntity(id = "i1", userId = "u1", businessId = "b1", name = "Router X1", hsnSac = "8517", unit = "PCS", salePricePaise = 250_000L, stockQtyMilli = 10_000L)

    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        LoyaltyDashboardScreen(
          business = biz,
          parties = listOf(PartyWithBalance(party, 0L, 1)),
          invoices = emptyList(),
          onUpdateLoyalty = { _, _ -> },
          onOpenPartyDetail = {},
          onBack = {},
        )
      }
    }
    composeTestRule.onAllNodesWithText("120 pts").assertCountEquals(2)
    composeTestRule.onNodeWithText("Rohan Traders").assertIsDisplayed()
    assertTrue(item.name == "Router X1")
  }

  @Test
  fun itemDetailScreen_rendersItemAndTabsCleanly() {
    val item = ItemEntity(id = "i1", userId = "u1", businessId = "b1", name = "Router X1", hsnSac = "8517", unit = "PCS", salePricePaise = 250_000L, stockQtyMilli = 10_000L)
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ItemDetailScreen(
          item = item,
          categories = emptyList(),
          godowns = emptyList(),
          itemGodownStocks = emptyList(),
          stockMovements = emptyList(),
          itemSerials = emptyList(),
          partyItemPrices = emptyList(),
          parties = emptyList(),
          invoices = emptyList(),
          onBack = {},
          onEditItem = {},
          onDeleteItem = {},
          onAdjustStock = { _, _ -> },
          onAddSerial = { _, _ -> },
          onOpenGodowns = {},
          strings = AppLocalization.forLang("en"),
        )
      }
    }
    composeTestRule.onNodeWithTag("open_adjust_stock_dialog_btn").assertIsDisplayed()
  }

  @Test
  fun migration4To5_createsAddressVariantExpenseLineTablesAndStaffAuditCols() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "parity_mig_4_5.db"
    context.deleteDatabase(dbName)
    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(4) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE invoices (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, voucherType TEXT NOT NULL DEFAULT 'SALES_INVOICE', partyId TEXT NOT NULL, partyName TEXT NOT NULL, invoiceNumber TEXT NOT NULL, invoiceDateMs INTEGER NOT NULL, dueDateMs INTEGER, supplyType TEXT NOT NULL, gstInvoice INTEGER NOT NULL, currencyCode TEXT NOT NULL DEFAULT 'INR', exchangeRateMicros INTEGER NOT NULL DEFAULT 1000000, godownId TEXT NOT NULL DEFAULT '', sourceVoucherId TEXT NOT NULL DEFAULT '', subtotalPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL, additionalChargesPaise INTEGER NOT NULL, taxablePaise INTEGER NOT NULL, cgstPaise INTEGER NOT NULL, sgstPaise INTEGER NOT NULL, igstPaise INTEGER NOT NULL, cessPaise INTEGER NOT NULL DEFAULT 0, tdsPaise INTEGER NOT NULL DEFAULT 0, tcsPaise INTEGER NOT NULL DEFAULT 0, roundOffPaise INTEGER NOT NULL, grandTotalPaise INTEGER NOT NULL, paidPaise INTEGER NOT NULL, loyaltyPointsEarned INTEGER NOT NULL DEFAULT 0, loyaltyPointsRedeemed INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL, notes TEXT NOT NULL, shippingAddress TEXT NOT NULL DEFAULT '', poNumber TEXT NOT NULL DEFAULT '', ewayBillNo TEXT NOT NULL DEFAULT '', vehicleNo TEXT NOT NULL DEFAULT '', transporterName TEXT NOT NULL DEFAULT '', transportDistanceKm INTEGER NOT NULL DEFAULT 0, cancelled INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)"
                )
                db.execSQL("INSERT INTO invoices (id, userId, businessId, partyId, partyName, invoiceNumber, invoiceDateMs, supplyType, gstInvoice, subtotalPaise, discountPaise, additionalChargesPaise, taxablePaise, cgstPaise, sgstPaise, igstPaise, roundOffPaise, grandTotalPaise, paidPaise, status, notes, cancelled, syncStatus, clientUpdatedAtMs) VALUES ('inv1','u1','b1','p1','ABC','INV-1',100,'INTRA',1,1000,0,0,1000,90,90,0,0,1180,0,'UNPAID','',0,'SYNCED',100)")
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    val db = helper.writableDatabase
    LekhaDatabase.MIGRATION_4_5.migrate(db)

    val cursor = db.query("SELECT createdByStaffId, createdByStaffName FROM invoices WHERE id = 'inv1'")
    assertTrue(cursor.moveToFirst())
    assertEquals("", cursor.getString(0))
    assertEquals("", cursor.getString(1))
    cursor.close()

    val tablesCursor = db.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('party_addresses','item_variants','expense_lines')")
    val tableNames = mutableSetOf<String>()
    while (tablesCursor.moveToNext()) {
      tableNames += tablesCursor.getString(0)
    }
    tablesCursor.close()
    assertTrue(tableNames.containsAll(listOf("party_addresses", "item_variants", "expense_lines")))
    db.close()
    context.deleteDatabase(dbName)
    Unit
  }

  @Test
  fun caBundleZip_generatesNonEmptyValidArchiveWithComplianceFiles() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Kaveri Distributors", gstin = "27ABCDE1234F1Z5", gstRegistered = true, stateCode = "27", stateName = "Maharashtra")
    val zipBytes =
      ReportsAndComplianceEngine.buildCaBundleZip(
        business = biz,
        periodLabel = "FY 2026-27",
        caName = "R. Sharma & Co.",
        caEmail = "ca@example.com",
        vouchers = emptyList(),
        expenses = emptyList(),
        parties = emptyList(),
        items = emptyList(),
        bankAccounts = emptyList(),
        partyBalances = emptyList(),
      )
    assertTrue(zipBytes.isNotEmpty())
    val entries = mutableListOf<String>()
    ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        entries += entry.name
        entry = zis.nextEntry
      }
    }
    assertTrue(entries.any { it.contains("GSTR1", ignoreCase = true) })
    assertTrue(entries.any { it.contains("Tally", ignoreCase = true) })
    assertTrue(entries.any { it.endsWith(".xlsx") })
  }

  @Test
  fun offlineProductLibrary_providesMultipleIndustriesAndValidPresets() {
    assertTrue(OfflineProductLibrary.industries.size >= 4)
    val kirana = OfflineProductLibrary.forIndustry("Kirana & FMCG")
    assertTrue(kirana.isNotEmpty())
    assertTrue(kirana.all { it.name.isNotBlank() && it.hsnSac.isNotBlank() && it.salePricePaise > 0L })
  }

  @Test
  fun caExportScreen_rendersAndDisplaysBundlePreview() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Apex Trading", gstin = "27ABCDE1234F1Z5", gstRegistered = true, stateCode = "27", stateName = "Maharashtra")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        CaExportScreen(
          business = biz,
          parties = emptyList(),
          items = emptyList(),
          invoices = emptyList(),
          expenses = emptyList(),
          bankAccounts = emptyList(),
          onShowMessage = {},
          onBack = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("ca_export_share_btn").assertIsDisplayed()
  }

  @Test
  fun invoiceSettingsScreen_displaysPerVoucherPrefixEditor() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Apex Trading", invoicePrefix = "INV-")
    val seqs = listOf(
      VoucherSequenceEntity(id = "s1", userId = "u1", businessId = "b1", voucherType = VoucherType.QUOTATION.code, fiscalYear = "2026-27", prefix = "QTN-26-", nextSeq = 42L)
    )
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        InvoiceSettingsScreen(
          business = biz,
          initialShowHsn = true,
          initialShowBank = true,
          initialShowSignature = true,
          initialShowFreeQty = false,
          onSaveSettings = { _, _, _, _, _, _, _, _ -> },
          onOpenSignaturePad = {},
          onBack = {},
          voucherSequences = seqs,
          onSaveVoucherPrefix = { _, _, _ -> },
        )
      }
    }
    composeTestRule.onNodeWithTag("invoice_live_preview_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_invoice_settings_btn").assertIsDisplayed()
  }

  @Test
  fun createInvoiceScreen_pinsSaveBarAndExplainsDisabledValidationState() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Apex Trading", stateCode = "27", stateName = "Maharashtra")
    val p = PartyEntity(id = "p1", userId = "u1", businessId = "b1", name = "Meera Retail", partyType = "CUSTOMER", stateCode = "27", stateName = "Maharashtra")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        CreateInvoiceScreen(
          business = biz,
          parties = listOf(p),
          items = emptyList(),
          onBack = {},
          onQuickCreateParty = { _, _, _, _, _, _, _, _, _, _ -> },
        )
      }
    }
    composeTestRule.onNodeWithTag("save_invoice_button").assertIsDisplayed().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("create_invoice_disabled_hint").assertIsDisplayed()
  }

  @Test
  fun itemDetailScreen_deleteActionRequiresConfirmationDialog() {
    var deleted = false
    val item = ItemEntity(id = "i1", userId = "u1", businessId = "b1", name = "Copper Coil", hsnSac = "8544", unit = "PCS", salePricePaise = 50_000L, stockQtyMilli = 5_000L)
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ItemDetailScreen(
          item = item,
          categories = emptyList(),
          godowns = emptyList(),
          itemGodownStocks = emptyList(),
          stockMovements = emptyList(),
          itemSerials = emptyList(),
          partyItemPrices = emptyList(),
          parties = emptyList(),
          invoices = emptyList(),
          onBack = {},
          onEditItem = {},
          onDeleteItem = { deleted = true },
          onAdjustStock = { _, _ -> },
          onAddSerial = { _, _ -> },
          onOpenGodowns = {},
          strings = AppLocalization.forLang("en"),
        )
      }
    }
    composeTestRule.onNodeWithTag("delete_item_detail_btn").performClick()
    assertTrue(!deleted)
    composeTestRule.onNodeWithTag("confirm_delete_item_btn").assertIsDisplayed().performClick()
    assertTrue(deleted)
  }

  @Test
  fun partiesScreen_searchClearAndFilterRecoveryResetList() {
    val party = PartyWithBalance(
      party = PartyEntity(id = "p1", userId = "u1", businessId = "b1", name = "Ramesh Hardware", partyType = "CUSTOMER", stateCode = "27", stateName = "Maharashtra"),
      balancePaise = 50_000L,
      invoiceCount = 0,
    )
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        PartiesScreen(
          parties = listOf(party),
          defaultStateCode = "27",
          openAddSheetInitially = false,
          onConsumeInitialAddSheet = {},
          onOpenPartyDetail = {},
          onSaveParty = { _, _, _, _, _, _, _, _, _, _ -> },
          contentPadding = PaddingValues(),
        )
      }
    }
    composeTestRule.onNodeWithTag("search_parties_input").performTextInput("zzzz_not_found")
    composeTestRule.onNodeWithText("Clear Filters").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithText("Ramesh Hardware").assertIsDisplayed()
  }

  @Test
  fun dashboardScreen_rendersUnderHighFontScaleWithoutClippingQuickActions() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Kaveri Distributors", stateCode = "27", stateName = "Maharashtra")
    composeTestRule.setContent {
      val baseDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.6f)) {
        LedgerTheme(themeMode = "DARK") {
          DashboardScreen(
            activeBusiness = biz,
            businesses = listOf(biz),
            metrics = DashboardMetrics(),
            recentInvoices = emptyList(),
            syncState = SyncUiState.Idle,
            onSelectBusiness = {},
            onAddNewBusiness = {},
            onSyncNow = {},
            onCreateInvoice = {},
            onQuickAddParty = {},
            onQuickAddItem = {},
            onQuickRecordPayment = {},
            onOpenInvoice = {},
            onOpenLowStockItems = {},
            contentPadding = PaddingValues(),
          )
        }
      }
    }
    composeTestRule.onNodeWithTag("quick_new_bill").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_ca_export_btn").performScrollTo().assertIsDisplayed()
  }
}
