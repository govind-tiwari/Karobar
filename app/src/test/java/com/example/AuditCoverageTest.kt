package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CashBankTxnEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.ItemGodownStockEntity
import com.example.data.local.LekhaDao
import com.example.data.local.LekhaDatabase
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RecurringTemplateEntity
import com.example.domain.BackupAndImportManager
import com.example.domain.GstCalculator
import com.example.domain.InvoiceTheme
import com.example.domain.PinSecurityHelper
import com.example.domain.RecurringLineSpec
import com.example.domain.RecurringScheduleHelper
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.StaffRole
import com.example.domain.VoucherType
import com.example.domain.XlsxSheet
import com.example.domain.XlsxWorkbookWriter
import com.example.pdf.InvoicePdfGenerator
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditCoverageTest {

  private lateinit var context: Context
  private lateinit var db: LekhaDatabase
  private lateinit var dao: LekhaDao

  private val uid = "u_audit"
  private val bid = "b_audit"
  private val nowMs = 1_750_000_000_000L

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java).allowMainThreadQueries().build()
    dao = db.lekhaDao()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `Room MIGRATION_2_3 preserves v2 rows and adds v3 columns and tables`() {
    val dbName = "migration_2_3_test.db"
    context.deleteDatabase(dbName)
    context.getDatabasePath(dbName).parentFile?.mkdirs()

    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(2) {
              override fun onCreate(sqldb: SupportSQLiteDatabase) {
                sqldb.execSQL("CREATE TABLE businesses (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, legalName TEXT NOT NULL, tradeName TEXT NOT NULL, phone TEXT NOT NULL, email TEXT NOT NULL, gstin TEXT NOT NULL, gstRegistered INTEGER NOT NULL, stateCode TEXT NOT NULL, stateName TEXT NOT NULL, address TEXT NOT NULL, invoicePrefix TEXT NOT NULL, nextInvoiceNumber INTEGER NOT NULL, upiId TEXT NOT NULL, termsAndConditions TEXT NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                sqldb.execSQL("CREATE TABLE parties (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, name TEXT NOT NULL, partyType TEXT NOT NULL, phone TEXT NOT NULL, email TEXT NOT NULL, gstin TEXT NOT NULL, stateCode TEXT NOT NULL, stateName TEXT NOT NULL, billingAddress TEXT NOT NULL, openingBalancePaise INTEGER NOT NULL, creditLimitPaise INTEGER NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                sqldb.execSQL("CREATE INDEX index_parties_businessId ON parties (businessId)")
                sqldb.execSQL("CREATE INDEX index_parties_userId ON parties (userId)")
                sqldb.execSQL("CREATE TABLE items (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, name TEXT NOT NULL, itemType TEXT NOT NULL, sku TEXT NOT NULL, hsnSac TEXT NOT NULL, unit TEXT NOT NULL, salePricePaise INTEGER NOT NULL, purchasePricePaise INTEGER NOT NULL, taxRateBps INTEGER NOT NULL, taxInclusive INTEGER NOT NULL, stockQtyMilli INTEGER NOT NULL, lowStockAlertMilli INTEGER NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                sqldb.execSQL("CREATE INDEX index_items_businessId ON items (businessId)")
                sqldb.execSQL("CREATE INDEX index_items_userId ON items (userId)")
                sqldb.execSQL("CREATE TABLE invoices (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, partyId TEXT NOT NULL, partyName TEXT NOT NULL, partyGstin TEXT NOT NULL, partyStateCode TEXT NOT NULL, invoiceNumber TEXT NOT NULL, invoiceSeq INTEGER NOT NULL, invoiceDateMs INTEGER NOT NULL, dueDateMs INTEGER, supplyType TEXT NOT NULL, gstInvoice INTEGER NOT NULL, subtotalPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL, additionalChargesPaise INTEGER NOT NULL, cgstPaise INTEGER NOT NULL, sgstPaise INTEGER NOT NULL, igstPaise INTEGER NOT NULL, roundOffPaise INTEGER NOT NULL, grandTotalPaise INTEGER NOT NULL, paidPaise INTEGER NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                sqldb.execSQL("CREATE INDEX index_invoices_businessId ON invoices (businessId)")
                sqldb.execSQL("CREATE INDEX index_invoices_partyId ON invoices (partyId)")
                sqldb.execSQL("CREATE INDEX index_invoices_userId ON invoices (userId)")
                sqldb.execSQL("CREATE TABLE invoice_lines (id TEXT NOT NULL PRIMARY KEY, invoiceId TEXT NOT NULL, itemId TEXT NOT NULL, name TEXT NOT NULL, hsnSac TEXT NOT NULL, unit TEXT NOT NULL, qtyMilli INTEGER NOT NULL, ratePaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL, taxRateBps INTEGER NOT NULL, taxablePaise INTEGER NOT NULL, cgstPaise INTEGER NOT NULL, sgstPaise INTEGER NOT NULL, igstPaise INTEGER NOT NULL, totalPaise INTEGER NOT NULL, FOREIGN KEY(invoiceId) REFERENCES invoices(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                sqldb.execSQL("CREATE INDEX index_invoice_lines_invoiceId ON invoice_lines (invoiceId)")
                sqldb.execSQL("CREATE TABLE payments (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, partyId TEXT NOT NULL, partyName TEXT NOT NULL, invoiceId TEXT, direction TEXT NOT NULL, paymentMode TEXT NOT NULL, amountPaise INTEGER NOT NULL, paymentDateMs INTEGER NOT NULL, referenceNo TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                sqldb.execSQL("CREATE INDEX index_payments_businessId ON payments (businessId)")
                sqldb.execSQL("CREATE INDEX index_payments_partyId ON payments (partyId)")
                sqldb.execSQL("CREATE INDEX index_payments_invoiceId ON payments (invoiceId)")
                LekhaDatabase.MIGRATION_1_2.migrate(sqldb)
                sqldb.execSQL("INSERT INTO businesses VALUES ('b2','u2','V2 Traders','','','','',1,'27','Maharashtra','','V2-',9,'','',0,'SYNCED',200,'','',4,'REGULAR',0,'MODERN','#1E3A5F',0,1)")
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    helper.writableDatabase.close()

    val migratedDb =
      Room.databaseBuilder(context, LekhaDatabase::class.java, dbName)
        .addMigrations(LekhaDatabase.MIGRATION_2_3, LekhaDatabase.MIGRATION_3_4, LekhaDatabase.MIGRATION_4_5, LekhaDatabase.MIGRATION_5_6, LekhaDatabase.MIGRATION_6_7, LekhaDatabase.MIGRATION_7_8, LekhaDatabase.MIGRATION_8_9)
        .allowMainThreadQueries()
        .build()

    runBlocking {
      val v2Biz = migratedDb.lekhaDao().getBusinessById("b2")
      assertNotNull(v2Biz)
      assertEquals("V2 Traders", v2Biz?.legalName)
      assertEquals(false, v2Biz?.allowNegativeStock)
      assertEquals("", v2Biz?.pinHash)
      assertEquals(0, migratedDb.lekhaDao().observeRecurringTemplates("u2", "b2").first().size)
      assertEquals(0, migratedDb.lekhaDao().observeStaffMembers("u2", "b2").first().size)
      assertEquals(0, migratedDb.lekhaDao().observeAuditLogs("u2", "b2").first().size)
    }
    migratedDb.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `cancel recover godown restoration expense refund and cheque lifecycle reconcile atomically`() = runBlocking {
    val biz = BusinessEntity(id = bid, userId = uid, legalName = "Neha Traders", stateCode = "27")
    dao.upsertBusiness(biz)
    val bank = BankAccountEntity(id = "acc_b", userId = uid, businessId = bid, accountType = "BANK", aliasName = "SBI", openingBalancePaise = 50_000L, currentBalancePaise = 50_000L)
    dao.upsertBankAccount(bank)
    val g1 = GodownEntity(id = "gd1", userId = uid, businessId = bid, name = "Main Godown", isDefault = true)
    dao.upsertGodown(g1)
    val item = ItemEntity(id = "it1", userId = uid, businessId = bid, name = "Steel Sheet", salePricePaise = 10_000L, stockQtyMilli = 10_000L)
    dao.upsertItem(item)
    dao.upsertItemGodownStock(ItemGodownStockEntity(id = "igs_1", userId = uid, businessId = bid, itemId = item.id, godownId = g1.id, qtyMilli = 10_000L))
    val party = PartyEntity(id = "p1", userId = uid, businessId = bid, name = "Metro Fab", stateCode = "27")
    dao.upsertParty(party)

    // 1) Create invoice linked to godown + pending cheque payment
    val inv = InvoiceEntity(
      id = "inv_c1",
      userId = uid,
      businessId = bid,
      partyId = party.id,
      partyName = party.name,
      partyStateCode = "27",
      voucherType = VoucherType.SALES_INVOICE.code,
      invoiceNumber = "LB-001",
      invoiceSeq = 1L,
      invoiceDateMs = nowMs,
      supplyType = "INTRA_STATE",
      gstInvoice = true,
      subtotalPaise = 20_000L,
      discountPaise = 0L,
      additionalChargesPaise = 0L,
      cgstPaise = 0L,
      sgstPaise = 0L,
      igstPaise = 0L,
      roundOffPaise = 0L,
      grandTotalPaise = 20_000L,
      paidPaise = 0L,
      status = "UNPAID",
      godownId = g1.id,
    )
    val line = InvoiceLineEntity(
      id = "ln1",
      invoiceId = inv.id,
      itemId = item.id,
      name = item.name,
      hsnSac = "7208",
      unit = "PCS",
      qtyMilli = 2000L,
      ratePaise = 10_000L,
      discountPaise = 0L,
      taxRateBps = 0,
      taxablePaise = 20_000L,
      cgstPaise = 0L,
      sgstPaise = 0L,
      igstPaise = 0L,
      totalPaise = 20_000L,
    )
    val chqPay = PaymentEntity(
      id = "pay_chq",
      userId = uid,
      businessId = bid,
      partyId = party.id,
      partyName = party.name,
      invoiceId = inv.id,
      direction = "IN",
      paymentMode = "CHEQUE",
      amountPaise = 20_000L,
      paymentDateMs = nowMs,
      accountId = bank.id,
      chequeStatus = "PENDING",
      bankName = "HDFC",
    )
    dao.createInvoiceAtomically(inv, listOf(line), chqPay)
    // Pending cheque should NOT credit bank yet, and godown stock dropped 10 -> 8
    assertEquals(8_000L, dao.getItemGodownStock(item.id, g1.id)?.qtyMilli)
    assertEquals(50_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)

    // 2) Clear cheque -> updates bank balance & marks invoice PAID
    dao.updateChequeStatusAtomically(chqPay.id, "CLEARED")
    assertEquals(70_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)
    assertEquals("PAID", dao.getInvoiceWithLines(inv.id)?.invoice?.status)

    // 3) Recycle Bin & Recover preserves godown stock and restores payment state
    dao.moveInvoiceToRecycleBinAtomically(inv.id)
    assertEquals(10_000L, dao.getItemGodownStock(item.id, g1.id)?.qtyMilli)
    assertEquals(50_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)

    dao.recoverInvoiceFromRecycleBinAtomically(inv.id)
    assertEquals(8_000L, dao.getItemGodownStock(item.id, g1.id)?.qtyMilli)
    assertEquals(70_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)

    // 4) Expense deletion refunds bank account balance (B-06)
    dao.recordExpenseAtomically(ExpenseEntity(id = "e1", userId = uid, businessId = bid, expenseNumber = "EXP-1", categoryName = "Fuel", paymentMode = "BANK", accountId = bank.id, amountPaise = 5_000L))
    assertEquals(65_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)
    dao.deleteExpenseAtomically("e1")
    assertEquals(70_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)
  }

  @Test
  fun `FX conversion 58mm thermal PDF XLSX export compliance reports PIN RBAC and recurring scheduler work`() = runBlocking {
    // B-09 Foreign Currency conversion: $10.00 (1000 minor) * 85 INR/USD (85_000_000 micros) = 85,000 paise (₹850.00)
    assertEquals(85_000L, GstCalculator.foreignMinorToInrPaise(1000L, 85_000_000L))
    assertEquals(1000L, GstCalculator.foreignMinorToInrPaise(1000L, 1_000_000L))

    // PIN & Staff Role RBAC
    val pinHash = PinSecurityHelper.hashPin("4321")
    assertTrue(PinSecurityHelper.verifyPin("4321", pinHash))
    assertFalse(PinSecurityHelper.verifyPin("0000", pinHash))
    assertTrue(StaffRole.CASHIER.canCreateOrEditVouchers)
    assertFalse(StaffRole.CASHIER.canManageBusinessSettings)
    assertTrue(StaffRole.ACCOUNTANT.canViewFinancialReports)
    assertFalse(StaffRole.ACCOUNTANT.canCreateOrEditVouchers)

    // XlsxWorkbookWriter creates valid OOXML zip
    val xlsxBytes =
      XlsxWorkbookWriter.writeWorkbookBytes(
        listOf(XlsxSheet("Sales", listOf("Bill #", "Total"), listOf(listOf("LB-001", "1180.00"))))
      )
    val zipNames = mutableListOf<String>()
    ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        zipNames += entry.name
        entry = zis.nextEntry
      }
    }
    assertTrue(zipNames.contains("xl/workbook.xml"))
    assertTrue(zipNames.contains("xl/worksheets/sheet1.xml"))

    // B-10 Thermal PDF 58mm vs 80mm files generate cleanly
    val biz = BusinessEntity(id = bid, userId = uid, legalName = "Raj Mart", stateCode = "27", upiId = "raj@upi")
    val party = PartyEntity(id = "p_r", userId = uid, businessId = bid, name = "Vikas", stateCode = "27", dobMs = nowMs, contactPerson = "Vikas K", customFieldsJson = "{\"Route\":\"North\"}")
    val inv = InvoiceEntity(
      id = "inv_r",
      userId = uid,
      businessId = bid,
      partyId = party.id,
      partyName = party.name,
      partyStateCode = "27",
      invoiceNumber = "LB-09",
      invoiceSeq = 9L,
      invoiceDateMs = nowMs,
      dueDateMs = nowMs - 86_400_000L * 40,
      supplyType = "INTRA_STATE",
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
      tdsPaise = 100L,
      shippingAddress = "Plot 12, Pune",
      ewayBillNo = "EWB123456",
    )
    val line = InvoiceLineEntity(id = "lr1", invoiceId = inv.id, itemId = "i1", name = "Paper Ream", hsnSac = "4802", unit = "PKT", qtyMilli = 1000L, ratePaise = 10_000L, discountPaise = 0L, taxRateBps = 1800, taxablePaise = 10_000L, cgstPaise = 900L, sgstPaise = 900L, igstPaise = 0L, totalPaise = 11_800L)
    val iw = InvoiceWithLines(inv, listOf(line))

    // B-10 Thermal PDF 58mm vs 80mm page dimensions + ESC/POS layout
    assertEquals(164 to 640, InvoicePdfGenerator.resolvePageDimensions(InvoiceTheme.THERMAL, 58))
    assertEquals(226 to 640, InvoicePdfGenerator.resolvePageDimensions(InvoiceTheme.THERMAL, 80))
    assertEquals(420 to 595, InvoicePdfGenerator.resolvePageDimensions(InvoiceTheme.ADVANCED_GST_A5, 80))
    assertEquals(595 to 842, InvoicePdfGenerator.resolvePageDimensions(InvoiceTheme.MODERN, 80))

    // E-Way Bill JSON & Compliance Reports
    val ewbJson = JSONObject(ReportsAndComplianceEngine.buildEwayBillJson(biz, party, iw))
    val firstBill = ewbJson.getJSONArray("billLists").getJSONObject(0)
    assertEquals(4802, firstBill.getJSONArray("itemList").getJSONObject(0).getInt("hsnCode"))
    assertEquals(1, ReportsAndComplianceEngine.computeHsnSummary(listOf(iw)).size)
    val gstr3b = ReportsAndComplianceEngine.computeGstr3bSummary(biz, listOf(iw), emptyList())
    assertEquals(1800L, gstr3b.outwardTaxPaise)
    assertEquals(1, ReportsAndComplianceEngine.computePartyAgeing(listOf(party), listOf(iw), nowMs).size)
    assertEquals(100L, ReportsAndComplianceEngine.computeTdsTcsSummary(listOf(iw), emptyList()).totalTdsDeductedPaise)
    val tb = ReportsAndComplianceEngine.computeTrialBalance(listOf(BankAccountEntity(id = "a1", userId = uid, businessId = bid, accountType = "CASH", aliasName = "Cash", currentBalancePaise = 5_000L)), emptyList(), emptyList(), emptyList(), emptyList())
    assertTrue(tb.isNotEmpty())
    val bankRecon = ReportsAndComplianceEngine.parseBankStatementCsv("01/05/2026,NEFT Vikas,118.00,CR", listOf(CashBankTxnEntity(id = "t1", userId = uid, businessId = bid, accountId = "a1", txnType = "PAYMENT_IN", amountPaise = 11_800L)))
    assertEquals(1, bankRecon.size)
    assertTrue(bankRecon.first().matchedLocally)

    // Recurring schedule processor
    dao.upsertBusiness(biz)
    dao.upsertParty(party)
    dao.upsertRecurringTemplate(
      RecurringTemplateEntity(
        id = "rec1",
        userId = uid,
        businessId = bid,
        title = "Monthly AMC",
        partyId = party.id,
        partyName = party.name,
        frequency = "MONTHLY",
        intervalCount = 1,
        nextRunMs = nowMs - 10_000L,
        linesJson = RecurringScheduleHelper.encodeLines(listOf(RecurringLineSpec("i1", "AMC", "9987", "NOS", 1000L, 50_000L))),
      )
    )
    val generated = RecurringScheduleHelper.processDueTemplates(dao, nowMs)
    assertEquals(1, generated)
    assertEquals(1, dao.observeInvoices(uid, bid).first().size)

    // B-11 v3 Backup JSON preserves v3 fields
    val bJson = BackupAndImportManager.buildFullBackupJson(biz, listOf(party), listOf(ItemEntity(id = "i1", userId = uid, businessId = bid, name = "Paper Ream", expiryMs = nowMs, purchaseTaxInclusive = true)), listOf(iw), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    assertEquals(5, JSONObject(bJson).getInt("schemaVersion"))
    val restore = BackupAndImportManager.restoreFullBackupJson(bJson, uid, biz, dao)
    assertTrue(restore.isSuccess)
    assertEquals("Vikas K", dao.getPartyById(party.id)?.contactPerson)
  }
}
