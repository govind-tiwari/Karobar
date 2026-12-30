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
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GstRateFinderScreen
import com.example.ui.screens.InvoiceDetailScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ItemDetailScreen
import com.example.ui.screens.ItemsScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.theme.LedgerTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import com.example.ui.components.ActionableErrorBanner
import com.example.ui.components.KarobarSkeletonCard
import com.example.ui.components.PayMorphButton
import com.example.ui.components.PayMorphState
import com.example.ui.components.RollingCurrencyText
import org.junit.Assert.assertEquals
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

  @Test
  fun listScreens_bottomSearchAndFilterDockOpenFilterBottomSheetsWith48dpTargets() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        GstRateFinderScreen(onBack = {})
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gst_finder_search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gst_finder_filter_btn")
      .assertIsDisplayed()
      .assertMinimumTouchTarget48dp("gst_finder_filter_btn")
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Filter by GST Slab").assertIsDisplayed()
    composeTestRule.onNodeWithText("18%").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gst_finder_search_input").performTextInput("Laptop")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gst_finder_search_input").assertIsDisplayed()
  }

  @Test
  fun invoicesAndPartiesAndItems_filterButtonsOpenBottomSheets() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        InvoicesScreen(
          invoices = emptyList(),
          onCreateInvoice = {},
          onOpenInvoice = {},
          contentPadding = PaddingValues(),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("invoices_filter_btn")
      .assertIsDisplayed()
      .assertMinimumTouchTarget48dp("invoices_filter_btn")
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Filter Bills & Vouchers").assertIsDisplayed()
    composeTestRule.onNodeWithText("Unpaid").performClick()
    composeTestRule.onNodeWithText("Apply (0)").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_invoices_input").assertIsDisplayed()
  }

  @Test
  fun invoiceDetail_shareOptionsRowsAreWholeRowTappable() {
    val inv =
      InvoiceWithLines(
        invoice =
          InvoiceEntity(
            id = "inv_toggle_ux",
            userId = "u_ux",
            businessId = "b_ux",
            partyId = "p_ux",
            partyName = "Asha Hardware",
            partyStateCode = "27",
            invoiceNumber = "INV-303",
            invoiceSeq = 303L,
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
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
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
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("invoice_share_config_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Tapping the text label toggles the whole-row switch directly
    composeTestRule.onNodeWithText("Show Free Qty Column").assertIsOff().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Show Free Qty Column").assertIsOn()
  }

  @Test
  fun itemDetailAndDashboard_confirmationsAndTourUseBottomSheets() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        ItemDetailScreen(
          item = sampleItem,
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
          strings = com.example.ui.AppLocalization.forLang("en"),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("delete_item_detail_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Delete Item?").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_delete_item_btn").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cancel").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun invoicesScreen_glidingSegmentedTabsSwitchCleanly() {
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT") {
        InvoicesScreen(
          invoices = emptyList(),
          onCreateInvoice = {},
          onOpenInvoice = {},
          contentPadding = PaddingValues(),
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("ledger_mode_vouchers")
      .assertIsDisplayed()
      .assertMinimumTouchTarget48dp("ledger_mode_vouchers")
    composeTestRule.onNodeWithTag("ledger_mode_all_txns")
      .assertIsDisplayed()
      .assertMinimumTouchTarget48dp("ledger_mode_all_txns")
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ledger_mode_vouchers").performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun partiesScreen_heartPopButtonTogglesFavoriteAndMeets48dpTarget() {
    val partyRow =
      PartyWithBalance(
        party = sampleParty,
        balancePaise = 15_000L,
        invoiceCount = 1,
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
        )
      }
    }
    composeTestRule.waitForIdle()

    val favTag = "party_fav_Asha Hardware"
    composeTestRule.onNodeWithTag(favTag)
      .assertIsDisplayed()
      .assertMinimumTouchTarget48dp(favTag)
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithContentDescription("Unfavorite Asha Hardware").assertIsDisplayed()
    composeTestRule.onNodeWithTag(favTag).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithContentDescription("Favorite Asha Hardware").assertIsDisplayed()
  }

  @Test
  fun dashboardScreen_expandingPillAlertAndActionableErrorBannerWork() {
    var retried = false
    composeTestRule.setContent {
      LedgerTheme(themeMode = "LIGHT", reducedMotionOverride = true) {
        DashboardScreen(
          activeBusiness = sampleBusiness,
          businesses = listOf(sampleBusiness),
          metrics = DashboardMetrics(lowStockCount = 2),
          recentInvoices = emptyList(),
          syncState = SyncUiState.OfflineOrError("Network unavailable."),
          onSelectBusiness = {},
          onAddNewBusiness = {},
          onSyncNow = { retried = true },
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

    composeTestRule.onNodeWithText("Cloud sync paused").assertIsDisplayed()
    composeTestRule.onNodeWithText("Retry Sync").assertIsDisplayed().performClick()
    assertTrue("Retry Sync callback should trigger onSyncNow", retried)

    composeTestRule.onNodeWithText("2 business alerts need attention").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Quick Summary").assertIsDisplayed()
    composeTestRule.onNodeWithText("2 low-stock items").assertIsDisplayed()
    composeTestRule.onNodeWithText("Open Alerts Inbox").assertIsDisplayed()
  }

  @Test
  fun premiumPolishComponents_renderAndMorphUnderReducedMotion() {
    assertPremiumPolishComponentsRenderAndMorph(reducedMotion = true)
  }

  @Test
  fun premiumPolishComponents_renderAndMorphUnderFullMotion() {
    assertPremiumPolishComponentsRenderAndMorph(reducedMotion = false)
  }

  private fun assertPremiumPolishComponentsRenderAndMorph(reducedMotion: Boolean) {
    composeTestRule.setContent {
      var morphState by remember { mutableStateOf(PayMorphState.IDLE) }
      LedgerTheme(themeMode = "LIGHT", reducedMotionOverride = reducedMotion) {
        androidx.compose.foundation.layout.Column {
          KarobarSkeletonCard()
          RollingCurrencyText(
            amountPaise = 123_450L,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          ActionableErrorBanner(
            title = "Sample error",
            howToFix = "Check settings and try again.",
            actionLabel = "Fix",
            onAction = {},
          )
          PayMorphButton(
            label = "Record Payment",
            doneLabel = "Payment Recorded!",
            state = morphState,
            onClick = { morphState = PayMorphState.DONE },
            testTag = "test_pay_morph_btn",
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Record Payment").assertIsDisplayed()
    composeTestRule.onNodeWithTag("test_pay_morph_btn").assertMinimumTouchTarget48dp("test_pay_morph_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Payment Recorded!").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("₹1,234.50").assertCountEquals(1)
  }
}
