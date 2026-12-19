package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.ItemGodownStockEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.LekhaDao
import com.example.data.local.LekhaDatabase
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.data.local.PartyReminderEntity
import com.example.data.local.PaymentAllocationInput
import com.example.data.local.PaymentEntity
import com.example.data.local.UserPreferences
import com.example.domain.BackupAndImportManager
import com.example.domain.GstCalculator
import com.example.domain.InvoiceLineInput
import com.example.domain.InvoiceTheme
import com.example.domain.ReportsAndComplianceEngine
import com.example.domain.VoucherType
import com.example.ocr.OnDeviceOcrAndVoiceParser
import com.example.pdf.EscPosThermalPrinter
import com.example.pdf.InvoicePdfGenerator
import com.example.pdf.QrAndBarcodeHelper
import com.example.ui.AppLocalization
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReconstructionSuiteTest {

  private lateinit var context: Context
  private lateinit var db: LekhaDatabase
  private lateinit var dao: LekhaDao

  private val uid = "u_recon"
  private val bid = "b_recon"
  private val nowMs = 1_700_000_000_000L

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db =
      Room.inMemoryDatabaseBuilder(context, LekhaDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    dao = db.lekhaDao()
  }

  @After
  fun tearDown() {
    db.close()
  }

  private fun seedBusiness() = runBlocking {
    dao.upsertBusiness(
      BusinessEntity(
        id = bid,
        userId = uid,
        legalName = "Bharat Hardware Co.",
        tradeName = "Bharat Hardware",
        gstin = "27AABCU9603R1ZM",
        gstRegistered = true,
        stateCode = "27",
        stateName = "Maharashtra",
        upiId = "bharat@upi",
      )
    )
  }

  private fun testInvoice(
    id: String,
    partyId: String = "p1",
    partyName: String = "Test Party",
    partyGstin: String = "",
    voucherType: String = VoucherType.SALES_INVOICE.code,
    number: String = "LB-0001",
    seq: Long = 1L,
    subtotalPaise: Long = 100_000L,
    cgstPaise: Long = 0L,
    sgstPaise: Long = 0L,
    grandTotalPaise: Long = 100_000L,
    paidPaise: Long = 0L,
    status: String = "UNPAID",
  ) =
    InvoiceEntity(
      id = id,
      userId = uid,
      businessId = bid,
      partyId = partyId,
      partyName = partyName,
      partyGstin = partyGstin,
      partyStateCode = "27",
      voucherType = voucherType,
      invoiceNumber = number,
      invoiceSeq = seq,
      invoiceDateMs = nowMs,
      supplyType = "INTRA_STATE",
      gstInvoice = true,
      subtotalPaise = subtotalPaise,
      discountPaise = 0L,
      additionalChargesPaise = 0L,
      cgstPaise = cgstPaise,
      sgstPaise = sgstPaise,
      igstPaise = 0L,
      roundOffPaise = 0L,
      grandTotalPaise = grandTotalPaise,
      paidPaise = paidPaise,
      status = status,
    )

  private fun testLine(
    id: String,
    invoiceId: String,
    itemId: String,
    name: String,
    qtyMilli: Long = 1000L,
    freeQtyMilli: Long = 0L,
    ratePaise: Long = 50_000L,
    taxRateBps: Int = 1800,
    taxablePaise: Long = 50_000L,
    cgstPaise: Long = 0L,
    sgstPaise: Long = 0L,
    totalPaise: Long = 50_000L,
  ) =
    InvoiceLineEntity(
      id = id,
      invoiceId = invoiceId,
      itemId = itemId,
      name = name,
      hsnSac = "8471",
      unit = "PCS",
      qtyMilli = qtyMilli,
      freeQtyMilli = freeQtyMilli,
      ratePaise = ratePaise,
      discountPaise = 0L,
      taxRateBps = taxRateBps,
      taxablePaise = taxablePaise,
      cgstPaise = cgstPaise,
      sgstPaise = sgstPaise,
      igstPaise = 0L,
      totalPaise = totalPaise,
    )

  @Test
  fun `GST calculator handles cess fractional slabs TDS and TCS accurately`() {
    val calc =
      GstCalculator.calculateInvoice(
        lines =
          listOf(
            InvoiceLineInput(
              itemId = "it1",
              name = "Aerated Drink",
              hsnSac = "2202",
              unit = "BOX",
              qtyMilli = 1000L,
              ratePaise = 100_000L, // ₹1000.00
              discountPaise = 0L,
              taxRateBps = 2800, // 28%
              taxInclusive = false,
              cessRateBps = 1200, // 12% cess -> ₹120
              freeQtyMilli = 1000L,
            )
          ),
        businessStateCode = "27",
        partyStateCode = "27",
        gstInvoice = true,
        autoRoundOff = false,
        tdsRateBps = 100, // 1% TDS on subtotal (₹10.00)
        tcsRateBps = 0,
      )
    assertEquals(100_000L, calc.subtotalPaise)
    assertEquals(14_000L, calc.cgstPaise)
    assertEquals(14_000L, calc.sgstPaise)
    assertEquals(12_000L, calc.cessPaise)
    assertEquals(1_000L, calc.tdsPaise)
    assertEquals(139_000L, calc.grandTotalPaise)
    assertEquals("0.25%", GstCalculator.formatTaxRate(25))
    assertEquals("1.5%", GstCalculator.formatTaxRate(150))
  }

  @Test
  fun `OCR and voice transcript parsers extract party invoice GSTIN and line items`() {
    val ocrText =
      """
      SHREE GANESH TRADERS
      GSTIN: 27AABCU9603R1ZM
      Invoice No: INV-408
      Steel Pipe 4 x 250
      Grand Total: Rs. 1,180.00
      """.trimIndent()
    val ocrDraft = OnDeviceOcrAndVoiceParser.parseBillText(ocrText)
    assertEquals("27AABCU9603R1ZM", ocrDraft.detectedGstin)
    assertEquals("INV-408", ocrDraft.detectedInvoiceNumber)
    assertEquals(118_000L, ocrDraft.detectedTotalPaise)
    assertEquals(1, ocrDraft.detectedLines.size)
    assertEquals(4000L, ocrDraft.detectedLines.first().qtyMilli)
    assertEquals(25_000L, ocrDraft.detectedLines.first().ratePaise)

    val voiceDraft =
      OnDeviceOcrAndVoiceParser.parseVoiceTranscript(
        "5 kg sugar at 45 rupees and 2 box oil at 150 for Ramesh Traders"
      )
    assertEquals("Ramesh Traders", voiceDraft.detectedPartyName)
    assertEquals(2, voiceDraft.detectedLines.size)
    assertEquals("Sugar", voiceDraft.detectedLines[0].name)
    assertEquals(5000L, voiceDraft.detectedLines[0].qtyMilli)
    assertEquals(4_500L, voiceDraft.detectedLines[0].ratePaise)
    assertEquals("Oil", voiceDraft.detectedLines[1].name)
    assertEquals(2000L, voiceDraft.detectedLines[1].qtyMilli)
    assertEquals(15_000L, voiceDraft.detectedLines[1].ratePaise)
  }

  @Test
  fun `multi-voucher stock invariants and recycle bin restore work atomically`() = runBlocking {
    seedBusiness()
    val item =
      ItemEntity(
        id = "it_stock",
        userId = uid,
        businessId = bid,
        name = "Brass Valve",
        unit = "PCS",
        salePricePaise = 50_000L,
        purchasePricePaise = 30_000L,
        stockQtyMilli = 10_000L, // 10 PCS
      )
    val party =
      PartyEntity(
        id = "p1",
        userId = uid,
        businessId = bid,
        name = "Kiran Stores",
        stateCode = "27",
        stateName = "Maharashtra",
      )
    dao.upsertItem(item)
    dao.upsertParty(party)

    // 1) Quotation must NOT touch stock
    val qtInv =
      testInvoice(
        id = "inv_qt",
        partyId = party.id,
        partyName = party.name,
        voucherType = VoucherType.QUOTATION.code,
        number = "QT-0001",
      )
    dao.createInvoiceAtomically(
      qtInv,
      listOf(testLine("l_qt", qtInv.id, item.id, item.name, qtyMilli = 3000L, totalPaise = 100_000L)),
      null,
    )
    assertEquals(10_000L, dao.getItemById(item.id)?.stockQtyMilli)

    // 2) Sales Invoice deducts qty + freeQty
    val saleInv =
      testInvoice(
        id = "inv_sale",
        partyId = party.id,
        partyName = party.name,
        voucherType = VoucherType.SALES_INVOICE.code,
        number = "LB-0001",
      )
    dao.createInvoiceAtomically(
      saleInv,
      listOf(
        testLine(
          id = "l_sale",
          invoiceId = saleInv.id,
          itemId = item.id,
          name = item.name,
          qtyMilli = 2000L,
          freeQtyMilli = 1000L,
          totalPaise = 100_000L,
        )
      ),
      null,
    )
    assertEquals(7_000L, dao.getItemById(item.id)?.stockQtyMilli)

    // 3) Recycle Bin move restores stock; recover re-deducts stock
    dao.moveInvoiceToRecycleBinAtomically(saleInv.id)
    assertEquals(10_000L, dao.getItemById(item.id)?.stockQtyMilli)
    assertEquals(1, dao.observeDeletedInvoices(uid, bid).first().size)

    dao.recoverInvoiceFromRecycleBinAtomically(saleInv.id)
    assertEquals(7_000L, dao.getItemById(item.id)?.stockQtyMilli)
    assertEquals(0, dao.observeDeletedInvoices(uid, bid).first().size)
  }

  @Test
  fun `multi-invoice payment allocation godown transfer and cash bank accounting reconcile`() = runBlocking {
    seedBusiness()
    val bank =
      BankAccountEntity(
        id = "acc_1",
        userId = uid,
        businessId = bid,
        accountType = "BANK",
        aliasName = "HDFC Current",
        openingBalancePaise = 100_000L,
        currentBalancePaise = 100_000L,
      )
    dao.upsertBankAccount(bank)

    val inv1 = testInvoice(id = "i1", partyName = "A", number = "LB-01", seq = 1, grandTotalPaise = 50_000L)
    val inv2 = testInvoice(id = "i2", partyName = "A", number = "LB-02", seq = 2, grandTotalPaise = 60_000L)
    dao.upsertInvoice(inv1)
    dao.upsertInvoice(inv2)

    dao.recordMultiInvoicePaymentAtomically(
      payment =
        PaymentEntity(
          id = "pay1",
          userId = uid,
          businessId = bid,
          partyId = "p1",
          partyName = "A",
          direction = "IN",
          paymentMode = "BANK",
          amountPaise = 80_000L,
          paymentDateMs = nowMs,
          accountId = bank.id,
        ),
      allocations = listOf(PaymentAllocationInput("i1", 50_000L), PaymentAllocationInput("i2", 30_000L)),
    )
    assertEquals("PAID", dao.getInvoiceWithLines("i1")?.invoice?.status)
    assertEquals("PARTIAL", dao.getInvoiceWithLines("i2")?.invoice?.status)
    assertEquals(30_000L, dao.getInvoiceWithLines("i2")?.invoice?.paidPaise)
    assertEquals(180_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)

    dao.recordExpenseAtomically(
      ExpenseEntity(
        id = "exp1",
        userId = uid,
        businessId = bid,
        expenseNumber = "EXP-001",
        categoryName = "Rent",
        paymentMode = "BANK",
        accountId = bank.id,
        amountPaise = 20_000L,
      )
    )
    assertEquals(160_000L, dao.getBankAccountById(bank.id)?.currentBalancePaise)

    val g1 = GodownEntity(id = "g1", userId = uid, businessId = bid, name = "Main", isDefault = true)
    val g2 = GodownEntity(id = "g2", userId = uid, businessId = bid, name = "Annex")
    val it = ItemEntity(id = "it_g", userId = uid, businessId = bid, name = "Cement", salePricePaise = 40_000L, stockQtyMilli = 50_000L)
    dao.upsertGodown(g1)
    dao.upsertGodown(g2)
    dao.upsertItem(it)
    dao.upsertItemGodownStock(ItemGodownStockEntity(id = "igs1", userId = uid, businessId = bid, itemId = it.id, godownId = g1.id, qtyMilli = 50_000L))
    dao.transferGodownStockAtomically(uid, bid, it.id, g1.id, g2.id, 15_000L, "Shift stock")
    assertEquals(35_000L, dao.getItemGodownStock(it.id, g1.id)?.qtyMilli)
    assertEquals(15_000L, dao.getItemGodownStock(it.id, g2.id)?.qtyMilli)
  }

  @Test
  fun `reports GSTR1 JSON Tally XML CSV import and JSON backup restore round-trip`() = runBlocking {
    seedBusiness()
    val party = PartyEntity(id = "p_rep", userId = uid, businessId = bid, name = "Metro Mart", gstin = "27AABCM1234F1Z5", stateCode = "27", stateName = "Maharashtra")
    val item = ItemEntity(id = "i_rep", userId = uid, businessId = bid, name = "Widget", hsnSac = "8471", salePricePaise = 20_000L, purchasePricePaise = 12_000L, taxRateBps = 1800, stockQtyMilli = 5000L)
    val inv =
      testInvoice(
        id = "inv_rep",
        partyId = party.id,
        partyName = party.name,
        partyGstin = party.gstin,
        number = "LB-0099",
        seq = 99,
        subtotalPaise = 40_000L,
        cgstPaise = 3_600L,
        sgstPaise = 3_600L,
        grandTotalPaise = 47_200L,
      )
    val line = testLine("l_rep", inv.id, item.id, item.name, qtyMilli = 2000L, ratePaise = 20_000L, taxablePaise = 40_000L, cgstPaise = 3_600L, sgstPaise = 3_600L, totalPaise = 47_200L)
    val iw = InvoiceWithLines(inv, listOf(line))

    val biz = dao.getBusinessById(bid)!!
    val gstrJson = JSONObject(ReportsAndComplianceEngine.buildGstr1Json(biz, listOf(iw), "042026"))
    assertEquals("27AABCU9603R1ZM", gstrJson.getString("gstin"))
    assertEquals(1, gstrJson.getJSONArray("b2b").length())

    val xml = ReportsAndComplianceEngine.buildTallyXml(biz, listOf(iw))
    assertTrue(xml.contains("<ENVELOPE>") && xml.contains("LB-0099"))

    val itemsCsv = "Name,Type,SKU,HSN,Unit,SalePrice,PurchasePrice,MRP,GstPercent,StockQty\nCable,PRODUCT,SKU1,8544,MTR,120,80,150,18,50"
    val parsedItems = BackupAndImportManager.parseItemsCsv(itemsCsv, uid, bid)
    assertEquals(1, parsedItems.size)
    assertEquals(12_000L, parsedItems.first().salePricePaise)
    assertEquals(1800, parsedItems.first().taxRateBps)

    val jsonBackup =
      BackupAndImportManager.buildFullBackupJson(
        business = biz,
        parties = listOf(party),
        items = listOf(item),
        invoices = listOf(iw),
        payments = emptyList(),
        expenses = emptyList(),
        bankAccounts = emptyList(),
        godowns = emptyList(),
        categories = emptyList(),
      )
    val restoreRes = BackupAndImportManager.restoreFullBackupJson(jsonBackup, uid, biz, dao)
    assertTrue(restoreRes.isSuccess)
    assertEquals(1, restoreRes.getOrNull()?.itemsRestored)
  }

  @Test
  fun `QR barcode ESC POS thermal receipt and UPI payload generate cleanly`() {
    val uri = QrAndBarcodeHelper.buildUpiPaymentUri("shop@upi", "My Shop", 25_050L, "INV-1")
    assertTrue(uri.startsWith("upi://pay?") && uri.contains("pa=shop%40upi") && uri.contains("am=250.50"))
    assertNotNull(QrAndBarcodeHelper.generateQrBitmap(uri, 120))
    assertNotNull(QrAndBarcodeHelper.generateCode128Bitmap("SKU12345", 180, 48))

    val bytes =
      EscPosThermalPrinter.buildReceiptBytes(
        business = BusinessEntity(id = bid, userId = uid, legalName = "Test Mart"),
        data =
          InvoiceWithLines(
            invoice = testInvoice(id = "t1", partyId = "p", partyName = "Walk-in", number = "POS-1", grandTotalPaise = 10_000L),
            lines = listOf(testLine("tl1", "t1", "", "Soap", qtyMilli = 2000L, ratePaise = 5_000L, totalPaise = 10_000L)),
          ),
        paperWidthMm = 58,
      )
    val txt = bytes.toString(Charsets.UTF_8)
    assertTrue(txt.contains("Test Mart") && txt.contains("POS-1") && txt.contains("Soap"))
  }

  @Test
  fun `Room MIGRATION_1_2 preserves v1 rows and adds v2 columns and tables`() {
    val dbName = "migration_1_2_test.db"
    context.deleteDatabase(dbName)
    val v1DbFile = context.getDatabasePath(dbName)
    v1DbFile.parentFile?.mkdirs()

    val helper =
      FrameworkSQLiteOpenHelperFactory().create(
        androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE businesses (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, legalName TEXT NOT NULL, tradeName TEXT NOT NULL, phone TEXT NOT NULL, email TEXT NOT NULL, gstin TEXT NOT NULL, gstRegistered INTEGER NOT NULL, stateCode TEXT NOT NULL, stateName TEXT NOT NULL, address TEXT NOT NULL, invoicePrefix TEXT NOT NULL, nextInvoiceNumber INTEGER NOT NULL, upiId TEXT NOT NULL, termsAndConditions TEXT NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE parties (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, name TEXT NOT NULL, partyType TEXT NOT NULL, phone TEXT NOT NULL, email TEXT NOT NULL, gstin TEXT NOT NULL, stateCode TEXT NOT NULL, stateName TEXT NOT NULL, billingAddress TEXT NOT NULL, openingBalancePaise INTEGER NOT NULL, creditLimitPaise INTEGER NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX index_parties_businessId ON parties (businessId)")
                db.execSQL("CREATE INDEX index_parties_userId ON parties (userId)")
                db.execSQL("CREATE TABLE items (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, name TEXT NOT NULL, itemType TEXT NOT NULL, sku TEXT NOT NULL, hsnSac TEXT NOT NULL, unit TEXT NOT NULL, salePricePaise INTEGER NOT NULL, purchasePricePaise INTEGER NOT NULL, taxRateBps INTEGER NOT NULL, taxInclusive INTEGER NOT NULL, stockQtyMilli INTEGER NOT NULL, lowStockAlertMilli INTEGER NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX index_items_businessId ON items (businessId)")
                db.execSQL("CREATE INDEX index_items_userId ON items (userId)")
                db.execSQL("CREATE TABLE invoices (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, partyId TEXT NOT NULL, partyName TEXT NOT NULL, partyGstin TEXT NOT NULL, partyStateCode TEXT NOT NULL, invoiceNumber TEXT NOT NULL, invoiceSeq INTEGER NOT NULL, invoiceDateMs INTEGER NOT NULL, dueDateMs INTEGER, supplyType TEXT NOT NULL, gstInvoice INTEGER NOT NULL, subtotalPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL, additionalChargesPaise INTEGER NOT NULL, cgstPaise INTEGER NOT NULL, sgstPaise INTEGER NOT NULL, igstPaise INTEGER NOT NULL, roundOffPaise INTEGER NOT NULL, grandTotalPaise INTEGER NOT NULL, paidPaise INTEGER NOT NULL, status TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX index_invoices_businessId ON invoices (businessId)")
                db.execSQL("CREATE INDEX index_invoices_partyId ON invoices (partyId)")
                db.execSQL("CREATE INDEX index_invoices_userId ON invoices (userId)")
                db.execSQL("CREATE TABLE invoice_lines (id TEXT NOT NULL PRIMARY KEY, invoiceId TEXT NOT NULL, itemId TEXT NOT NULL, name TEXT NOT NULL, hsnSac TEXT NOT NULL, unit TEXT NOT NULL, qtyMilli INTEGER NOT NULL, ratePaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL, taxRateBps INTEGER NOT NULL, taxablePaise INTEGER NOT NULL, cgstPaise INTEGER NOT NULL, sgstPaise INTEGER NOT NULL, igstPaise INTEGER NOT NULL, totalPaise INTEGER NOT NULL, FOREIGN KEY(invoiceId) REFERENCES invoices(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX index_invoice_lines_invoiceId ON invoice_lines (invoiceId)")
                db.execSQL("CREATE TABLE payments (id TEXT NOT NULL PRIMARY KEY, userId TEXT NOT NULL, businessId TEXT NOT NULL, partyId TEXT NOT NULL, partyName TEXT NOT NULL, invoiceId TEXT, direction TEXT NOT NULL, paymentMode TEXT NOT NULL, amountPaise INTEGER NOT NULL, paymentDateMs INTEGER NOT NULL, referenceNo TEXT NOT NULL, notes TEXT NOT NULL, deleted INTEGER NOT NULL, syncStatus TEXT NOT NULL, clientUpdatedAtMs INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX index_payments_businessId ON payments (businessId)")
                db.execSQL("CREATE INDEX index_payments_partyId ON payments (partyId)")
                db.execSQL("CREATE INDEX index_payments_invoiceId ON payments (invoiceId)")
                db.execSQL("INSERT INTO businesses VALUES ('b1','u1','Legacy Shop','','','','',1,'27','Maharashtra','','LB-',5,'','',0,'SYNCED',100)")
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            }
          )
          .build()
      )
    helper.writableDatabase.close()

    val migratedDb =
      Room.databaseBuilder(context, LekhaDatabase::class.java, dbName)
        .addMigrations(LekhaDatabase.MIGRATION_1_2, LekhaDatabase.MIGRATION_2_3, LekhaDatabase.MIGRATION_3_4, LekhaDatabase.MIGRATION_4_5, LekhaDatabase.MIGRATION_5_6, LekhaDatabase.MIGRATION_6_7, LekhaDatabase.MIGRATION_7_8, LekhaDatabase.MIGRATION_8_9)
        .allowMainThreadQueries()
        .build()
    runBlocking {
      val legacyBiz = migratedDb.lekhaDao().getBusinessById("b1")
      assertNotNull(legacyBiz)
      assertEquals("Legacy Shop", legacyBiz?.legalName)
      assertEquals("MODERN", legacyBiz?.selectedThemeId)
    }
    migratedDb.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `categories party item prices serial lifecycle loyalty redemption and due alert queries work`() = runBlocking {
    dao.upsertBusiness(
      BusinessEntity(
        id = bid,
        userId = uid,
        legalName = "Bharat Mobiles",
        gstRegistered = true,
        gstRegType = "REGULAR",
        loyaltyEnabled = true,
        loyaltyPointsPer100Rs = 2,
      )
    )
    val party =
      PartyEntity(
        id = "p_loyal",
        userId = uid,
        businessId = bid,
        name = "Amit Telecom",
        loyaltyPoints = 50L,
      )
    val item =
      ItemEntity(
        id = "it_phone",
        userId = uid,
        businessId = bid,
        name = "Smartphone X",
        salePricePaise = 100_000L,
        wholesalePricePaise = 90_000L,
        wholesaleMinQtyMilli = 5000L,
        altUnit = "BOX",
        altUnitConversionMilli = 10_000L,
        serialTracking = true,
        stockQtyMilli = 1000L,
        lowStockAlertMilli = 2000L,
      )
    dao.upsertParty(party)
    dao.upsertItem(item)

    // Categories CRUD (ITEM, PARTY, EXPENSE)
    dao.upsertCategory(CategoryEntity(id = "c1", userId = uid, businessId = bid, name = "Electronics", categoryType = "ITEM"))
    dao.upsertCategory(CategoryEntity(id = "c2", userId = uid, businessId = bid, name = "VIP", categoryType = "PARTY"))
    dao.upsertCategory(CategoryEntity(id = "c3", userId = uid, businessId = bid, name = "Tea & Snacks", categoryType = "EXPENSE"))
    assertEquals(3, dao.observeCategories(uid, bid).first().size)

    // Party-wise custom item pricing CRUD
    dao.upsertPartyItemPrice(PartyItemPriceEntity(id = "pip1", userId = uid, businessId = bid, partyId = party.id, itemId = item.id, customPricePaise = 95_000L))
    assertEquals(95_000L, dao.getPartyItemPrice(party.id, item.id)?.customPricePaise)
    dao.deletePartyItemPrice("pip1")
    assertEquals(null, dao.getPartyItemPrice(party.id, item.id))

    // Serial Purchase -> IN_STOCK -> Sale -> SOLD -> Cancel restores IN_STOCK
    val purchInv = testInvoice(id = "inv_pur", partyId = party.id, partyName = party.name, voucherType = VoucherType.PURCHASE.code, number = "PU-01", grandTotalPaise = 100_000L)
    val purchLine = testLine("lp1", purchInv.id, item.id, item.name, qtyMilli = 2000L).copy(serialNumbersJson = "IMEI-101,IMEI-102")
    dao.createInvoiceAtomically(purchInv, listOf(purchLine), null)
    assertEquals("IN_STOCK", dao.getSerialByCode(item.id, "IMEI-101")?.status)
    assertEquals("IN_STOCK", dao.getSerialByCode(item.id, "IMEI-102")?.status)

    // Sales invoice redeeming 30 points and selling IMEI-101, grandTotal ₹500 -> earns 5*2 = 10 pts => 50 - 30 + 10 = 30 pts
    val saleInv = testInvoice(id = "inv_sal", partyId = party.id, partyName = party.name, voucherType = VoucherType.SALES_INVOICE.code, number = "LB-01", grandTotalPaise = 50_000L)
    val saleLine = testLine("ls1", saleInv.id, item.id, item.name, qtyMilli = 1000L).copy(serialNumbersJson = "IMEI-101")
    dao.createInvoiceAtomically(saleInv, listOf(saleLine), null, redeemedLoyaltyPoints = 30L)
    assertEquals("SOLD", dao.getSerialByCode(item.id, "IMEI-101")?.status)
    assertEquals(30L, dao.getPartyById(party.id)?.loyaltyPoints)

    dao.cancelInvoiceAtomically(saleInv.id)
    assertEquals("IN_STOCK", dao.getSerialByCode(item.id, "IMEI-101")?.status)

    // Due reminders and low stock queries for WorkManager
    val lowItem = ItemEntity(id = "it_low", userId = uid, businessId = bid, name = "USB Cable", stockQtyMilli = 1000L, lowStockAlertMilli = 2000L)
    dao.upsertItem(lowItem)
    dao.upsertPartyReminder(PartyReminderEntity(id = "r1", userId = uid, businessId = bid, partyId = party.id, partyName = party.name, title = "Collect ₹500", remindAtMs = nowMs - 1000L))
    assertEquals(1, dao.getDueReminders(nowMs).size)
    val lowList = dao.getLowStockItems()
    assertTrue(lowList.any { it.id == lowItem.id })
    assertTrue(lowList.none { it.id == item.id }) // item has 3000m > 2000m threshold
  }

  @Test
  fun `preferences localization and composition Bill of Supply rules work cleanly`() = runBlocking {
    val prefs = UserPreferences(context)
    prefs.setThermalWidthMm(58)
    prefs.setPrinterMac("AA:BB:CC:DD:EE:FF")
    prefs.setCalcSoundEnabled(false)
    assertEquals(58, prefs.thermalWidthMm.first())
    assertEquals("AA:BB:CC:DD:EE:FF", prefs.printerMac.first())
    assertEquals(false, prefs.calcSoundEnabled.first())

    listOf("en", "hi", "gu", "hig").forEach { lang ->
      val s = AppLocalization.forLang(lang)
      assertTrue(s.partiesTitle.isNotBlank() && s.createCategory.isNotBlank() && s.dateFilterCustom.isNotBlank())
    }

    val compBiz = BusinessEntity(id = bid, userId = uid, legalName = "Comp Mart", gstRegistered = true, gstRegType = "COMPOSITION")
    val regBiz = BusinessEntity(id = bid, userId = uid, legalName = "Reg Mart", gstRegistered = true, gstRegType = "REGULAR")
    val compInv = testInvoice(id = "inv_comp", number = "LB-C1", grandTotalPaise = 20_000L).copy(gstInvoice = false)
    val taxInv = testInvoice(id = "inv_tax", number = "LB-T1", grandTotalPaise = 23_600L).copy(gstInvoice = true)
    assertEquals("BILL OF SUPPLY", InvoicePdfGenerator.resolveDocumentTitle(compBiz, compInv))
    assertTrue(InvoicePdfGenerator.resolveComplianceFootnote(compBiz, compInv).contains("Composition taxable person"))
    assertEquals("TAX INVOICE", InvoicePdfGenerator.resolveDocumentTitle(regBiz, taxInv))
    assertEquals("", InvoicePdfGenerator.resolveComplianceFootnote(regBiz, taxInv))
  }
}
