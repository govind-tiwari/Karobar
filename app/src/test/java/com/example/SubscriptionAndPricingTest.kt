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
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.domain.BillingCycle
import com.example.domain.EntitlementState
import com.example.domain.FeatureGate
import com.example.domain.GatedFeature
import com.example.domain.InvoiceTheme
import com.example.domain.KarobarUpiConfig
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
  fun upiAndSupportUris_useConfiguredPersonalUpiAndWhatsAppNumber() {
    val uri = KarobarUpiConfig.buildSubscriptionUpiUri(PlanTier.PLUS, BillingCycle.ANNUAL, 299, "KB-12345")
    assertTrue("Expected pa=mujhepaisachaiye@ybl in $uri", uri.contains("pa=mujhepaisachaiye%40ybl") || uri.contains("pa=mujhepaisachaiye@ybl"))
    assertTrue("Expected pn=Karobar in $uri", uri.contains("pn=Karobar"))
    assertTrue("Expected am=299.00 in $uri", uri.contains("am=299.00"))
    assertTrue("Expected cu=INR in $uri", uri.contains("cu=INR"))

    val wa = KarobarUpiConfig.buildSupportWhatsAppUri("Help me upgrade")
    assertTrue("Expected wa.me/919934309053 in $wa", wa.startsWith("https://wa.me/919934309053?text="))
  }

  @Test
  fun upgradePricingScreen_rendersOnNarrowPhoneAndCompletesLocalUpiUnlock() {
    var unlocked: Triple<PlanTier, BillingCycle, String>? = null
    composeTestRule.setContent {
      CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
        LedgerTheme {
          Box(modifier = Modifier.width(320.dp)) {
            UpgradePricingScreen(
              entitlement = EntitlementState(planTier = PlanTier.FREE, billingEnforcementEnabled = true),
              referralCode = "LB-TEST12",
              onStartTrial = {},
              onActivateLocalUpiPlan = { t, c, u -> unlocked = Triple(t, c, u) },
              onRedeemReferralTest = {},
              onToggleEnforcement = {},
              onSimulateExpiredTrial = {},
              onResetToFree = {},
              onShowMessage = {},
              onBack = {},
            )
          }
        }
      }
    }
    composeTestRule.onNodeWithTag("founder_offer_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("founder_plus_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("upi_checkout_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText("mujhepaisachaiye@ybl", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_local_unlock_btn").performClick()
    assertEquals(Triple(PlanTier.PLUS, BillingCycle.FOUNDER_YEAR1, unlocked?.third), unlocked)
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
    composeTestRule.onNodeWithTag("theme_card_${InvoiceTheme.LUXURY.id}").performClick()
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
    composeTestRule.onNodeWithText("Profit & Loss Summary").assertIsDisplayed()
    // Locked Plus tab 1 (Balance Sheet) shows teaser card + upgrade action
    composeTestRule.onNodeWithTag("report_tab_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("report_locked_teaser"))
    composeTestRule.onNodeWithTag("unlock_report_btn").performClick()
    assertEquals(GatedFeature.ADVANCED_REPORTS, requested)
  }
}
