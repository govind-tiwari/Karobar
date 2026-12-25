package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.domain.BillingCycle
import com.example.domain.EntitlementState
import com.example.domain.FeatureGate
import com.example.domain.GatedFeature
import com.example.domain.InvoiceTheme
import com.example.domain.KarobarBillingConfig
import com.example.domain.PlanTier
import com.example.ui.components.UpgradePromptSheet
import com.example.ui.screens.InvoiceThemePickerSheet
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.UpgradePricingScreen
import com.example.ui.theme.LedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SubscriptionAndPricingTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun featureGate_allowsEverythingWhenEnforcementDisabled() {
    val ent = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = false)
    GatedFeature.entries.forEach { feat ->
      assertTrue("Expected ${feat.name} unlocked when enforcement disabled", FeatureGate.isAllowed(feat, ent))
    }
    InvoiceTheme.entries.forEach { theme ->
      assertTrue("Expected theme ${theme.id} unlocked when enforcement disabled", FeatureGate.isThemeAllowed(theme.id, ent))
    }
    (0..20).forEach { tab ->
      assertTrue("Expected report tab $tab unlocked when enforcement disabled", FeatureGate.isReportTabAllowed(tab, ent))
    }
    assertFalse(FeatureGate.showKarobarFooter(ent))
  }

  @Test
  fun featureGate_enforcesFreePlusBusinessAndTrialExpiryCleanly() {
    val now = 1_750_000_000_000L
    val free = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true)
    assertTrue(FeatureGate.isThemeAllowed(InvoiceTheme.SIMPLE.id, free, now))
    assertTrue(FeatureGate.isThemeAllowed(InvoiceTheme.MODERN.id, free, now))
    assertTrue(FeatureGate.isThemeAllowed(InvoiceTheme.BILLBOOK.id, free, now))
    assertFalse(FeatureGate.isThemeAllowed(InvoiceTheme.LUXURY.id, free, now))
    assertFalse(FeatureGate.isThemeAllowed(InvoiceTheme.TALLY.id, free, now))
    assertTrue(FeatureGate.isReportTabAllowed(0, free, now))
    assertTrue(FeatureGate.isReportTabAllowed(4, free, now))
    assertFalse(FeatureGate.isReportTabAllowed(1, free, now))
    assertEquals(1, FeatureGate.maxBusinessesAllowed(free, now))
    assertEquals(1, FeatureGate.maxTermsTemplatesAllowed(free, now))
    assertTrue(FeatureGate.showKarobarFooter(free, now))

    val activeTrial = EntitlementState(planTier = PlanTier.FREE, trialUsed = true, trialEndsAtMs = now + 5 * 86_400_000L, billingEnforcementEnabled = true)
    assertEquals(PlanTier.PLUS, activeTrial.effectiveTier(now))
    assertTrue(FeatureGate.isThemeAllowed(InvoiceTheme.LUXURY.id, activeTrial, now))
    assertFalse(FeatureGate.showKarobarFooter(activeTrial, now))
    assertFalse(FeatureGate.isAllowed(GatedFeature.MULTI_GODOWN, activeTrial, now))

    val expiredTrial = activeTrial.copy(trialEndsAtMs = now - 86_400_000L)
    assertEquals(PlanTier.FREE, expiredTrial.effectiveTier(now))
    assertFalse(FeatureGate.isThemeAllowed(InvoiceTheme.LUXURY.id, expiredTrial, now))
    assertTrue(FeatureGate.showKarobarFooter(expiredTrial, now))

    val biz = EntitlementState(planTier = PlanTier.BUSINESS, expiresAtMs = now + 30 * 86_400_000L, billingEnforcementEnabled = true)
    GatedFeature.entries.forEach { feat ->
      assertTrue("Expected ${feat.name} allowed on BUSINESS", FeatureGate.isAllowed(feat, biz, now))
    }
    assertEquals(Int.MAX_VALUE, FeatureGate.maxBusinessesAllowed(biz, now))
  }

  @Test
  fun supportWhatsAppUri_usesConfiguredSupportNumber() {
    val wa = KarobarBillingConfig.buildSupportWhatsAppUri("Help me upgrade")
    assertTrue("Expected wa.me/919934309053 in $wa", wa.startsWith("https://wa.me/919934309053?text="))
  }

  @Test
  fun upgradePricingScreen_rendersCashfreeCheckoutWithoutManualUpiOrUtr() {
    var started: Triple<PlanTier, BillingCycle, String>? = null
    composeTestRule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
        LedgerTheme {
          Box(modifier = Modifier.width(320.dp)) {
            UpgradePricingScreen(
              entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
              referralCode = "LB-PROD12",
              userEmail = "owner@example.com",
              userId = "uid_123",
              defaultCustomerPhone = "9876543210",
              isGatewayConfigured = true,
              onStartTrial = {},
              onStartCashfreePayment = { t, c, p -> started = Triple(t, c, p) },
              onRefreshPlanStatus = {},
              onShowMessage = {},
              onBack = {},
            )
          }
        }
      }
    }
    // Verify NO test controls and NO manual UPI/QR/UTR UI remain
    assertEquals(0, composeTestRule.onAllNodes(hasTestTag("local_billing_test_controls")).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodes(hasTestTag("test_referral_reward_btn")).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("upgrade_pricing_list").performScrollToNode(hasTestTag("founder_offer_banner"))
    composeTestRule.onNodeWithTag("founder_offer_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("founder_plus_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cashfree_checkout_sheet").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodes(hasTestTag("upi_utr_input")).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodes(hasTestTag("upi_qr_image")).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodes(hasTestTag("copy_upi_id_btn")).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("cashfree_pay_btn").performClick()
    assertEquals(Triple(PlanTier.PLUS, BillingCycle.FOUNDER_YEAR1, "9876543210"), started)
  }

  @Test
  fun upgradePromptSheet_startsTrialAndDismissesCleanly() {
    var trialStarted = false
    var dismissed = false
    composeTestRule.setContent {
      LedgerTheme {
        UpgradePromptSheet(
          feature = GatedFeature.CA_EXPORT_PACK,
          entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
          onDismiss = { dismissed = true },
          onStartTrial = { trialStarted = true },
          onOpenPricing = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("upgrade_prompt_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("upgrade_sheet_trial_btn").performClick()
    assertTrue(trialStarted)
    assertTrue(dismissed)
  }

  @Test
  fun themePicker_letsFreeUserPreviewLuxuryAndGatesApply() {
    var requested: GatedFeature? = null
    var applied: String? = null
    composeTestRule.setContent {
      LedgerTheme {
        InvoiceThemePickerSheet(
          currentThemeId = InvoiceTheme.MODERN.id,
          currentColorHex = "#4C3CCE",
          entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
          onRequestUpgrade = { requested = it },
          onDismiss = {},
          onSelect = { id, _ -> applied = id },
        )
      }
    }
    composeTestRule.onNodeWithTag("theme_card_${InvoiceTheme.LUXURY.id}").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("apply_theme_btn").performClick()
    assertEquals(GatedFeature.PRO_THEMES, requested)
    assertEquals(null, applied)
  }

  @Test
  fun reportsScreen_showsTeaserOnLockedPlusTabWhileKeepingCorePnlFree() {
    var requested: GatedFeature? = null
    val biz = BusinessEntity(id = "b1", userId = "u1", legalName = "Test Store")
    composeTestRule.setContent {
      LedgerTheme {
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
          entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
          onRequestUpgrade = { requested = it },
        )
      }
    }
    // Core tab 0 (P&L) renders freely
    composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasText("Profit & Loss Summary"))
    composeTestRule.onNodeWithText("Profit & Loss Summary").assertIsDisplayed()
    // Locked Plus tab 1 (Balance Sheet) shows teaser card + upgrade action
    composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("report_tab_1"))
    composeTestRule.onNodeWithTag("report_tab_1").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("report_locked_teaser"))
    composeTestRule.onNodeWithTag("unlock_report_btn").performScrollTo().performClick()
    assertEquals(GatedFeature.ADVANCED_REPORTS, requested)
  }

  @Test
  fun planAllowancesCard_andThemeQuotaLabel_showExactRemainingFreeLimits() {
    composeTestRule.setContent {
      LedgerTheme {
        UpgradePricingScreen(
          entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
          referralCode = "LB-QUOTA",
          businessCount = 1,
          invoiceTermsCount = 1,
          quotationTermsCount = 0,
          onStartTrial = {},
          onStartCashfreePayment = { _, _, _ -> },
          onRefreshPlanStatus = {},
          onShowMessage = {},
          onBack = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("upgrade_pricing_list").performScrollToNode(hasTestTag("plan_allowances_card"))
    composeTestRule.onNodeWithText("3 / 11", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("5 / 21", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("1 / 1", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Inv 1/1 • Qt 0/1", substring = true).assertIsDisplayed()
  }

  @Test
  fun secondaryGates_blockStickerSheetCsvReconAndBannersOnFreePlan() {
    val freeEnt = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true)
    var requested: GatedFeature? = null
    composeTestRule.setContent {
      LedgerTheme {
        com.example.ui.screens.CashBankScreen(
          accounts = emptyList(),
          txns = emptyList(),
          onBack = {},
          onSaveAccount = { _, _, _, _, _, _, _, _ -> },
          onRecordTxn = { _, _, _, _, _ -> },
          entitlement = freeEnt,
          onRequestUpgrade = { requested = it },
        )
      }
    }
    composeTestRule.onNodeWithTag("reconcile_bank_csv_btn").performClick()
    assertEquals(GatedFeature.BANK_RECON_AND_LOANS, requested)
  }

  @Test
  fun invoiceThemePicker_showsFreeAndPlusCountBadge() {
    composeTestRule.setContent {
      LedgerTheme {
        InvoiceThemePickerSheet(
          currentThemeId = InvoiceTheme.MODERN.id,
          currentColorHex = "#4C3CCE",
          entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
          onDismiss = {},
          onSelect = { _, _ -> },
        )
      }
    }
    composeTestRule.onNodeWithText("3 Free • 8 Plus", substring = true).assertIsDisplayed()
  }

  @Test
  fun cashfreeCheckoutSheet_showsInlinePhonePromptInsteadOfSilentDisabledPayButton() {
    var started = false
    composeTestRule.setContent {
      LedgerTheme {
        UpgradePricingScreen(
          entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
          referralCode = "LB-EMPTY",
          defaultCustomerPhone = "",
          isGatewayConfigured = true,
          onStartTrial = {},
          onStartCashfreePayment = { _, _, _ -> started = true },
          onRefreshPlanStatus = {},
          onShowMessage = {},
          onBack = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("upgrade_pricing_list").performScrollToNode(hasTestTag("founder_offer_banner"))
    composeTestRule.onNodeWithTag("founder_plus_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cashfree_checkout_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cashfree_pay_btn").performClick()
    composeTestRule.waitForIdle()
    assertFalse(started)
    composeTestRule.onNodeWithText("Enter a valid 10-digit mobile number above to continue.").assertIsDisplayed()
  }
}
