package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.ui.DashboardMetrics
import com.example.ui.PartyWithBalance
import com.example.ui.SyncUiState
import com.example.ui.screens.CreateInvoiceScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InvoiceDetailScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ItemsScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.theme.LedgerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiUxAuditVerificationTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val sampleBusiness =
    BusinessEntity(
      id = "b_ux",
      userId = "u_ux",
      legalName = "Navrang Electricals",
      gstin = "27ABCDE1234F1Z5",
      gstRegistered = true,
      stateCode = "27",
      stateName = "Maharashtra",
    )

  private val sampleParty =
    PartyEntity(
      id = "p_ux",
      userId = "u_ux",
      businessId = "b_ux",
      name = "Asha Hardware",
      phone = "9876543210",
      partyType = "CUSTOMER",
      stateCode = "27",
      stateName = "Maharashtra",
    )

  private val sampleItem =
    ItemEntity(
      id = "i_ux",
      userId = "u_ux",
      businessId = "b_ux",
      name = "LED Floodlight 50W",
      itemType = "PRODUCT",
      hsnSac = "9405",
      unit = "PCS",
      salePricePaise = 100_000L, // ₹1,000
      taxRateBps = 1800,
      stockQtyMilli = 12_000L,
      lowStockAlertMilli = 2_000L,
    )

  private fun SemanticsNodeInteraction.assertMinimumTouchTarget48dp(label: String): SemanticsNodeInteraction = apply {
    val bounds = getUnclippedBoundsInRoot()
    val widthDp = bounds.right - bounds.left
    val heightDp = bounds.bottom - bounds.top
    assertTrue(
      "$label width ${widthDp.value}dp must be >= 48dp",
      widthDp.value >= 47.5f,
    )
    assertTrue(
      "$label height ${heightDp.value}dp must be >= 48dp",
      heightDp.value >= 47.5f,
    )
  }

  @Test
  fun dashboardScreen_primaryControlsMeet48dpTouchTargets_andReducedMotionExpandsCleanly() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT", reducedMotionOverride = true) {
        DashboardScreen(
          activeBusiness = sampleBusiness,
          businesses = listOf(sampleBusiness),
          metrics = DashboardMetrics(toCollectPaise = 250_000L, toPayPaise = 50_000L),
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

    composeTestRule.onNodeWithTag("business_switcher_button").assertIsDisplayed().assertMinimumTouchTarget48dp("business_switcher_button")
    composeTestRule.onNodeWithTag("dashboard_quick_tour_btn").assertIsDisplayed().assertMinimumTouchTarget48dp("dashboard_quick_tour_btn")
    composeTestRule.onNodeWithTag("dashboard_alerts_bell_btn").assertIsDisplayed().assertMinimumTouchTarget48dp("dashboard_alerts_bell_btn")

    composeTestRule.onNodeWithTag("toggle_more_metrics_btn").performScrollTo().assertMinimumTouchTarget48dp("toggle_more_metrics_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("five_cta_toggle"))
    composeTestRule.onNodeWithTag("five_cta_toggle").assertIsDisplayed().assertMinimumTouchTarget48dp("five_cta_toggle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("five_cta_toggle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("quick_new_bill"))
    composeTestRule.onNodeWithTag("quick_new_bill").assertIsDisplayed()
  }

  @Test
  fun itemsScreen_showsClearFiltersRecovery_whenSearchMatchesNothing() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ItemsScreen(
          items = listOf(sampleItem),
          onConsumeInitialFlags = {},
          onSaveItem = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onAdjustStock = { _, _ -> },
          onDeleteItem = {},
          contentPadding = PaddingValues(),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("LED Floodlight 50W").assertIsDisplayed()

    composeTestRule.onNodeWithTag("search_items_input").performTextInput("zz_nonexistent_sku")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("No matching items").assertIsDisplayed()
    composeTestRule.onNodeWithText("Clear Filters").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("LED Floodlight 50W").assertIsDisplayed()
  }

  @Test
  fun invoicesScreen_exposesBottomCreateFab_unifiedSearchAndClearFilters() {
    val inv =
      InvoiceWithLines(
        invoice =
          InvoiceEntity(
            id = "inv_ux_1",
            userId = "u_ux",
            businessId = "b_ux",
            partyId = "p_ux",
            partyName = "Asha Hardware",
            partyStateCode = "27",
            invoiceNumber = "INV-101",
            invoiceSeq = 101L,
            invoiceDateMs = 1_700_000_000_000L,
            supplyType = "INTRA_STATE",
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
          ),
        lines = emptyList(),
      )

    var createClicked = false
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        InvoicesScreen(
          invoices = listOf(inv),
          onCreateInvoice = { createClicked = true },
          onOpenInvoice = {},
          contentPadding = PaddingValues(),
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("create_invoice_fab").assertIsDisplayed().assertMinimumTouchTarget48dp("create_invoice_fab")
    composeTestRule.onNodeWithTag("search_invoices_input").performTextInput("nomatch_xyz")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Clear Filters").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("invoice_row_INV-101").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("create_invoice_fab").performClick()
    assertTrue(createClicked)
  }

  @Test
  fun partiesScreen_quickRemindButtonMeets48dpHeight() {
    val partyRow =
      PartyWithBalance(
        party = sampleParty,
        balancePaise = 42_500L,
        invoiceCount = 2,
      )
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        PartiesScreen(
          parties = listOf(partyRow),
          defaultStateCode = "27",
          openAddSheetInitially = false,
          onConsumeInitialAddSheet = {},
          onOpenPartyDetail = {},
          onSaveParty = { _, _, _, _, _, _, _, _, _, _ -> },
          contentPadding = PaddingValues(),
          onSendQuickReminder = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("party_quick_remind_Asha Hardware").assertIsDisplayed()
    val bounds = composeTestRule.onNodeWithTag("party_quick_remind_Asha Hardware").getUnclippedBoundsInRoot()
    val heightDp = bounds.bottom - bounds.top
    assertTrue("Quick remind height ${heightDp.value}dp must be >= 48dp", heightDp.value >= 47.5f)
  }

  @Test
  fun createInvoice_lineItemSheetShowsInlineErrorAndLiveGstTotal() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        CreateInvoiceScreen(
          business = sampleBusiness,
          parties = listOf(sampleParty),
          items = listOf(sampleItem),
          onBack = {},
          onQuickCreateParty = { _, _, _, _, _, _, _, _, _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("add_line_item_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Confirm initially disabled while item name is empty
    composeTestRule.onNodeWithTag("confirm_add_line_btn").assertIsNotEnabled()

    // Touch and clear name triggers inline error guidance
    composeTestRule.onNodeWithTag("line_item_name_input").performTextInput("Wire")
    composeTestRule.onNodeWithTag("line_item_name_input").performTextReplacement("")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Enter an item name or pick one from the catalogue above").assertIsDisplayed()

    // Pick valid item and rate; live preview bar calculates GST total and enables confirm button
    composeTestRule.onNodeWithTag("line_item_name_input").performTextReplacement("Copper Cable")
    composeTestRule.onNodeWithTag("line_item_qty_input").performTextReplacement("2")
    composeTestRule.onNodeWithTag("line_item_rate_input").performTextReplacement("500")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("line_preview_total_bar").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("₹1,180.00").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_add_line_btn").performScrollTo().assertIsEnabled()
  }

  @Test
  fun invoiceDetailScreen_rendersActionHierarchyOn320dpNarrowViewportWith135FontScale() {
    val inv =
      InvoiceWithLines(
        invoice =
          InvoiceEntity(
            id = "inv_detail_ux",
            userId = "u_ux",
            businessId = "b_ux",
            partyId = "p_ux",
            partyName = "Asha Hardware",
            partyStateCode = "27",
            invoiceNumber = "INV-202",
            invoiceSeq = 202L,
            invoiceDateMs = 1_700_000_000_000L,
            supplyType = "INTRA_STATE",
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
          ),
        lines =
          listOf(
            InvoiceLineEntity(
              id = "line_ux_1",
              invoiceId = "inv_detail_ux",
              itemId = "i_ux",
              name = "LED Floodlight 50W",
              hsnSac = "9405",
              unit = "PCS",
              qtyMilli = 1_000L,
              ratePaise = 100_000L,
              discountPaise = 0L,
              taxRateBps = 1800,
              taxablePaise = 100_000L,
              cgstPaise = 9_000L,
              sgstPaise = 9_000L,
              igstPaise = 0L,
              totalPaise = 118_000L,
            ),
          ),
      )

    composeTestRule.setContent {
      val baseDensity = LocalDensity.current
      CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.35f)) {
        Box(modifier = Modifier.width(320.dp)) {
          LedgerTheme(themeMode = "DARK") {
            InvoiceDetailScreen(
              business = sampleBusiness,
              party = sampleParty,
              invoiceWithLines = inv,
              onBack = {},
              onRecordPayment = { _, _, _, _, _, _, _ -> },
              onCancelInvoice = {},
              onShowMessage = {},
            )
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("record_invoice_payment_btn").performScrollTo().assertIsDisplayed()
    val payBounds = composeTestRule.onNodeWithTag("record_invoice_payment_btn").getUnclippedBoundsInRoot()
    assertTrue("Receive payment height must be >= 48dp", (payBounds.bottom - payBounds.top).value >= 47.5f)

    composeTestRule.onNodeWithTag("view_invoice_pdf_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("share_invoice_pdf_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("invoice_whatsapp_share_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("invoice_share_config_btn").performScrollTo().assertIsDisplayed()
  }
}
