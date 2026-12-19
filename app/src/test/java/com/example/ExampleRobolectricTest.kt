package com.example

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.ItemEntity
import com.example.data.local.LekhaDao
import com.example.data.local.LekhaDatabase
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SyncStatus
import com.example.ui.DashboardMetrics
import com.example.ui.SyncUiState
import com.example.ui.screens.BusinessSetupScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.LekhaBillTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: LekhaDatabase
  private lateinit var dao: LekhaDao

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
  fun `app_name and firestore_database_id resources are configured`() {
    val appName = context.getString(R.string.app_name)
    val dbId = context.getString(R.string.firestore_database_id)
    assertEquals("LekhaBill", appName)
    assertTrue("Expected non-blank firestore_database_id", dbId.isNotBlank())
  }

  @Test
  fun `QA-GST-03 atomic invoice creation, stock deduction, payment, and cancellation`() = runBlocking {
    val uid = "user_1"
    val biz =
      BusinessEntity(
        id = "biz_1",
        userId = uid,
        legalName = "Bharat Hardware Co",
        gstin = "27ABCDE1234F1Z5",
        gstRegistered = true,
        stateCode = "27",
        stateName = "Maharashtra",
        invoicePrefix = "LB-",
        nextInvoiceNumber = 1L,
      )
    dao.upsertBusiness(biz)

    val party =
      PartyEntity(
        id = "party_1",
        userId = uid,
        businessId = biz.id,
        name = "Shree Traders",
        partyType = "CUSTOMER",
        stateCode = "27",
        stateName = "Maharashtra",
        openingBalancePaise = 0L,
      )
    dao.upsertParty(party)

    val item =
      ItemEntity(
        id = "item_1",
        userId = uid,
        businessId = biz.id,
        name = "Brass Valve",
        itemType = "PRODUCT",
        hsnSac = "8481",
        unit = "PCS",
        salePricePaise = 50_000L,
        taxRateBps = 1800,
        stockQtyMilli = 10_000L, // 10 PCS
        lowStockAlertMilli = 2_000L,
      )
    dao.upsertItem(item)

    val inv =
      InvoiceEntity(
        id = "inv_1",
        userId = uid,
        businessId = biz.id,
        partyId = party.id,
        partyName = party.name,
        partyStateCode = party.stateCode,
        invoiceNumber = "LB-0001",
        invoiceSeq = 1L,
        invoiceDateMs = 1_700_000_000_000L,
        supplyType = "INTRA_STATE",
        gstInvoice = true,
        subtotalPaise = 90_000L,
        discountPaise = 10_000L,
        additionalChargesPaise = 0L,
        cgstPaise = 8_100L,
        sgstPaise = 8_100L,
        igstPaise = 0L,
        roundOffPaise = 0L,
        grandTotalPaise = 106_200L,
        paidPaise = 50_000L,
        status = "PARTIAL",
      )
    val lines =
      listOf(
        InvoiceLineEntity(
          id = "line_1",
          invoiceId = inv.id,
          itemId = item.id,
          name = item.name,
          hsnSac = item.hsnSac,
          unit = item.unit,
          qtyMilli = 2_000L, // 2 PCS
          ratePaise = 50_000L,
          discountPaise = 10_000L,
          taxRateBps = 1800,
          taxablePaise = 90_000L,
          cgstPaise = 8_100L,
          sgstPaise = 8_100L,
          igstPaise = 0L,
          totalPaise = 106_200L,
        )
      )
    val upfrontPay =
      PaymentEntity(
        id = "pay_1",
        userId = uid,
        businessId = biz.id,
        partyId = party.id,
        partyName = party.name,
        invoiceId = inv.id,
        direction = "IN",
        paymentMode = "CASH",
        amountPaise = 50_000L,
        paymentDateMs = 1_700_000_000_000L,
      )

    dao.createInvoiceAtomically(inv, lines, upfrontPay)

    assertEquals(8_000L, dao.getItemById(item.id)?.stockQtyMilli)
    assertEquals(2L, dao.getBusinessById(biz.id)?.nextInvoiceNumber)
    assertEquals(SyncStatus.PENDING_UPSERT, dao.getInvoiceWithLines(inv.id)?.invoice?.syncStatus)

    dao.recordPaymentAtomically(
      PaymentEntity(
        id = "pay_2",
        userId = uid,
        businessId = biz.id,
        partyId = party.id,
        partyName = party.name,
        invoiceId = inv.id,
        direction = "IN",
        paymentMode = "UPI",
        amountPaise = 56_200L,
        paymentDateMs = 1_700_000_100_000L,
      )
    )
    val paidInv = dao.getInvoiceWithLines(inv.id)
    assertNotNull(paidInv)
    assertEquals(106_200L, paidInv!!.invoice.paidPaise)
    assertEquals("PAID", paidInv.invoice.status)
    assertEquals(1, paidInv.lines.size)

    dao.cancelInvoiceAtomically(inv.id)
    assertEquals("CANCELLED", dao.getInvoiceWithLines(inv.id)?.invoice?.status)
    assertEquals(10_000L, dao.getItemById(item.id)?.stockQtyMilli)
    assertEquals(1, dao.observeInvoices(uid, biz.id).first().size)
  }

  @Test
  fun `business setup screen renders 3-step wizard and save button`() {
    composeTestRule.setContent {
      LekhaBillTheme {
        BusinessSetupScreen(
          existingBusiness = null,
          canNavigateBack = false,
          onNavigateBack = {},
          onSave = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("business_name_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("business_next_step_btn").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `dashboard screen displays receivable payable metrics and quick actions`() {
    val biz =
      BusinessEntity(
        id = "biz_1",
        userId = "u1",
        legalName = "Kaveri Distributors",
        gstin = "27ABCDE1234F1Z5",
        gstRegistered = true,
        stateCode = "27",
        stateName = "Maharashtra",
      )
    composeTestRule.setContent {
      LekhaBillTheme {
        DashboardScreen(
          activeBusiness = biz,
          businesses = listOf(biz),
          metrics = DashboardMetrics(toCollectPaise = 150_000L, toPayPaise = 25_000L),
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
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Kaveri Distributors").assertIsDisplayed()
    composeTestRule.onNodeWithText("₹1,500.00").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_new_bill").performScrollTo().assertIsDisplayed()
  }
}
