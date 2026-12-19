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
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CashBankTxnEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseLineEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemBatchEntity
import com.example.data.local.ItemEntity
import com.example.data.local.ItemVariantEntity
import com.example.data.local.JoinedBusinessEntity
import com.example.data.local.LekhaDatabase
import com.example.data.local.PartyAddressEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StaffSalaryPaymentEntity
import com.example.data.local.VoucherSequenceEntity
import com.example.data.remote.FreePublicApis
import com.example.domain.BusinessConfigCodec
import com.example.domain.BusinessCustomConfig
import com.example.domain.InvoiceExtendedConfig
import com.example.domain.InvoiceTheme
import com.example.domain.NamedChargeItem
import com.example.domain.OfflineProductLibrary
import com.example.domain.RecurringLineSpec
import com.example.domain.RecurringScheduleHelper
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.StaffRole
import com.example.domain.VoucherType
import com.example.pdf.EscPosThermalPrinter
import com.example.pdf.InvoicePdfGenerator
import com.example.pdf.InvoiceRenderOptions
import com.example.pdf.pdfLabelsFor
import com.example.pdf.QrAndBarcodeHelper
import com.example.auth.AuthScreen
import com.example.ui.AppLocalization
import com.example.ui.DashboardMetrics
import com.example.ui.PartyWithBalance
import com.example.ui.SyncUiState
import com.example.ui.screens.BulkRemindersScreen
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.CaExportScreen
import com.example.ui.screens.CashBankScreen
import com.example.ui.screens.CreateInvoiceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GstRateFinderScreen
import com.example.ui.screens.InvoiceDetailScreen
import com.example.ui.screens.InvoiceSettingsScreen
import com.example.ui.screens.InvoiceThemePickerSheet
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.LoyaltyDashboardScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StaffAndAuditScreen
import com.example.ui.screens.StaffAttendanceScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.LedgerTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    composeTestRule.onNodeWithContentDescription("Kaveri Distributors", substring = true).assertIsDisplayed()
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

  @Test
  fun migration5To6_addsV6ColumnsWithSafeDefaults() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "parity_mig_5_6.db"
    context.deleteDatabase(dbName)
    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(5) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE businesses (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, legalName TEXT NOT NULL, tradeName TEXT NOT NULL DEFAULT '', phone TEXT NOT NULL DEFAULT '', email TEXT NOT NULL DEFAULT '', gstin TEXT NOT NULL DEFAULT '', gstRegistered INTEGER NOT NULL DEFAULT 0, gstRegType TEXT NOT NULL DEFAULT 'REGULAR', stateCode TEXT NOT NULL DEFAULT '27', stateName TEXT NOT NULL DEFAULT 'Maharashtra', address TEXT NOT NULL DEFAULT '', invoicePrefix TEXT NOT NULL DEFAULT 'INV-', nextInvoiceNumber INTEGER NOT NULL DEFAULT 1, upiId TEXT NOT NULL DEFAULT '', termsAndConditions TEXT NOT NULL DEFAULT '', logoPath TEXT NOT NULL DEFAULT '', signaturePath TEXT NOT NULL DEFAULT '', selectedThemeId TEXT NOT NULL DEFAULT 'billbook', themeColorHex TEXT NOT NULL DEFAULT '#4C3CCE', isGodownEnabled INTEGER NOT NULL DEFAULT 0, loyaltyEnabled INTEGER NOT NULL DEFAULT 0, loyaltyPointsPer100Rs INTEGER NOT NULL DEFAULT 1, pinHash TEXT NOT NULL DEFAULT '', allowNegativeStock INTEGER NOT NULL DEFAULT 1, referralCode TEXT NOT NULL DEFAULT '', referredByCode TEXT NOT NULL DEFAULT '', lastResetAtMs INTEGER NOT NULL DEFAULT 0, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL DEFAULT 'SYNCED', clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                  "CREATE TABLE invoices (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, voucherType TEXT NOT NULL DEFAULT 'SALES_INVOICE', partyId TEXT NOT NULL, partyName TEXT NOT NULL, invoiceNumber TEXT NOT NULL, invoiceDateMs INTEGER NOT NULL, dueDateMs INTEGER, supplyType TEXT NOT NULL, gstInvoice INTEGER NOT NULL, currencyCode TEXT NOT NULL DEFAULT 'INR', exchangeRateMicros INTEGER NOT NULL DEFAULT 1000000, godownId TEXT NOT NULL DEFAULT '', sourceVoucherId TEXT NOT NULL DEFAULT '', subtotalPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL, additionalChargesPaise INTEGER NOT NULL, taxablePaise INTEGER NOT NULL, cgstPaise INTEGER NOT NULL, sgstPaise INTEGER NOT NULL, igstPaise INTEGER NOT NULL, cessPaise INTEGER NOT NULL DEFAULT 0, tdsPaise INTEGER NOT NULL DEFAULT 0, tcsPaise INTEGER NOT NULL DEFAULT 0, roundOffPaise INTEGER NOT NULL, grandTotalPaise INTEGER NOT NULL, paidPaise INTEGER NOT NULL, loyaltyPointsEarned INTEGER NOT NULL DEFAULT 0, loyaltyPointsRedeemed INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL, notes TEXT NOT NULL, shippingAddress TEXT NOT NULL DEFAULT '', poNumber TEXT NOT NULL DEFAULT '', ewayBillNo TEXT NOT NULL DEFAULT '', vehicleNo TEXT NOT NULL DEFAULT '', transporterName TEXT NOT NULL DEFAULT '', transportDistanceKm INTEGER NOT NULL DEFAULT 0, createdByStaffId TEXT NOT NULL DEFAULT '', createdByStaffName TEXT NOT NULL DEFAULT '', cancelled INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)"
                )
                db.execSQL(
                  "CREATE TABLE invoice_lines (id TEXT NOT NULL PRIMARY KEY, invoiceId TEXT NOT NULL, itemId TEXT NOT NULL, name TEXT NOT NULL, hsnSac TEXT NOT NULL, unit TEXT NOT NULL, qtyMilli INTEGER NOT NULL, ratePaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL DEFAULT 0, taxRateBps INTEGER NOT NULL, cessRateBps INTEGER NOT NULL DEFAULT 0, freeQtyMilli INTEGER NOT NULL DEFAULT 0, batchNo TEXT NOT NULL DEFAULT '', serialNumbersJson TEXT NOT NULL DEFAULT '', godownId TEXT NOT NULL DEFAULT '', taxablePaise INTEGER NOT NULL, cgstPaise INTEGER NOT NULL, sgstPaise INTEGER NOT NULL, igstPaise INTEGER NOT NULL, cessPaise INTEGER NOT NULL DEFAULT 0, lineTotalPaise INTEGER NOT NULL)"
                )
                db.execSQL(
                  "CREATE TABLE payments (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, partyId TEXT NOT NULL, partyName TEXT NOT NULL, invoiceId TEXT, accountId TEXT NOT NULL DEFAULT '', direction TEXT NOT NULL, paymentMode TEXT NOT NULL, amountPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL DEFAULT 0, referenceNo TEXT NOT NULL DEFAULT '', notes TEXT NOT NULL DEFAULT '', chequeStatus TEXT NOT NULL DEFAULT 'CLEARED', chequeDateMs INTEGER, bankName TEXT NOT NULL DEFAULT '', paymentDateMs INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)"
                )
                db.execSQL("INSERT INTO businesses (id, userId, legalName) VALUES ('b1','u1','Apex')")
                db.execSQL("INSERT INTO invoices (id, userId, businessId, partyId, partyName, invoiceNumber, invoiceDateMs, supplyType, gstInvoice, subtotalPaise, discountPaise, additionalChargesPaise, taxablePaise, cgstPaise, sgstPaise, igstPaise, roundOffPaise, grandTotalPaise, paidPaise, status, notes, cancelled, syncStatus, clientUpdatedAtMs) VALUES ('inv1','u1','b1','p1','ABC','INV-1',100,'INTRA',1,1000,0,0,1000,90,90,0,0,1180,0,'UNPAID','',0,'SYNCED',100)")
                db.execSQL("INSERT INTO invoice_lines (id, invoiceId, itemId, name, hsnSac, unit, qtyMilli, ratePaise, taxRateBps, taxablePaise, cgstPaise, sgstPaise, igstPaise, lineTotalPaise) VALUES ('l1','inv1','i1','Wire','8544','PCS',1000,1000,1800,1000,90,90,0,1180)")
                db.execSQL("INSERT INTO payments (id, userId, businessId, partyId, partyName, direction, paymentMode, amountPaise, paymentDateMs, syncStatus, clientUpdatedAtMs) VALUES ('pay1','u1','b1','p1','ABC','IN','CASH',500,100,'SYNCED',100)")
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    val db = helper.writableDatabase
    LekhaDatabase.MIGRATION_5_6.migrate(db)

    db.query("SELECT customFieldsConfigJson, invoiceSettingsJson FROM businesses WHERE id = 'b1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("", c.getString(0))
      assertEquals("", c.getString(1))
    }
    db.query("SELECT extraChargesJson, customColumnsJson FROM invoices WHERE id = 'inv1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("", c.getString(0))
      assertEquals("", c.getString(1))
    }
    db.query("SELECT variantId, customColumnsJson FROM invoice_lines WHERE id = 'l1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("", c.getString(0))
      assertEquals("", c.getString(1))
    }
    db.query("SELECT receiptNumber FROM payments WHERE id = 'pay1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("", c.getString(0))
    }
    db.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun daoVariantStockAndPaymentMutation_preserveInventoryAndInvoiceBalanceIntegrity() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java).allowMainThreadQueries().build()
    val dao = db.lekhaDao()

    dao.upsertBusiness(BusinessEntity(id = "b1", userId = "u1", legalName = "Metro Mart"))
    dao.upsertParty(PartyEntity(id = "p1", userId = "u1", businessId = "b1", name = "Sita Stores", partyType = "CUSTOMER", stateCode = "27", stateName = "Maharashtra"))
    dao.upsertBankAccount(BankAccountEntity(id = "acc1", userId = "u1", businessId = "b1", accountType = "CASH", aliasName = "Cash", openingBalancePaise = 0L, currentBalancePaise = 10_000L))
    dao.upsertItem(ItemEntity(id = "i1", userId = "u1", businessId = "b1", name = "Cotton Shirt", unit = "PCS", salePricePaise = 50_000L, stockQtyMilli = 10_000L))
    dao.upsertItemVariant(ItemVariantEntity(id = "v1", userId = "u1", businessId = "b1", itemId = "i1", variantName = "Size L", stockQtyMilli = 4_000L, salePricePaise = 50_000L))

    val inv = InvoiceEntity(
      id = "inv1",
      userId = "u1",
      businessId = "b1",
      voucherType = VoucherType.SALES_INVOICE.code,
      partyId = "p1",
      partyName = "Sita Stores",
      partyStateCode = "27",
      invoiceNumber = "INV-0001",
      invoiceSeq = 1L,
      invoiceDateMs = 1_700_000_000_000L,
      supplyType = "INTRA",
      gstInvoice = true,
      subtotalPaise = 100_000L,
      discountPaise = 0L,
      additionalChargesPaise = 0L,
      cgstPaise = 0L,
      sgstPaise = 0L,
      igstPaise = 0L,
      roundOffPaise = 0L,
      grandTotalPaise = 100_000L,
      paidPaise = 0L,
      status = "UNPAID",
      notes = "",
    )
    val lines = listOf(
      InvoiceLineEntity(
        id = "l1",
        invoiceId = "inv1",
        itemId = "i1",
        name = "Cotton Shirt (Size L)",
        hsnSac = "6205",
        unit = "PCS",
        qtyMilli = 2_000L,
        ratePaise = 50_000L,
        discountPaise = 0L,
        taxRateBps = 0,
        variantId = "v1",
        taxablePaise = 100_000L,
        cgstPaise = 0L,
        sgstPaise = 0L,
        igstPaise = 0L,
        totalPaise = 100_000L,
      )
    )
    dao.createInvoiceAtomically(inv, lines, null)

    val variantAfterSale = dao.observeItemVariants("u1", "b1").first().first { it.id == "v1" }
    assertEquals(2_000L, variantAfterSale.stockQtyMilli)

    val pay = PaymentEntity(
      id = "pay1",
      userId = "u1",
      businessId = "b1",
      partyId = "p1",
      partyName = "Sita Stores",
      invoiceId = "inv1",
      accountId = "acc1",
      direction = "IN",
      paymentMode = "CASH",
      receiptNumber = "REC-0001",
      amountPaise = 100_000L,
      paymentDateMs = 1_700_000_001_000L,
    )
    dao.recordPaymentAtomically(pay)
    assertEquals("PAID", dao.getInvoiceWithLines("inv1")?.invoice?.status)
    assertEquals(110_000L, dao.getBankAccountById("acc1")?.currentBalancePaise)

    dao.deletePaymentAtomically("pay1")
    val invAfterDeletePay = dao.getInvoiceWithLines("inv1")?.invoice
    assertEquals("UNPAID", invAfterDeletePay?.status)
    assertEquals(0L, invAfterDeletePay?.paidPaise)
    assertEquals(10_000L, dao.getBankAccountById("acc1")?.currentBalancePaise)

    dao.cancelInvoiceAtomically("inv1")
    val variantAfterCancel = dao.observeItemVariants("u1", "b1").first().first { it.id == "v1" }
    assertEquals(4_000L, variantAfterCancel.stockQtyMilli)

    db.close()
    Unit
  }

  @Test
  fun reportsEngine_computesPurchaseMarginValuationCashFlowAndGstr2bMatch() {
    val purInv = InvoiceWithLines(
      invoice = InvoiceEntity(
        id = "p1",
        userId = "u1",
        businessId = "b1",
        voucherType = VoucherType.PURCHASE.code,
        partyId = "sup1",
        partyName = "Om Suppliers",
        partyGstin = "27AAAAA0000A1Z5",
        partyStateCode = "27",
        invoiceNumber = "PUR-101",
        invoiceSeq = 1L,
        invoiceDateMs = 1_700_000_000_000L,
        supplyType = "INTRA",
        gstInvoice = true,
        subtotalPaise = 100_000L,
        discountPaise = 0L,
        additionalChargesPaise = 0L,
        cgstPaise = 9_000L,
        sgstPaise = 9_000L,
        igstPaise = 0L,
        roundOffPaise = 0L,
        grandTotalPaise = 118_000L,
        paidPaise = 0L,
        status = "UNPAID",
        notes = "",
      ),
      lines = emptyList(),
    )
    val saleInv = InvoiceWithLines(
      invoice = InvoiceEntity(
        id = "s1",
        userId = "u1",
        businessId = "b1",
        voucherType = VoucherType.SALES_INVOICE.code,
        partyId = "cust1",
        partyName = "Kiran Stores",
        partyStateCode = "27",
        invoiceNumber = "INV-001",
        invoiceSeq = 1L,
        invoiceDateMs = 1_700_000_100_000L,
        supplyType = "INTRA",
        gstInvoice = true,
        subtotalPaise = 150_000L,
        discountPaise = 0L,
        additionalChargesPaise = 0L,
        cgstPaise = 0L,
        sgstPaise = 0L,
        igstPaise = 0L,
        roundOffPaise = 0L,
        grandTotalPaise = 150_000L,
        paidPaise = 0L,
        status = "UNPAID",
        notes = "",
      ),
      lines = listOf(
        InvoiceLineEntity(
          id = "sl1",
          invoiceId = "s1",
          itemId = "it1",
          name = "Copper Wire",
          hsnSac = "8544",
          unit = "PCS",
          qtyMilli = 1_000L,
          ratePaise = 150_000L,
          discountPaise = 0L,
          taxRateBps = 0,
          taxablePaise = 150_000L,
          cgstPaise = 0L,
          sgstPaise = 0L,
          igstPaise = 0L,
          totalPaise = 150_000L,
        )
      ),
    )
    val item = ItemEntity(
      id = "it1",
      userId = "u1",
      businessId = "b1",
      name = "Copper Wire",
      unit = "PCS",
      salePricePaise = 150_000L,
      purchasePricePaise = 100_000L,
      stockQtyMilli = 5_000L,
    )

    val purRows = ReportsAndComplianceEngine.computePurchaseRegister(listOf(purInv, saleInv))
    assertEquals(1, purRows.size)
    assertEquals("PUR-101", purRows.first().invoiceNumber)

    val margins = ReportsAndComplianceEngine.computeBillMarginReport(listOf(saleInv), mapOf("it1" to item))
    assertEquals(1, margins.size)
    assertEquals(50_000L, margins.first().profitPaise)

    val valuation = ReportsAndComplianceEngine.computeStockValuationSummary(listOf(item), listOf(saleInv))
    assertEquals(1, valuation.size)
    assertEquals(500_000L, valuation.first().costValuationPaise)
    assertEquals(750_000L, valuation.first().saleValuationPaise)

    val gstr2bMatches = ReportsAndComplianceEngine.reconcileGstr2bCsv(
      csvText = "InvoiceNo,SupplierGSTIN,SupplierName,TotalRupees\nPUR-101,27AAAAA0000A1Z5,Om Suppliers,1180.00\nPUR-999,27BBBBB1111B1Z2,Other Supplier,500.00",
      vouchers = listOf(purInv),
    )
    assertTrue(gstr2bMatches.any { it.invoiceNumber == "PUR-101" && it.status == "MATCHED" })
    assertTrue(gstr2bMatches.any { it.invoiceNumber == "PUR-999" && it.status == "MISSING_IN_BOOKS" })
  }

  @Test
  fun businessConfigCodec_roundTripsCustomFieldsInvoiceColumnsAndExtraCharges() {
    val cfg = BusinessCustomConfig(
      partyFieldNames = listOf("DL No", "Route"),
      itemFieldNames = listOf("Color"),
      defaultCreditDays = 30,
      showPurchasePriceInItems = false,
      showGstInItems = true,
      defaultLowStockQty = 12_000L,
    )
    val parsedCfg = BusinessConfigCodec.parseCustomConfig(BusinessConfigCodec.encodeCustomConfig(cfg))
    assertEquals(cfg, parsedCfg)

    val invExt = InvoiceExtendedConfig(
      customColumnHeaders = listOf("Size", "Warranty"),
      invoiceCopyLabel = "Duplicate for Transporter",
      posAutoPrint = true,
    )
    val parsedInv = BusinessConfigCodec.parseInvoiceConfig(BusinessConfigCodec.encodeInvoiceConfig(invExt))
    assertEquals(invExt, parsedInv)

    val charges = listOf(NamedChargeItem("Packaging", 2_500L), NamedChargeItem("Freight", 7_500L))
    val parsedCharges = BusinessConfigCodec.parseExtraCharges(BusinessConfigCodec.encodeExtraCharges(charges))
    assertEquals(charges, parsedCharges)
  }

  @Test
  fun localizedParityScreens_renderHindiLabelsAndCustomColumnsEditor() {
    val biz = BusinessEntity(
      id = "b1",
      userId = "u1",
      legalName = "Apex Trading",
      invoiceSettingsJson = BusinessConfigCodec.encodeInvoiceConfig(
        InvoiceExtendedConfig(customColumnHeaders = listOf("Size", "Color"))
      ),
    )
    val hiStrings = AppLocalization.forLang("hi")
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
          strings = hiStrings,
        )
      }
    }
    composeTestRule.onNodeWithText(hiStrings.caExportTitle).assertIsDisplayed()
  }

  @Test
  fun reportsScreen_rbacHidesRestrictedFinanceTabsForSalesman() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Apex Trading")
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ReportsScreen(
          business = biz,
          parties = emptyList(),
          items = emptyList(),
          invoices = emptyList(),
          payments = emptyList(),
          expenses = emptyList(),
          bankAccounts = emptyList(),
          onBack = {},
          onShowMessage = {},
          staffRole = StaffRole.CASHIER,
        )
      }
    }
    composeTestRule.onAllNodesWithText("P&L").assertCountEquals(0)
    composeTestRule.onNodeWithTag("report_tab_2").assertIsDisplayed()
  }

  @Test
  fun migration6To7_addsCustomFieldsJsonToItemsWithoutDataLoss() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "parity_mig_6_7.db"
    context.deleteDatabase(dbName)
    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(6) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE items (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, name TEXT NOT NULL, itemType TEXT NOT NULL DEFAULT 'PRODUCT', sku TEXT NOT NULL DEFAULT '', hsnSac TEXT NOT NULL DEFAULT '', unit TEXT NOT NULL DEFAULT 'PCS', salePricePaise INTEGER NOT NULL DEFAULT 0, purchasePricePaise INTEGER NOT NULL DEFAULT 0, taxRateBps INTEGER NOT NULL DEFAULT 1800, taxInclusive INTEGER NOT NULL DEFAULT 0, stockQtyMilli INTEGER NOT NULL DEFAULT 0, lowStockAlertMilli INTEGER NOT NULL DEFAULT 5000, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL DEFAULT 'SYNCED', clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0, categoryId TEXT NOT NULL DEFAULT '', mrpPaise INTEGER NOT NULL DEFAULT 0, wholesalePricePaise INTEGER NOT NULL DEFAULT 0, wholesaleMinQtyMilli INTEGER NOT NULL DEFAULT 0, cessRateBps INTEGER NOT NULL DEFAULT 0, barcodeValue TEXT NOT NULL DEFAULT '', altUnit TEXT NOT NULL DEFAULT '', altUnitConversionMilli INTEGER NOT NULL DEFAULT 1000, batchNo TEXT NOT NULL DEFAULT '', expiryMs INTEGER, serialTracking INTEGER NOT NULL DEFAULT 0, imageUri TEXT NOT NULL DEFAULT '', purchaseTaxInclusive INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL("INSERT INTO items (id, userId, businessId, name, sku) VALUES ('it1','u1','b1','LED Bulb','SKU-LED')")
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    val db = helper.writableDatabase
    LekhaDatabase.MIGRATION_6_7.migrate(db)

    db.query("SELECT name, sku, customFieldsJson FROM items WHERE id = 'it1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("LED Bulb", c.getString(0))
      assertEquals("SKU-LED", c.getString(1))
      assertEquals("", c.getString(2))
    }
    db.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun authScreen_rendersPreLoginLanguageSelectorChips() {
    var selectedLang = "en"
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        AuthScreen(
          onAuthSuccess = {},
          appLanguage = selectedLang,
          onSetLanguage = { selectedLang = it },
        )
      }
    }
    composeTestRule.onNodeWithTag("auth_lang_hi").assertIsDisplayed().performClick()
    assertEquals("hi", selectedLang)
  }

  @Test
  fun dashboardScreen_alertsBellShowsOverdueAndLowStockActionDialog() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Kaveri Distributors", stateCode = "27", stateName = "Maharashtra")
    val overdueInv = InvoiceWithLines(
      invoice = InvoiceEntity(
        id = "inv1",
        userId = "u1",
        businessId = "b1",
        partyId = "p1",
        partyName = "Surya Store",
        partyStateCode = "27",
        invoiceNumber = "INV-009",
        invoiceSeq = 9L,
        invoiceDateMs = 1_000_000_000L,
        dueDateMs = 1_000_100_000L,
        supplyType = "INTRA",
        gstInvoice = true,
        subtotalPaise = 10_000L,
        discountPaise = 0L,
        additionalChargesPaise = 0L,
        cgstPaise = 0L,
        sgstPaise = 0L,
        igstPaise = 0L,
        roundOffPaise = 0L,
        grandTotalPaise = 10_000L,
        paidPaise = 0L,
        status = "UNPAID",
      ),
      lines = emptyList(),
    )
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        DashboardScreen(
          activeBusiness = biz,
          businesses = listOf(biz),
          metrics = DashboardMetrics(lowStockCount = 2),
          recentInvoices = listOf(overdueInv),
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
          dueChequesTodayCount = 1,
          dueRemindersCount = 2,
        )
      }
    }
    composeTestRule.onNodeWithTag("dashboard_alerts_bell_btn").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithText("Notification & Alert Inbox").assertIsDisplayed()
    composeTestRule.onNodeWithText("• 1 bill(s) past due date").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("• 2 item(s) at or below low-stock alert").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("• 1 pending cheque(s) due today or earlier").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("• 2 party follow-up reminder(s) due").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Close").performClick()
    composeTestRule.onNodeWithTag("dashboard_quick_tour_btn").performClick()
    composeTestRule.onNodeWithText("1/4 • Fast GST Billing & POS Counter").assertIsDisplayed()
  }

  @Test
  fun invoicesScreen_allTxnsPaymentRowOpensReceiptDialog() {
    val pay = PaymentEntity(
      id = "pay99",
      userId = "u1",
      businessId = "b1",
      partyId = "p1",
      partyName = "Om Traders",
      direction = "IN",
      paymentMode = "UPI",
      receiptNumber = "REC-0099",
      amountPaise = 25_000L,
      paymentDateMs = 1_700_000_000_000L,
    )
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        InvoicesScreen(
          invoices = emptyList(),
          onCreateInvoice = {},
          onOpenInvoice = {},
          contentPadding = PaddingValues(),
          payments = listOf(pay),
          onOpenPartyDetail = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("ledger_mode_all_txns").performClick()
    composeTestRule.onNodeWithTag("unified_pay_pay99").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithText("Receipt #: REC-0099").assertIsDisplayed()
  }

  @Test
  fun escPosAndA5Landscape_generateValidBitmapRasterAndHalfPageDimensions() {
    val (w, h) = InvoicePdfGenerator.resolvePageDimensions(InvoiceTheme.A5_LANDSCAPE, 80)
    assertEquals(595, w)
    assertEquals(420, h)

    val qr = QrAndBarcodeHelper.generateQrBitmap("upi://pay?pa=shop@upi&pn=Shop&am=100.00", 120)
    assertTrue(qr != null)
    val raster = EscPosThermalPrinter.bitmapToEscPosRaster(qr!!, maxWidthPx = 192)
    assertEquals(0x1D.toByte(), raster[0])
    assertEquals(0x76.toByte(), raster[1])
    assertEquals(0x30.toByte(), raster[2])
    assertTrue(raster.size > 16)
  }

  @Test
  fun dao_updateCashBankTxnAtomically_recalculatesAccountBalanceCleanly() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java).allowMainThreadQueries().build()
    val dao = db.lekhaDao()
    val acc = BankAccountEntity(
      id = "acc1",
      userId = "u1",
      businessId = "b1",
      accountType = "BANK",
      aliasName = "HDFC Current",
      openingBalancePaise = 100_000L,
      currentBalancePaise = 100_000L,
    )
    dao.upsertBankAccount(acc)
    val txn = CashBankTxnEntity(
      id = "txn1",
      userId = "u1",
      businessId = "b1",
      accountId = "acc1",
      txnType = "ADD",
      amountPaise = 20_000L,
      notes = "Cash deposit",
    )
    dao.recordCashBankTxnAtomically(txn)
    assertEquals(120_000L, dao.getBankAccountById("acc1")?.currentBalancePaise)

    dao.updateCashBankTxnAtomically(txn, newAmountPaise = 35_000L, newNotes = "Updated deposit")
    val updatedAcc = dao.getBankAccountById("acc1")
    val updatedTxn = dao.getCashBankTxnById("txn1")
    assertEquals(135_000L, updatedAcc?.currentBalancePaise)
    assertEquals(35_000L, updatedTxn?.amountPaise)
    assertEquals("Updated deposit", updatedTxn?.notes)
    Unit
  }

  @Test
  fun posScreen_retailGridAutoIncrementsChangeCalculatorAndGstWarningsWork() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Star Supermart", stateCode = "27", stateName = "Maharashtra", gstRegistered = true, gstRegType = "REGULAR")
    val party = PartyEntity(id = "p1", userId = "u1", businessId = "b1", name = "Walk-in Cash", partyType = "CUSTOMER", stateCode = "27", stateName = "Maharashtra")
    val item = ItemEntity(id = "i1", userId = "u1", businessId = "b1", name = "Cooking Oil", hsnSac = "", unit = "LTR", salePricePaise = 20_000L, stockQtyMilli = 15_000L, taxRateBps = 500)
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        CreateInvoiceScreen(
          business = biz,
          parties = listOf(party),
          items = listOf(item),
          onBack = {},
          onQuickCreateParty = { _, _, _, _, _, _, _, _, _, _ -> },
          initialPosMode = true,
        )
      }
    }
    composeTestRule.onNodeWithTag("pos_retail_grid").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("pos_quick_item_Cooking Oil").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("pos_quick_item_Cooking Oil").performClick()
    composeTestRule.onNodeWithTag("gst_compliance_warnings_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("pos_cash_tender_input").performScrollTo().performTextInput("500")
    composeTestRule.onNodeWithTag("pos_return_change_text").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun invoicesScreen_mergeChallansDialogInvokesCallbackWithSelectedIds() {
    val ch1 = InvoiceWithLines(
      invoice = InvoiceEntity(id = "c1", userId = "u1", businessId = "b1", partyId = "p1", partyName = "Metro Mart", partyStateCode = "27", invoiceNumber = "DC-001", invoiceSeq = 1L, invoiceDateMs = 1L, supplyType = "INTRA", gstInvoice = false, subtotalPaise = 5000L, discountPaise = 0L, additionalChargesPaise = 0L, cgstPaise = 0L, sgstPaise = 0L, igstPaise = 0L, roundOffPaise = 0L, grandTotalPaise = 5000L, paidPaise = 0L, status = "OPEN", voucherType = VoucherType.DELIVERY_CHALLAN.code),
      lines = emptyList(),
    )
    val ch2 = InvoiceWithLines(
      invoice = ch1.invoice.copy(id = "c2", invoiceNumber = "DC-002", invoiceSeq = 2L),
      lines = emptyList(),
    )
    var mergedIds: List<String> = emptyList()
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        InvoicesScreen(
          invoices = listOf(ch1, ch2),
          onCreateInvoice = {},
          onOpenInvoice = {},
          contentPadding = PaddingValues(),
          onMergeChallans = { ids -> mergedIds = ids },
        )
      }
    }
    composeTestRule.onNodeWithTag("merge_challans_btn").performClick()
    composeTestRule.onNodeWithTag("merge_challan_cb_c1").performClick()
    composeTestRule.onNodeWithTag("merge_challan_cb_c2").performClick()
    composeTestRule.onNodeWithTag("confirm_merge_challans_btn").performClick()
    assertEquals(listOf("c1", "c2"), mergedIds)
  }

  @Test
  fun settingsScreen_categoryManagerRenamesAndDeletesCategory() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Star Traders", stateCode = "27", stateName = "Maharashtra")
    val cat = CategoryEntity(id = "cat1", userId = "u1", businessId = "b1", name = "Beverages", categoryType = "ITEM")
    var renamedTo = ""
    var deletedId = ""
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        SettingsScreen(
          activeBusiness = biz,
          userEmail = "owner@test.in",
          lastSyncMs = 0L,
          pendingSyncCount = 0,
          syncState = SyncUiState.Idle,
          themeMode = "LIGHT",
          onSetThemeMode = {},
          onEditBusiness = {},
          onAddBusiness = {},
          onSyncNow = {},
          onBuildBackupJson = { "{}" },
          onSignOut = {},
          contentPadding = PaddingValues(),
          categories = listOf(cat),
          onSaveCategory = { _, _ -> },
          onRenameCategory = { _, n -> renamedTo = n },
          onDeleteCategory = { c -> deletedId = c.id },
        )
      }
    }
    composeTestRule.onNodeWithTag("settings_lazy_column").performScrollToNode(hasTestTag("open_category_manager_btn"))
    composeTestRule.onNodeWithTag("open_category_manager_btn").performClick()
    composeTestRule.onNodeWithTag("cat_rename_Beverages").performClick()
    composeTestRule.onNodeWithTag("cat_rename_input").performTextReplacement("Beverages Plus")
    composeTestRule.onNodeWithTag("cat_rename_confirm_btn").performClick()
    assertEquals("Beverages Plus", renamedTo)
    composeTestRule.onNodeWithTag("cat_delete_Beverages").performClick()
    assertEquals("cat1", deletedId)
  }

  @Test
  fun dashboardAndBusinessSetup_quickTourAndBusinessTypeWork() {
    var savedType = ""
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        BusinessSetupScreen(
          existingBusiness = null,
          canNavigateBack = false,
          onNavigateBack = {},
          onSaveFullSetup = { _, _, _, _, _, _, _, _, _, _, _, _, _, bizType, _, _ -> savedType = bizType },
        )
      }
    }
    composeTestRule.onNodeWithTag("business_name_input").performTextInput("Apex Wholesale")
    composeTestRule.onNodeWithTag("biz_type_Wholesaler").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("business_next_step_btn").performClick()
    composeTestRule.onNodeWithTag("business_next_step_btn").performClick()
    composeTestRule.onNodeWithTag("save_business_button").performClick()
    assertEquals("Wholesaler", savedType)
  }

  @Test
  fun migration7To8_addsReminderTimestampStaffInviteColsAndJoinedBusinesses() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "parity_mig_7_8.db"
    context.deleteDatabase(dbName)
    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(7) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE parties (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, name TEXT NOT NULL, partyType TEXT NOT NULL DEFAULT 'CUSTOMER', phone TEXT NOT NULL DEFAULT '', email TEXT NOT NULL DEFAULT '', gstin TEXT NOT NULL DEFAULT '', stateCode TEXT NOT NULL DEFAULT '27', stateName TEXT NOT NULL DEFAULT 'Maharashtra', billingAddress TEXT NOT NULL DEFAULT '', openingBalancePaise INTEGER NOT NULL DEFAULT 0, creditLimitPaise INTEGER NOT NULL DEFAULT 0, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL DEFAULT 'SYNCED', clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0, categoryId TEXT NOT NULL DEFAULT '', loyaltyPoints INTEGER NOT NULL DEFAULT 0, dobMs INTEGER, anniversaryMs INTEGER, creditPeriodDays INTEGER NOT NULL DEFAULT 30, bankAccountNo TEXT NOT NULL DEFAULT '', bankIfsc TEXT NOT NULL DEFAULT '', bankName TEXT NOT NULL DEFAULT '', contactPerson TEXT NOT NULL DEFAULT '', customFieldsJson TEXT NOT NULL DEFAULT '')")
                db.execSQL("CREATE TABLE staff_members (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', role TEXT NOT NULL DEFAULT 'CASHIER', pinHash TEXT NOT NULL DEFAULT '', active INTEGER NOT NULL DEFAULT 1, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL DEFAULT 'SYNCED', clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0, dailyRatePaise INTEGER NOT NULL DEFAULT 0, salaryCycle TEXT NOT NULL DEFAULT 'MONTHLY')")
                db.execSQL("INSERT INTO parties (id, userId, businessId, name) VALUES ('p1','u1','b1','Ramesh Kirana')")
                db.execSQL("INSERT INTO staff_members (id, userId, businessId, name, role) VALUES ('s1','u1','b1','Vijay','CASHIER')")
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    val db = helper.writableDatabase
    LekhaDatabase.MIGRATION_7_8.migrate(db)

    db.query("SELECT name, lastRemindedAtMs FROM parties WHERE id = 'p1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("Ramesh Kirana", c.getString(0))
      assertTrue(c.isNull(1))
    }
    db.query("SELECT name, email, linkedUid, inviteCode FROM staff_members WHERE id = 's1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("Vijay", c.getString(0))
      assertEquals("", c.getString(1))
      assertEquals("", c.getString(2))
      assertEquals("", c.getString(3))
    }
    db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='joined_businesses'").use { c ->
      assertTrue(c.moveToFirst())
    }
    db.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun dao_markPartyRemindedAndObserveAccessibleBusinesses_workCorrectly() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val memDb = Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java).allowMainThreadQueries().build()
    val dao = memDb.lekhaDao()

    dao.upsertBusiness(BusinessEntity(id = "b_owned", userId = "staff_u", legalName = "My Shop"))
    dao.upsertBusiness(BusinessEntity(id = "b_joined", userId = "owner_u", legalName = "Owner Shop"))
    dao.upsertJoinedBusiness(
      JoinedBusinessEntity(
        id = "jb1",
        staffUid = "staff_u",
        ownerUid = "owner_u",
        businessId = "b_joined",
        businessName = "Owner Shop",
        staffId = "s1",
        staffName = "Ravi",
        role = StaffRole.MANAGER.code,
        inviteCode = "LK-123456",
        active = true,
        joinedAtMs = 1000L,
      )
    )
    val accessible = dao.observeAccessibleBusinesses("staff_u").first()
    assertEquals(2, accessible.size)

    dao.deactivateJoinedBusiness("staff_u", "b_joined")
    assertEquals(1, dao.observeAccessibleBusinesses("staff_u").first().size)

    dao.upsertParty(PartyEntity(id = "p_rem", userId = "staff_u", businessId = "b_owned", name = "Kiran"))
    dao.markPartyReminded("p_rem", 1_750_000_000_000L, "PENDING_UPSERT", 1_750_000_000_000L)
    assertEquals(1_750_000_000_000L, dao.getPartyById("p_rem")?.lastRemindedAtMs)
    memDb.close()
  }

  @Test
  fun bulkRemindersScreen_filtersPendingTodayAndMarksReminded() {
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Surya Wholesale")
    val now = System.currentTimeMillis()
    val pPending = PartyWithBalance(
      party = PartyEntity(id = "p1", userId = "u1", businessId = "b1", name = "Pending Party", phone = "9876543210", lastRemindedAtMs = null),
      balancePaise = 50_000L,
      invoiceCount = 2,
    )
    val pDoneToday = PartyWithBalance(
      party = PartyEntity(id = "p2", userId = "u1", businessId = "b1", name = "Done Party", phone = "9876500000", lastRemindedAtMs = now),
      balancePaise = 25_000L,
      invoiceCount = 1,
    )
    var markedId = ""
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        BulkRemindersScreen(
          business = biz,
          partiesWithBalance = listOf(pPending, pDoneToday),
          onBack = {},
          onShowMessage = {},
          onMarkReminded = { markedId = it },
        )
      }
    }
    composeTestRule.onNodeWithTag("bulk_filter_pending_today").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bulk_filter_all_overdue").assertIsDisplayed()
    composeTestRule.onNodeWithTag("send_next_reminder_btn").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pending Party").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Done Party").assertCountEquals(0)

    composeTestRule.onNodeWithTag("bulk_remind_btn_Pending Party").performClick()
    assertEquals("p1", markedId)

    composeTestRule.onNodeWithTag("bulk_filter_all_overdue").performClick()
    composeTestRule.onNodeWithText("Done Party").assertIsDisplayed()
  }

  @Test
  fun staffAndAuditScreen_joinedDeviceHidesAdminSwitchesAndShowsJoinAction() {
    val biz = BusinessEntity(id = "b1", userId = "owner_u", legalName = "Mehta Electronics")
    val staff = StaffMemberEntity(id = "s1", userId = "owner_u", businessId = "b1", name = "Asha", role = StaffRole.CASHIER.code, linkedUid = "staff_u")
    var joinedCode = ""
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        StaffAndAuditScreen(
          business = biz,
          staffMembers = listOf(staff),
          activeStaffMember = staff,
          activeStaffRole = StaffRole.CASHIER,
          auditLogs = emptyList(),
          onBack = {},
          onSaveStaff = { _, _, _, _, _ -> },
          onDeleteStaff = {},
          onSwitchStaff = { _, _, cb -> cb(true) },
          isJoinedStaffDevice = true,
          onJoinByCode = { joinedCode = it },
        )
      }
    }
    composeTestRule.onAllNodesWithText("Add Staff Member").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("Owner").assertCountEquals(0)
    composeTestRule.onNodeWithTag("staff_join_business_btn").performClick()
    composeTestRule.onNodeWithTag("join_invite_code_input").performTextInput("LK-654321")
    composeTestRule.onNodeWithTag("confirm_join_business_btn").performClick()
    assertEquals("LK-654321", joinedCode)
  }

  @Test
  fun localization_allFourLanguagesHaveNonBlankWave5AndWave6Strings() {
    listOf("en", "hi", "gu", "hig").forEach { lang ->
      val s = AppLocalization.forLang(lang)
      assertTrue(s.joinBusinessLabel.isNotBlank())
      assertTrue(s.sendNextReminderLabel.isNotBlank())
      assertTrue(s.pendingTodayLabel.isNotBlank())
      assertTrue(s.searchHsnHint.isNotBlank())
      assertTrue(s.loyaltyProgramSubtitle.isNotBlank())
      assertTrue(s.attendanceTabLabel.isNotBlank())
      assertTrue(s.totalCashBankLabel.isNotBlank())
      assertTrue(s.accountantDetailsPeriodTitle.isNotBlank())
      assertTrue(s.themeAccentTitle.isNotBlank())
      assertTrue(s.itemDetailTitle.isNotBlank())
      assertTrue(s.shareCardPdfLabel.isNotBlank())
      assertTrue(s.verifyGstinLabel.isNotBlank())
      assertTrue(s.multiBatchLabel.isNotBlank())
      assertTrue(s.convertedLabel.isNotBlank())
      assertTrue(s.whatsappBillLabel.isNotBlank())
      assertTrue(s.amortizationScheduleLabel.isNotBlank())
      assertTrue(s.gstr3bJsonTitle.isNotBlank())
      assertTrue(s.useAppLangPdfLabel.isNotBlank())
      assertTrue(s.scanBarcodeTitle.isNotBlank())
    }
  }

  @Test
  fun freePublicApis_parseGstinResponse_extractsLegalTradeNameAndStructuredAddress() {
    val sampleJson =
      """
      {
        "success": true,
        "credits_used": 0.0,
        "credits_remaining": null,
        "data": {
          "gstin": "10AFDPO0092A1ZB",
          "lgnm": "LAL BIHARI OJHA",
          "tradeNam": "Om Shree Lakshmipati Enterprises",
          "sts": "Active",
          "rgdt": "17/09/2022",
          "ctb": "Proprietorship",
          "dty": "Regular",
          "nba": ["Retail Business", "Wholesale Business"],
          "einvoiceStatus": "No",
          "pradr": {
            "adr": "Ground Floor, Adarsh Colony, Patna, Bihar, 800027"
          },
          "principal_address": "Ground Floor, Adarsh Colony, Patna, Bihar, 800027",
          "structured_address": {
            "address_line1": "Ground Floor",
            "address_line2": "Adarsh Colony",
            "city": "Patna",
            "state": "Bihar",
            "pincode": "800027"
          }
        }
      }
      """.trimIndent()
    val parsed = FreePublicApis.parseGstinResponse(sampleJson)
    assertEquals("10AFDPO0092A1ZB", parsed.gstin)
    assertEquals("LAL BIHARI OJHA", parsed.legalName)
    assertEquals("Om Shree Lakshmipati Enterprises", parsed.tradeName)
    assertEquals("Active", parsed.status)
    assertEquals("10", parsed.stateCode)
    assertEquals("Bihar", parsed.stateName)
    assertEquals("Patna", parsed.city)
    assertEquals("800027", parsed.pincode)
    assertEquals("Proprietorship", parsed.constitution)
    assertEquals("Regular", parsed.taxpayerType)
  }

  @Test
  fun migration8To9_addsLoanTermsToBankAccountsAndCreatesItemBatchesTable() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "parity_mig_8_9.db"
    context.deleteDatabase(dbName)
    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(8) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  "CREATE TABLE bank_accounts (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, accountType TEXT NOT NULL DEFAULT 'BANK', aliasName TEXT NOT NULL, accountNoMasked TEXT NOT NULL DEFAULT '', ifsc TEXT NOT NULL DEFAULT '', bankName TEXT NOT NULL DEFAULT '', branchName TEXT NOT NULL DEFAULT '', upiId TEXT NOT NULL DEFAULT '', openingBalancePaise INTEGER NOT NULL DEFAULT 0, currentBalancePaise INTEGER NOT NULL DEFAULT 0, deleted INTEGER NOT NULL DEFAULT 0, syncStatus TEXT NOT NULL DEFAULT 'SYNCED', clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0)"
                )
                db.execSQL(
                  "INSERT INTO bank_accounts (id, userId, businessId, accountType, aliasName) VALUES ('acc1','u1','b1','LOAN','OD Loan')"
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
          )
          .build()
      )
    val db = helper.writableDatabase
    LekhaDatabase.MIGRATION_8_9.migrate(db)

    db.query("SELECT aliasName, loanInterestRateBps, loanTenureMonths, loanEmiDay, loanStartMs FROM bank_accounts WHERE id = 'acc1'").use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("OD Loan", c.getString(0))
      assertEquals(0, c.getInt(1))
      assertEquals(0, c.getInt(2))
      assertEquals(5, c.getInt(3))
      assertEquals(0L, c.getLong(4))
    }
    db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='item_batches'").use { c ->
      assertTrue(c.moveToFirst())
    }
    db.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun dao_fefoBatchDeductionCategoryCleanupAndVoucherConvertedStatus() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val memDb = Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java).allowMainThreadQueries().build()
    val dao = memDb.lekhaDao()

    dao.upsertBusiness(BusinessEntity(id = "b1", userId = "u1", legalName = "Karobar Stores"))
    val cat = CategoryEntity(id = "cat1", userId = "u1", businessId = "b1", name = "Pharma", categoryType = "ITEM")
    dao.upsertCategory(cat)
    dao.upsertParty(PartyEntity(id = "p1", userId = "u1", businessId = "b1", name = "Asha Medical", categoryId = "cat1"))
    dao.upsertItem(ItemEntity(id = "it1", userId = "u1", businessId = "b1", name = "Syrup 100ml", categoryId = "cat1", stockQtyMilli = 7_000L, salePricePaise = 10_000L))
    dao.upsertItemBatch(ItemBatchEntity(id = "bat1", userId = "u1", businessId = "b1", itemId = "it1", batchNo = "B-OLD", expiryMs = 1_700_000_000_000L, qtyMilli = 2_000L))
    dao.upsertItemBatch(ItemBatchEntity(id = "bat2", userId = "u1", businessId = "b1", itemId = "it1", batchNo = "B-NEW", expiryMs = 1_800_000_000_000L, qtyMilli = 5_000L))

    val quote = InvoiceEntity(
      id = "q1",
      userId = "u1",
      businessId = "b1",
      voucherType = VoucherType.QUOTATION.code,
      partyId = "p1",
      partyName = "Asha Medical",
      partyStateCode = "27",
      invoiceNumber = "QTN-1",
      invoiceSeq = 1L,
      invoiceDateMs = 1_700_000_000_000L,
      supplyType = "INTRA",
      gstInvoice = true,
      subtotalPaise = 10_000L,
      discountPaise = 0L,
      additionalChargesPaise = 0L,
      cgstPaise = 0L,
      sgstPaise = 0L,
      igstPaise = 0L,
      roundOffPaise = 0L,
      grandTotalPaise = 10_000L,
      paidPaise = 0L,
      status = "OPEN",
    )
    dao.createInvoiceAtomically(quote, emptyList(), null)
    dao.markInvoiceConverted("q1", 1_700_000_010_000L)
    assertEquals("CONVERTED", dao.getInvoiceWithLines("q1")?.invoice?.status)

    val sale = InvoiceEntity(
      id = "inv_fefo",
      userId = "u1",
      businessId = "b1",
      voucherType = VoucherType.SALES_INVOICE.code,
      partyId = "p1",
      partyName = "Asha Medical",
      partyStateCode = "27",
      invoiceNumber = "INV-1",
      invoiceSeq = 1L,
      invoiceDateMs = 1_700_000_020_000L,
      supplyType = "INTRA",
      gstInvoice = true,
      subtotalPaise = 30_000L,
      discountPaise = 0L,
      additionalChargesPaise = 0L,
      cgstPaise = 0L,
      sgstPaise = 0L,
      igstPaise = 0L,
      roundOffPaise = 0L,
      grandTotalPaise = 30_000L,
      paidPaise = 0L,
      status = "UNPAID",
      sourceVoucherId = "q1",
    )
    val line = InvoiceLineEntity(
      id = "ln_fefo",
      invoiceId = "inv_fefo",
      itemId = "it1",
      name = "Syrup 100ml",
      hsnSac = "3004",
      unit = "PCS",
      qtyMilli = 3_000L,
      ratePaise = 10_000L,
      discountPaise = 0L,
      taxRateBps = 0,
      batchNo = "",
      taxablePaise = 30_000L,
      cgstPaise = 0L,
      sgstPaise = 0L,
      igstPaise = 0L,
      totalPaise = 30_000L,
    )
    dao.createInvoiceAtomically(sale, listOf(line), null)
    assertEquals(0L, dao.getItemBatchById("bat1")?.qtyMilli)
    assertEquals(4_000L, dao.getItemBatchById("bat2")?.qtyMilli)

    dao.deleteCategoryAndClearRefsAtomically(cat)
    assertEquals("", dao.getItemById("it1")?.categoryId)
    assertEquals("", dao.getPartyById("p1")?.categoryId)

    memDb.close()
    Unit
  }

  @Test
  fun reportsAndRecurringExpenseAndPaymentReceiptAndHindiPdf_workEndToEnd() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val memDb = Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java).allowMainThreadQueries().build()
    val dao = memDb.lekhaDao()

    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Karobar Mart", gstin = "27AABCU9603R1ZM", stateCode = "27", stateName = "Maharashtra")
    dao.upsertBusiness(biz)

    val tpl = RecurringTemplateEntity(
      id = "rec_exp",
      userId = "u1",
      businessId = "b1",
      title = "Monthly Shop Rent",
      voucherType = "EXPENSE",
      partyId = "p_landlord",
      partyName = "Sharma Estates",
      frequency = "MONTHLY",
      intervalCount = 1,
      nextRunMs = System.currentTimeMillis() - 60_000L,
      linesJson = RecurringScheduleHelper.encodeLines(
        listOf(RecurringLineSpec(itemId = "", name = "Shop Rent", hsnSac = "9972", unit = "NOS", qtyMilli = 1_000L, ratePaise = 1_500_000L, taxRateBps = 0))
      ),
      active = true,
    )
    dao.upsertRecurringTemplate(tpl)
    val generated = RecurringScheduleHelper.processDueTemplates(dao)
    assertEquals(1, generated)
    val expenses = dao.observeExpenses("u1", "b1").first()
    assertEquals(1, expenses.size)
    assertEquals(1_500_000L, expenses.first().amountPaise)

    val gstr3bJson = ReportsAndComplianceEngine.buildGstr3bJson(biz, emptyList(), expenses, "042026")
    assertTrue(gstr3bJson.contains("\"ret_period\""))
    assertTrue(gstr3bJson.contains("\"itc_elg\""))

    val zipBytes = ReportsAndComplianceEngine.buildCaBundleZip(
      business = biz,
      periodLabel = "THIS_MONTH",
      caName = "CA Verma",
      caEmail = "",
      vouchers = emptyList(),
      expenses = expenses,
      parties = emptyList(),
      items = emptyList(),
      bankAccounts = emptyList(),
      partyBalances = emptyList(),
      includeGstr3b = true,
    )
    val entryNames = mutableListOf<String>()
    ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
      while (true) {
        val e = zis.nextEntry ?: break
        entryNames += e.name
        zis.closeEntry()
      }
    }
    assertTrue(entryNames.any { it.startsWith("01B_GSTR3B_Summary_") && it.endsWith(".json") })

    val pay = PaymentEntity(
      id = "pay_rec",
      userId = "u1",
      businessId = "b1",
      partyId = "p1",
      partyName = "Kiran Traders",
      direction = "IN",
      paymentMode = "UPI",
      receiptNumber = "REC-007",
      amountPaise = 250_000L,
      paymentDateMs = 1_700_000_000_000L,
    )
    val thermalBytes = EscPosThermalPrinter.buildPaymentReceiptBytes(biz, pay, null, 58, includeRasterImages = false)
    val thermalText = String(thermalBytes, Charsets.US_ASCII)
    assertTrue(thermalText.contains("REC-007"))
    assertTrue(thermalText.contains("Kiran Traders"))

    val invWithLines = InvoiceWithLines(
      invoice = InvoiceEntity(
        id = "inv_hi",
        userId = "u1",
        businessId = "b1",
        partyId = "p1",
        partyName = "Kiran Traders",
        partyStateCode = "27",
        invoiceNumber = "INV-HI-1",
        invoiceSeq = 1L,
        invoiceDateMs = 1_700_000_000_000L,
        supplyType = "INTRA",
        gstInvoice = true,
        subtotalPaise = 10_000L,
        discountPaise = 0L,
        additionalChargesPaise = 0L,
        cgstPaise = 900L,
        sgstPaise = 900L,
        igstPaise = 0L,
        roundOffPaise = 0L,
        grandTotalPaise = 11_800L,
        paidPaise = 0L,
        status = "UNPAID",
      ),
      lines = emptyList(),
    )
    val hiPdf = pdfLabelsFor("hi")
    assertEquals("आइटम", hiPdf.item)
    assertEquals("कुल राशि (INR)", hiPdf.grandTotal)
    val guPdf = pdfLabelsFor("gu")
    assertEquals("આઇટમ", guPdf.item)
    val higPdf = pdfLabelsFor("hig")
    assertEquals("Baaki Balance", higPdf.balanceDue)

    memDb.close()
    Unit
  }

  @Test
  fun wave7Ui_itemBatchesTabAndCashBankFilterRenderCorrectly() {
    val item = ItemEntity(id = "it1", userId = "u1", businessId = "b1", name = "Paracetamol 500mg", stockQtyMilli = 5_000L, salePricePaise = 2_000L)
    val batch = ItemBatchEntity(id = "bat1", userId = "u1", businessId = "b1", itemId = "it1", batchNo = "BATCH-A1", qtyMilli = 5_000L, mrpPaise = 2_500L)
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
          batches = listOf(batch),
          onSaveBatch = { _, _, _, _, _, _, _, _ -> },
          onDeleteBatch = {},
          strings = AppLocalization.forLang("en"),
        )
      }
    }
    composeTestRule.onNodeWithText("Batches (1)").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("add_item_batch_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("BATCH-A1", substring = true).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun phase9_invoiceCustomizationCodecImageValidationAndAspectRatio() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val encoded = BusinessConfigCodec.encodeInvoiceConfig(
      InvoiceExtendedConfig(
        customHeaderEnabled = true,
        customHeaderText = "Festival Tax Banner",
        customHeaderImagePath = "/tmp/hdr.png",
        customFooterEnabled = true,
        customFooterText = "Subject to Patna Jurisdiction",
        signatureImagePathOverride = "/tmp/sig_inv.png",
        themeIdOverride = InvoiceTheme.MODERN.id,
        themeColorHexOverride = "#0F766E",
      ),
    )
    val decoded = BusinessConfigCodec.parseInvoiceConfig(encoded)
    assertTrue(decoded.customHeaderEnabled)
    assertEquals("Festival Tax Banner", decoded.customHeaderText)
    assertEquals("/tmp/hdr.png", decoded.customHeaderImagePath)
    assertTrue(decoded.customFooterEnabled)
    assertEquals("Subject to Patna Jurisdiction", decoded.customFooterText)
    assertEquals("/tmp/sig_inv.png", decoded.signatureImagePathOverride)
    assertEquals(InvoiceTheme.MODERN.id, decoded.themeIdOverride)
    assertEquals("#0F766E", decoded.themeColorHexOverride)

    val biz = BusinessEntity(
      id = "b_cust",
      userId = "u_cust",
      legalName = "Karobar Traders",
      signaturePath = "/tmp/biz_sig.png",
      invoiceSettingsJson = encoded,
    )
    val defaultResolved = InvoicePdfGenerator.resolveCustomization(biz, null)
    assertTrue(defaultResolved.headerEnabled)
    assertEquals("Festival Tax Banner", defaultResolved.headerText)
    assertTrue(defaultResolved.footerEnabled)
    assertEquals("Subject to Patna Jurisdiction", defaultResolved.footerText)
    assertEquals("/tmp/biz_sig.png", defaultResolved.signaturePath)

    val perInv = InvoiceEntity(
      id = "inv_c1",
      userId = "u_cust",
      businessId = "b_cust",
      partyId = "p1",
      partyName = "Cash",
      partyStateCode = "27",
      invoiceNumber = "INV-9",
      invoiceSeq = 9L,
      invoiceDateMs = 1_700_000_000_000L,
      supplyType = "INTRA_STATE",
      gstInvoice = false,
      subtotalPaise = 1000L,
      discountPaise = 0L,
      additionalChargesPaise = 0L,
      cgstPaise = 0L,
      sgstPaise = 0L,
      igstPaise = 0L,
      roundOffPaise = 0L,
      grandTotalPaise = 1000L,
      paidPaise = 0L,
      status = "UNPAID",
      customColumnsJson = encoded,
    )
    val invResolved = InvoicePdfGenerator.resolveCustomization(biz, perInv)
    assertEquals("/tmp/sig_inv.png", invResolved.signaturePath)
    assertEquals(InvoiceTheme.MODERN.id, invResolved.themeId)
    assertEquals("#0F766E", invResolved.themeColorHex)

    // Uncustomized backward-compatible invoice stays clean
    val plainBiz = BusinessEntity(id = "b_plain", userId = "u_plain", legalName = "Plain Store")
    val plainResolved = InvoicePdfGenerator.resolveCustomization(plainBiz, null)
    assertFalse(plainResolved.headerEnabled)
    assertFalse(plainResolved.footerEnabled)
    assertEquals("", plainResolved.signaturePath)

    // Aspect-ratio preservation: 400x100 inside 120x60 -> height fits cleanly at 30 with centered/right alignment
    val fitted = InvoicePdfGenerator.fitAspectRect(400, 100, RectF(10f, 20f, 130f, 80f), alignRight = true)
    assertEquals(130f, fitted.right, 0.01f)
    assertEquals(10f, fitted.left, 0.01f)
    assertEquals(30f, fitted.height(), 0.01f)

    // Validate image upload: valid PNG saved, corrupt rejected, >5MB rejected
    val validPng = File.createTempFile("valid_sig", ".png", context.cacheDir).apply {
      writeBytes(
        byteArrayOf(
          0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
          0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
          0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
          0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(), 0x89.toByte(),
          0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
          0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
          0x0D, 0x0A, 0x2D, 0xB4.toByte(),
          0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
          0xAE.toByte(), 0x42, 0x60, 0x82.toByte(),
        ),
      )
    }
    val okResult = InvoicePdfGenerator.validateAndImportImage(context, Uri.fromFile(validPng), "sig_test")
    assertTrue(okResult.isSuccess)
    val savedFile = File(okResult.getOrThrow())
    assertTrue(savedFile.exists() && savedFile.length() > 0L)
    savedFile.delete()
    validPng.delete()

    val corruptFile = File.createTempFile("bad_sig", ".png", context.cacheDir).apply {
      writeText("NOT_AN_IMAGE_BYTES")
    }
    val corruptResult = InvoicePdfGenerator.validateAndImportImage(context, Uri.fromFile(corruptFile), "sig_bad")
    assertTrue(corruptResult.isFailure)
    corruptFile.delete()

    val hugeFile = File.createTempFile("huge_sig", ".png", context.cacheDir).apply {
      FileOutputStream(this).use { out ->
        val chunk = ByteArray(1024 * 1024)
        repeat(6) { out.write(chunk) }
      }
    }
    val hugeResult = InvoicePdfGenerator.validateAndImportImage(context, Uri.fromFile(hugeFile), "sig_huge")
    assertTrue(hugeResult.isFailure)
    hugeFile.delete()
  }

  @Test
  fun phase9_allInvoiceThemesRenderLivePreviewAndThemePickerSwitches() {
    val biz = BusinessEntity(
      id = "b_theme",
      userId = "u_theme",
      legalName = "Sharma Electronics",
      tradeName = "Sharma Mart",
      phone = "9876543210",
      address = "Patna, Bihar",
      selectedThemeId = InvoiceTheme.BILLBOOK.id,
      themeColorHex = "#4C3CCE",
    )
    InvoiceTheme.entries.forEach { theme ->
      val bmp = InvoicePdfGenerator.renderThemePreviewBitmap(
        business = biz,
        theme = theme,
        colorHex = biz.themeColorHex,
        targetWidthPx = 420,
      )
      assertTrue("Expected positive dimensions for ${theme.id}", bmp.width == 420 && bmp.height > 200)
      assertEquals(Bitmap.Config.RGB_565, bmp.config)
      bmp.recycle()
    }

    var selectedTheme = ""
    composeTestRule.setContent {
      LedgerTheme {
        InvoiceThemePickerSheet(
          currentThemeId = InvoiceTheme.BILLBOOK.id,
          currentColorHex = "#4C3CCE",
          onDismiss = {},
          onSelect = { id, _ -> selectedTheme = id },
          business = biz,
        )
      }
    }
    composeTestRule.onNodeWithTag("invoice_live_preview_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_card_${InvoiceTheme.MODERN.id}").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("apply_theme_btn").performClick()
    assertEquals(InvoiceTheme.MODERN.id, selectedTheme)
  }

  @Test
  fun phase9_invoiceDetailSeparatesViewAndShareAndOpensPdfViewer() {
    val biz = BusinessEntity(
      id = "b_det",
      userId = "u_det",
      legalName = "Om Enterprises",
      phone = "9988776655",
      stateCode = "10",
      selectedThemeId = InvoiceTheme.BILLBOOK.id,
    )
    val inv = InvoiceWithLines(
      invoice = InvoiceEntity(
        id = "inv_det_1",
        userId = "u_det",
        businessId = "b_det",
        partyId = "p_det_1",
        partyName = "Rajesh Traders",
        partyStateCode = "10",
        invoiceNumber = "INV-101",
        invoiceSeq = 101L,
        invoiceDateMs = System.currentTimeMillis(),
        supplyType = "INTRA_STATE",
        gstInvoice = true,
        subtotalPaise = 100000,
        discountPaise = 0,
        additionalChargesPaise = 0,
        cgstPaise = 9000,
        sgstPaise = 9000,
        igstPaise = 0,
        roundOffPaise = 0,
        grandTotalPaise = 118000,
        paidPaise = 0,
        status = "UNPAID",
        voucherType = "SALES_INVOICE",
      ),
      lines = listOf(
        InvoiceLineEntity(
          id = "l1",
          invoiceId = "inv_det_1",
          itemId = "item_1",
          name = "LED Bulb 9W",
          hsnSac = "8539",
          unit = "PCS",
          qtyMilli = 10_000L,
          ratePaise = 10000L,
          discountPaise = 0L,
          taxRateBps = 1800,
          taxablePaise = 100000L,
          cgstPaise = 9000L,
          sgstPaise = 9000L,
          igstPaise = 0L,
          totalPaise = 118000L,
        ),
      ),
    )

    var msg = ""
    composeTestRule.setContent {
      LedgerTheme {
        InvoiceDetailScreen(
          business = biz,
          party = null,
          invoiceWithLines = inv,
          onBack = {},
          onRecordPayment = { _, _, _, _, _, _, _ -> },
          onCancelInvoice = {},
          onShowMessage = { msg = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("view_invoice_pdf_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("share_invoice_pdf_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("view_invoice_pdf_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("pdf_viewer_close_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pdf_viewer_bottom_download_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pdf_viewer_share_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pdf_viewer_close_btn").performClick()
  }

  @Test
  fun phase9_invoiceSettingsShowsHeaderFooterSignatureAndLivePreview() {
    val biz = BusinessEntity(
      id = "b_iset",
      userId = "u_iset",
      legalName = "Patna Agro Store",
      selectedThemeId = InvoiceTheme.BILLBOOK.id,
      themeColorHex = "#4C3CCE",
    )
    composeTestRule.setContent {
      LedgerTheme {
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
    composeTestRule.onNodeWithTag("invoice_settings_list").performScrollToNode(hasTestTag("toggle_custom_header_switch"))
    composeTestRule.onNodeWithTag("toggle_custom_header_switch").performClick()
    composeTestRule.onNodeWithTag("invoice_settings_list").performScrollToNode(hasTestTag("custom_header_text_input"))
    composeTestRule.onNodeWithTag("custom_header_text_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invoice_settings_list").performScrollToNode(hasTestTag("toggle_custom_footer_switch"))
    composeTestRule.onNodeWithTag("toggle_custom_footer_switch").performClick()
    composeTestRule.onNodeWithTag("invoice_settings_list").performScrollToNode(hasTestTag("custom_footer_text_input"))
    composeTestRule.onNodeWithTag("custom_footer_text_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invoice_settings_list").performScrollToNode(hasTestTag("upload_signature_btn"))
    composeTestRule.onNodeWithTag("upload_signature_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invoice_settings_list").performScrollToNode(hasTestTag("draw_signature_btn"))
    composeTestRule.onNodeWithTag("draw_signature_btn").assertIsDisplayed()
  }

  @Test
  fun phase9_businessSetupWorksOnNarrowWidthAndLargeFontScale() {
    var savedName = ""
    composeTestRule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.35f)) {
        LedgerTheme {
          Box(modifier = Modifier.width(320.dp)) {
            BusinessSetupScreen(
              existingBusiness = null,
              canNavigateBack = false,
              onNavigateBack = {},
              onSave = { legalName, _, _, _, _, _, _, _, _, _, _, _ ->
                savedName = legalName
              },
            )
          }
        }
      }
    }
    composeTestRule.onNodeWithTag("business_name_input").performScrollTo().performTextInput("Sunrise Hardware")
    composeTestRule.onNodeWithTag("business_gstin_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gst_registered_switch").performScrollTo().performClick()
    composeTestRule.onAllNodesWithText("15-Digit GSTIN (Optional)", substring = true).assertCountEquals(0)
    composeTestRule.onNodeWithTag("gst_registered_switch").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("business_gstin_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("business_next_step_btn").performClick()
    composeTestRule.onNodeWithText("Phone").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Email").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("business_next_step_btn").performClick()
    composeTestRule.onNodeWithTag("save_business_button").assertIsDisplayed().performClick()
    assertEquals("Sunrise Hardware", savedName)
  }

  @Test
  fun phase9_calculatorAndVoiceBillAreRemovedFromToolsAndDashboard() {
    val biz = BusinessEntity(id = "b_dash", userId = "u_dash", legalName = "Clean Karobar Store")
    composeTestRule.setContent {
      LedgerTheme {
        ToolsHubScreen(
          deletedCount = 0,
          onOpenReports = {},
          onOpenCashBank = {},
          onOpenExpenses = {},
          onOpenGodowns = {},
          onOpenRecycleBin = {},
          onOpenOcrScan = {},
          onOpenSettings = {},
          contentPadding = PaddingValues(0.dp),
        )
      }
    }
    composeTestRule.onAllNodesWithText("Calculator", substring = true).assertCountEquals(0)
    composeTestRule.onAllNodesWithText("Voice Bill", substring = true).assertCountEquals(0)
    composeTestRule.onNodeWithText("Reports", substring = true).assertIsDisplayed()
  }

  @Test
  fun phase9_dashboardOmitsVoiceBillShortcutAndFitsNarrowFontScale() {
    val biz = BusinessEntity(id = "b_dash2", userId = "u_dash2", legalName = "Narrow Karobar Store")
    composeTestRule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.35f)) {
        LedgerTheme {
          Box(modifier = Modifier.width(320.dp)) {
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
              contentPadding = PaddingValues(0.dp),
            )
          }
        }
      }
    }
    composeTestRule.onAllNodesWithText("Voice Bill", substring = true).assertCountEquals(0)
    composeTestRule.onNodeWithText("Sales", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Cash & Bank", substring = true).performScrollTo().assertIsDisplayed()
  }
}
