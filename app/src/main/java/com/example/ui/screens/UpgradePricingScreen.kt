package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.billing.CashfreeCheckoutStatus
import com.example.domain.BillingCycle
import com.example.domain.EntitlementState
import com.example.domain.KarobarBillingConfig
import com.example.domain.KarobarPricingCatalog
import com.example.domain.PlanOffer
import com.example.domain.PlanTier
import com.example.ui.AppStrings
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.openKarobarSupportWhatsApp
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpgradePricingScreen(
  entitlement: EntitlementState,
  referralCode: String,
  userEmail: String = "",
  userId: String = "",
  defaultCustomerPhone: String = "",
  businessCount: Int = 1,
  invoiceTermsCount: Int = 0,
  quotationTermsCount: Int = 0,
  initialFocusTier: PlanTier = PlanTier.PLUS,
  checkoutStatus: CashfreeCheckoutStatus = CashfreeCheckoutStatus.Idle,
  isGatewayConfigured: Boolean = true,
  onStartTrial: () -> Unit,
  onStartCashfreePayment: (PlanTier, BillingCycle, String) -> Unit,
  onRecheckPayment: () -> Unit = {},
  onDismissCheckout: () -> Unit = {},
  onRefreshPlanStatus: () -> Unit,
  onShowMessage: (String) -> Unit,
  onBack: () -> Unit,
  strings: AppStrings? = null,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  var selectedCycleId by rememberSaveable { mutableStateOf(BillingCycle.ANNUAL.id) }
  val selectedCycle = BillingCycle.fromId(selectedCycleId)
  var showComparison by rememberSaveable { mutableStateOf(false) }
  var checkoutTierName by rememberSaveable { mutableStateOf<String?>(null) }
  var checkoutCycleId by rememberSaveable { mutableStateOf<String?>(null) }
  val checkoutOffer = if (checkoutTierName != null && checkoutCycleId != null) {
    KarobarPricingCatalog.offerFor(PlanTier.fromCode(checkoutTierName), BillingCycle.fromId(checkoutCycleId))
  } else {
    null
  }
  val setCheckoutOffer: (PlanOffer?) -> Unit = { offer ->
    checkoutTierName = offer?.tier?.name
    checkoutCycleId = offer?.cycle?.id
  }
  val activeTier = entitlement.effectiveTier()
  var selectedTierName by rememberSaveable(initialFocusTier, activeTier) {
    mutableStateOf(
      if (activeTier == PlanTier.BUSINESS && entitlement.isPaidPlanActive()) {
        PlanTier.BUSINESS.name
      } else {
        initialFocusTier.name
      }
    )
  }
  val selectedTier = PlanTier.fromCode(selectedTierName)
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(strings?.pricingTitle ?: "Plans & Pricing", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings?.backLabel ?: "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("upgrade_pricing_list"),
      contentPadding = PaddingValues(
        top = innerPadding.calculateTopPadding() + 8.dp,
        bottom = innerPadding.calculateBottomPadding() + 36.dp,
        start = 16.dp,
        end = 16.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Hero value banner + current plan status
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
              Text(
                "Professional GST Billing. Lowest Price in India.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.weight(1f),
              )
            }
            Text(
              "No ads • Zero data lock-in • Export backups free forever",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
            )
            val currentFmt = strings?.pricingCurrentPlan ?: "Current: %s"
            val statusText = when {
              !entitlement.billingEnforcementEnabled -> String.format(currentFmt, "Early Access (All Features Unlocked)")
              entitlement.isPaidPlanActive() -> {
                val exp = if (entitlement.expiresAtMs > 0L) " • Valid till ${dateFmt.format(Date(entitlement.expiresAtMs))}" else ""
                String.format(currentFmt, "${entitlement.planTier.displayName}$exp")
              }
              entitlement.isTrialActive() -> String.format(currentFmt, "14-Day Plus Trial (${entitlement.trialDaysRemaining()} day${if (entitlement.trialDaysRemaining() == 1) "" else "s"} left)")
              else -> String.format(currentFmt, "Free Forever")
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Surface(
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = statusText,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
              IconButton(
                onClick = onRefreshPlanStatus,
                modifier = Modifier.testTag("refresh_plan_status_btn"),
              ) {
                Icon(
                  Icons.Filled.Refresh,
                  contentDescription = "Refresh plan status",
                  tint = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
          }
        }
      }

      // Live Plan Allowances Card (shows exact remaining limits at a glance)
      item {
        val unlockedThemes = if (com.example.domain.FeatureGate.isThemeAllowed(com.example.domain.InvoiceTheme.LUXURY.id, entitlement)) 11 else 3
        val unlockedReports = if (com.example.domain.FeatureGate.isReportTabAllowed(1, entitlement)) 21 else 5
        val maxBiz = com.example.domain.FeatureGate.maxBusinessesAllowed(entitlement)
        val bizCapLabel = if (maxBiz == Int.MAX_VALUE) "Unlimited" else maxBiz.toString()
        val maxTerms = com.example.domain.FeatureGate.maxTermsTemplatesAllowed(entitlement)
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("plan_allowances_card")) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              strings?.pricingAllowances?.let { String.format(it, activeTier.displayName) }
                ?: "Your Plan Allowances (${activeTier.displayName})",
              style = MaterialTheme.typography.titleMedium,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              AllowanceChip("PDF Themes", "$unlockedThemes / 11", Modifier.weight(1f))
              AllowanceChip("Reports", "$unlockedReports / 21", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              AllowanceChip("Businesses", "$businessCount / $bizCapLabel", Modifier.weight(1f))
              AllowanceChip("Terms", "Inv $invoiceTermsCount/$maxTerms • Qt $quotationTermsCount/$maxTerms", Modifier.weight(1f))
            }
            Text(
              "Unlimited invoices, quotations, parties, items & manual JSON/CSV backups on every plan.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Honest Founder's Launch Offer Banner
      if (entitlement.isFounderEligible) {
        item {
          Surface(
            color = ledgerColors.gstContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ledgerColors.gstBadge.copy(alpha = 0.4f)),
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("founder_offer_banner"),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("FOUNDER OFFER", ledgerColors.gstBadge, MaterialTheme.colorScheme.onPrimary)
                Text(
                  "Limited Founder Offer",
                  style = MaterialTheme.typography.labelMedium,
                  color = ledgerColors.onGstContainer,
                )
              }
              Text(
                "Lock Year 1 at ₹99 (Plus) or ₹299 (Business) — one-time payment (UPI, Card, NetBanking or Wallet), no autopay.",
                style = MaterialTheme.typography.bodySmall,
                color = ledgerColors.onGstContainer,
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { setCheckoutOffer(KarobarPricingCatalog.plusFounder) },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.weight(1f).testTag("founder_plus_btn"),
                ) {
                  Text("Plus ₹99 Yr 1", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                  onClick = { setCheckoutOffer(KarobarPricingCatalog.businessFounder) },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.weight(1f).testTag("founder_biz_btn"),
                ) {
                  Text("Biz ₹299 Yr 1", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }

      // Billing cycle selector
      item {
        Row(
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          listOf(
            BillingCycle.MONTHLY to "Monthly",
            BillingCycle.ANNUAL to "Annual (Best)",
            BillingCycle.THREE_YEAR to "3 Years (Save up to ₹498)",
          ).forEach { (cycle, label) ->
            FilterChip(
              selected = selectedCycle == cycle,
              onClick = { selectedCycleId = cycle.id },
              label = { Text(label, maxLines = 1, softWrap = false) },
              modifier = Modifier.testTag("billing_cycle_${cycle.id}"),
            )
          }
        }
      }

      // Plan 1: Free Forever
      item {
        PlanCard(
          title = "Free Forever",
          priceText = "₹0",
          cycleText = "Always free • Unlimited GST & Non-GST bills",
          dailyText = "₹0.00/day",
          strikeText = null,
          anchorText = "Matches Zoho / Swipe / Khatabook ₹0 — with NO invoice cap",
          badge = if (activeTier == PlanTier.FREE && entitlement.billingEnforcementEnabled) "CURRENT PLAN" else null,
          highlighted = false,
          bullets = listOf(
            "Unlimited invoices, quotes, challans & credit/debit notes",
            "Party Khata, payments, overdue alerts & UPI QR share",
            "Free wa.me WhatsApp reminders & offline HSN finder",
            "3 core PDF themes (with tiny Karobar footer)",
            "5 core reports (P&L, Daybook, Ageing, Stock, GSTR-1)",
            "Offline Room DB + free manual JSON/CSV backup",
          ),
          ctaLabel = if (activeTier == PlanTier.FREE) "You're on Free Forever" else "Continue with Free",
          ctaEnabled = false,
          onCta = {},
          modifier = Modifier.widthIn(max = 720.dp).testTag("plan_card_FREE"),
        )
      }

      // Plan 2: Karobar Plus (Most Popular — Center Stage!)
      item {
        val plusOffer = KarobarPricingCatalog.offerFor(PlanTier.PLUS, selectedCycle) ?: KarobarPricingCatalog.plusAnnual
        val canTrial = !entitlement.trialUsed && activeTier == PlanTier.FREE
        PlanCard(
          title = "Karobar Plus",
          priceText = "₹${plusOffer.amountInr}",
          cycleText = plusOffer.subLabel,
          dailyText = "${plusOffer.monthlyEquivalentText} • ${plusOffer.dailyEquivalentText}",
          strikeText = plusOffer.originalAnnualInr?.let { "₹$it" },
          anchorText = "vs myBillBook Diamond ₹2,599/yr • Vyapar Gold ₹799/yr",
          badge = if (activeTier == PlanTier.PLUS && entitlement.isPaidPlanActive()) "CURRENT PLAN" else (plusOffer.badge ?: "Most Popular"),
          highlighted = selectedTier == PlanTier.PLUS,
          onSelect = { selectedTierName = PlanTier.PLUS.name },
          bullets = listOf(
            "Everything in Free + up to 2 Businesses & Auto Cloud Sync",
            "All 11 executive PDF themes + remove Karobar footer",
            "Custom Header/Footer banners & uploaded/typed signature",
            "10 reusable separate Invoice & Quotation Terms templates",
            "Thermal 58/80mm print, A4 barcode stickers, POS & OCR scan",
            "All 21 reports, Excel, Tally XML, GSTR-2B & CA Pack ZIP",
          ),
          ctaLabel = when {
            activeTier == PlanTier.PLUS && entitlement.isPaidPlanActive() -> "Renew / Extend Plus"
            canTrial -> strings?.pricingStartTrial ?: "Start 14-Day Free Trial (No Card)"
            else -> "Unlock Plus — ₹${plusOffer.amountInr}"
          },
          ctaEnabled = true,
          onCta = {
            if (canTrial) onStartTrial() else setCheckoutOffer(plusOffer)
          },
          secondaryLabel = if (canTrial) "Pay Now — ₹${plusOffer.amountInr}" else null,
          onSecondary = if (canTrial) { { setCheckoutOffer(plusOffer) } } else null,
          modifier = Modifier.widthIn(max = 720.dp).testTag("plan_card_PLUS"),
        )
      }

      // Plan 3: Karobar Business
      item {
        val bizOffer = KarobarPricingCatalog.offerFor(PlanTier.BUSINESS, selectedCycle) ?: KarobarPricingCatalog.businessAnnual
        PlanCard(
          title = "Karobar Business",
          priceText = "₹${bizOffer.amountInr}",
          cycleText = bizOffer.subLabel,
          dailyText = "${bizOffer.monthlyEquivalentText} • ${bizOffer.dailyEquivalentText}",
          strikeText = bizOffer.originalAnnualInr?.let { "₹$it" },
          anchorText = "vs myBillBook Enterprise ₹4,999/yr • Swipe Rise ₹5,499/yr",
          badge = if (activeTier == PlanTier.BUSINESS && entitlement.isPaidPlanActive()) "CURRENT PLAN" else (bizOffer.badge ?: "Best for Teams"),
          highlighted = selectedTier == PlanTier.BUSINESS,
          onSelect = { selectedTierName = PlanTier.BUSINESS.name },
          bullets = listOf(
            "Everything in Plus + Unlimited Businesses & GSTINs",
            "Up to 5 Staff / CA users with PIN RBAC & Audit Trail",
            "Staff Attendance, Overtime, Advances & Payslip PDFs",
            "Multi-Godown / Warehouses & bulk stock transfer slips",
            "Customer Loyalty & Rewards points program",
            "Priority WhatsApp onboarding & support (+91 99343 09053)",
          ),
          ctaLabel = if (activeTier == PlanTier.BUSINESS && entitlement.isPaidPlanActive()) {
            "Renew / Extend Business"
          } else {
            "Unlock Business — ₹${bizOffer.amountInr}"
          },
          ctaEnabled = true,
          onCta = { setCheckoutOffer(bizOffer) },
          modifier = Modifier.widthIn(max = 720.dp).testTag("plan_card_BUSINESS"),
        )
      }

      // Zero-Risk Reversal Trust Strip
      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.Verified, contentDescription = null, tint = ledgerColors.collect)
              Text(strings?.pricingZeroRiskTitle ?: "Zero-Risk Guarantee", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              "• 14-day free trial — NO card, NO UPI mandate, NO auto-debit\n" +
                "• 7-day no-questions-asked refund on your first payment\n" +
                "• Even after expiry, all old bills & backups remain 100% readable & exportable forever",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = {
                openKarobarSupportWhatsApp(context, "Hi Karobar Support, I have a question about Karobar plans & pricing.")
              },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                strings?.pricingAskWhatsApp?.let { String.format(it, KarobarBillingConfig.SUPPORT_WHATSAPP_DISPLAY) }
                  ?: "Ask on WhatsApp (${KarobarBillingConfig.SUPPORT_WHATSAPP_DISPLAY})",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Expandable Feature Comparison Table
      item {
        FlobizSectionCard(
          onClick = { showComparison = !showComparison },
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(strings?.pricingCompareFeatures ?: "Compare All Features", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
              Icon(
                if (showComparison) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = "Toggle comparison",
              )
            }
            if (showComparison) {
              HorizontalDivider()
              listOf(
                Triple("Invoices / Quotes / Khata", "Unlimited", "Unlimited / Unlim."),
                Triple("Businesses / GSTINs", "1", "2 / Unlimited"),
                Triple("PDF Themes", "3 Core", "All 11 / All 11"),
                Triple("Karobar PDF Footer", "Shown", "Removed / Removed"),
                Triple("Terms Templates", "1 + 1", "Up to 10 / 10"),
                Triple("Auto Cloud Sync", "Limited / Local", "Auto / Multi-staff"),
                Triple("Reports", "5 Core", "All 21 / All 21"),
                Triple("Staff, Payroll & Godowns", "—", "— / Included"),
              ).forEach { (feat, freeCol, paidCol) ->
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(feat, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.2f))
                  Text(freeCol, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.7f))
                  Text(paidCol, style = MaterialTheme.typography.labelSmall, color = ledgerColors.collect, modifier = Modifier.weight(0.9f))
                }
              }
            }
          }
        }
      }

      // Refer & Earn Double-Sided Card
      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("refer_and_earn_card")) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(strings?.pricingReferTitle ?: "Refer a Shop Owner → Both Get 1 Free Month!", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Text(
              "Share your referral code $referralCode. When they create 3 bills, both shops get +30 days of Karobar Plus free.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (entitlement.referralCount > 0) {
              Text(
                "Earned so far: ${entitlement.referralCount} referral${if (entitlement.referralCount == 1) "" else "s"} (+${entitlement.referralBonusDays} free days)",
                style = MaterialTheme.typography.labelMedium,
                color = ledgerColors.collect,
              )
            }
            Button(
              onClick = {
                val pitch =
                  "Namaste! Main free offline GST billing app *Karobar* use kar raha hoon — unlimited bills, Khata & UPI QR bill share free hai. " +
                    "Mera referral code *$referralCode* use karke join karo to hum dono ko 1 mahina Karobar Plus FREE milega!"
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, pitch)
                }
                runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Karobar Referral")) }
              },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                strings?.pricingShareReferral?.let { String.format(it, referralCode) }
                  ?: "Share Referral Code ($referralCode)",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Optional Pay-As-You-Go Add-Ons Preview
      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings?.pricingAddOnsTitle ?: "Optional Pay-As-You-Go Add-Ons", style = MaterialTheme.typography.titleMedium)
            Text(
              "Never required. Free wa.me WhatsApp sharing & offline GST JSON exports always stay ₹0 forever.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            KarobarPricingCatalog.addOnPacks.forEach { pack ->
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${pack.title} (${pack.unitsLabel})", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(pack.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("₹${pack.priceInr}", style = TabularMoneyMedium, maxLines = 1, softWrap = false)
              }
            }
          }
        }
      }

    }
  }

  checkoutOffer?.let { offer ->
    CashfreeCheckoutSheet(
      offer = offer,
      defaultPhone = defaultCustomerPhone,
      status = checkoutStatus,
      isGatewayConfigured = isGatewayConfigured,
      onPay = { phone -> onStartCashfreePayment(offer.tier, offer.cycle, phone) },
      onRecheck = onRecheckPayment,
      onDismiss = {
        onDismissCheckout()
        setCheckoutOffer(null)
      },
      onShowMessage = onShowMessage,
      strings = strings,
    )
  }
}

@Composable
private fun AllowanceChip(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(10.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(value, style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun PlanCard(
  title: String,
  priceText: String,
  cycleText: String,
  dailyText: String,
  strikeText: String?,
  anchorText: String,
  badge: String?,
  highlighted: Boolean,
  bullets: List<String>,
  ctaLabel: String,
  ctaEnabled: Boolean,
  onCta: () -> Unit,
  secondaryLabel: String? = null,
  onSecondary: (() -> Unit)? = null,
  onSelect: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val cardColors = CardDefaults.cardColors(
    containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
  )
  val cardBorder = BorderStroke(
    if (highlighted) 2.dp else 1.dp,
    if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
  )
  val cardContent: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!badge.isNullOrBlank()) {
          StatusPill(
            text = badge,
            containerColor = if (highlighted) MaterialTheme.colorScheme.primary else ledgerColors.collectContainer,
            contentColor = if (highlighted) MaterialTheme.colorScheme.onPrimary else ledgerColors.onCollectContainer,
          )
        }
      }
      Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = priceText,
          style = TabularMoneyLarge,
          fontWeight = FontWeight.Bold,
          color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          softWrap = false,
        )
        if (!strikeText.isNullOrBlank()) {
          Text(
            text = strikeText,
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = TextDecoration.LineThrough,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
          )
        }
        Text(
          text = dailyText,
          style = MaterialTheme.typography.labelMedium,
          color = ledgerColors.collect,
          maxLines = 1,
          softWrap = false,
        )
      }
      Text(cycleText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(anchorText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      bullets.forEach { b ->
        Row(
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = ledgerColors.collect,
            modifier = Modifier.padding(top = 2.dp).size(16.dp),
          )
          Text(b, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
      Button(
        onClick = onCta,
        enabled = ctaEnabled,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(ctaLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
      }
      if (!secondaryLabel.isNullOrBlank() && onSecondary != null) {
        OutlinedButton(
          onClick = onSecondary,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(secondaryLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
      }
  }
  if (onSelect != null) {
    Card(
      onClick = onSelect,
      colors = cardColors,
      shape = RoundedCornerShape(16.dp),
      border = cardBorder,
      modifier = modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = cardContent)
    }
  } else {
    Card(
      colors = cardColors,
      shape = RoundedCornerShape(16.dp),
      border = cardBorder,
      modifier = modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = cardContent)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CashfreeCheckoutSheet(
  offer: PlanOffer,
  defaultPhone: String,
  status: CashfreeCheckoutStatus,
  isGatewayConfigured: Boolean,
  onPay: (String) -> Unit,
  onRecheck: () -> Unit,
  onDismiss: () -> Unit,
  onShowMessage: (String) -> Unit,
  strings: AppStrings? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  val initialDigits = remember(defaultPhone) {
    val d = defaultPhone.filter { it.isDigit() }
    if (d.length == 12 && d.startsWith("91")) d.drop(2) else d.take(10)
  }
  var phoneInput by remember(offer) { mutableStateOf(initialDigits) }
  var phoneValidationError by remember(offer) { mutableStateOf<String?>(null) }
  LaunchedEffect(initialDigits) {
    if (phoneInput.isBlank() && initialDigits.isNotBlank()) {
      phoneInput = initialDigits
      phoneValidationError = null
    }
  }
  val isBusy = status is CashfreeCheckoutStatus.CreatingOrder ||
    status is CashfreeCheckoutStatus.OpeningCheckout ||
    status is CashfreeCheckoutStatus.Verifying
  val isActivated = status is CashfreeCheckoutStatus.Activated
  val isPending = status is CashfreeCheckoutStatus.Pending
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  ModalBottomSheet(
    onDismissRequest = { if (!isBusy) onDismiss() },
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .testTag("cashfree_checkout_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = if (isActivated) Icons.Filled.CheckCircle else Icons.Filled.Lock,
          contentDescription = null,
          tint = if (isActivated) ledgerColors.collect else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = if (isActivated) (strings?.pricingPlanActivated ?: "Plan Activated!") else (strings?.pricingSecureCheckout ?: "Secure Checkout"),
          style = MaterialTheme.typography.titleLarge,
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("${offer.tier.displayName} • ${offer.cycle.label}", style = MaterialTheme.typography.titleSmall)
          Text(
            strings?.pricingOneTimeNoAutopay?.let { String.format(it, offer.amountInr) }
              ?: "₹${offer.amountInr} one-time • No autopay",
            style = TabularMoneyMedium,
          )
          Text(
            "Pay with any UPI app, Card, NetBanking or Wallet via Cashfree. Your plan activates automatically with zero manual steps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (!isGatewayConfigured) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("cashfree_not_configured_banner"),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              Icons.Filled.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(top = 1.dp).size(16.dp),
            )
            Text(
              "Online payment server is not configured in this build yet. Deploy backend/cashfree-worker and set CASHFREE_BACKEND_URL in .env to enable live checkout.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      when (status) {
        is CashfreeCheckoutStatus.CreatingOrder -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(strings?.pricingCreatingOrder ?: "Creating secure order…", style = MaterialTheme.typography.bodyMedium)
          }
        }

        is CashfreeCheckoutStatus.OpeningCheckout -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(strings?.pricingOpeningCheckout ?: "Opening Cashfree checkout…", style = MaterialTheme.typography.bodyMedium)
          }
        }

        is CashfreeCheckoutStatus.Verifying -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(strings?.pricingVerifyingPayment ?: "Verifying payment automatically…", style = MaterialTheme.typography.bodyMedium)
          }
        }

        is CashfreeCheckoutStatus.Activated -> {
          Surface(
            color = ledgerColors.collectContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("cashfree_activated_banner"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                "${status.planTier.displayName} is now active!",
                style = MaterialTheme.typography.titleSmall,
                color = ledgerColors.onCollectContainer,
              )
              if (status.expiresAtMs > 0L) {
                Text(
                  "Valid until ${dateFmt.format(Date(status.expiresAtMs))}",
                  style = MaterialTheme.typography.bodySmall,
                  color = ledgerColors.onCollectContainer,
                )
              }
              Text(
                "Order: ${status.orderId}",
                style = MaterialTheme.typography.labelSmall,
                color = ledgerColors.onCollectContainer,
              )
            }
          }
        }

        is CashfreeCheckoutStatus.Pending -> {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("cashfree_pending_banner"),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                Icons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(top = 1.dp).size(18.dp),
              )
              Text(
                status.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }

        is CashfreeCheckoutStatus.Failed -> {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("cashfree_failed_banner"),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(top = 1.dp).size(18.dp),
              )
              Text(
                status.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        CashfreeCheckoutStatus.Idle -> Unit
      }

      if (!isActivated && !isPending) {
        OutlinedTextField(
          value = phoneInput,
          onValueChange = { raw ->
            phoneInput = raw.filter { it.isDigit() }.take(10)
            if (phoneInput.length == 10) phoneValidationError = null
          },
          label = { Text(strings?.pricingMobileReceiptLabel ?: "10-digit Mobile Number (for receipt)") },
          placeholder = { Text("e.g. 9876543210") },
          isError = phoneValidationError != null,
          supportingText = {
            when {
              phoneValidationError != null -> Text(phoneValidationError!!)
              phoneInput.length != 10 -> Text("Enter 10-digit mobile number for payment receipt (${phoneInput.length}/10)")
            }
          },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          modifier = Modifier.fillMaxWidth().testTag("cashfree_phone_input"),
        )

        Button(
          onClick = {
            if (phoneInput.length != 10) {
              phoneValidationError = "Enter a valid 10-digit mobile number above to continue."
              onShowMessage("Enter a valid 10-digit mobile number for your payment receipt.")
              return@Button
            }
            phoneValidationError = null
            onPay(phoneInput)
          },
          enabled = !isBusy && isGatewayConfigured,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("cashfree_pay_btn"),
        ) {
          Icon(Icons.Filled.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            if (status is CashfreeCheckoutStatus.Failed) {
              strings?.pricingRetryPayment?.let { String.format(it, offer.amountInr) } ?: "Retry Payment — ₹${offer.amountInr}"
            } else {
              strings?.pricingPaySecurely?.let { String.format(it, offer.amountInr) } ?: "Pay ₹${offer.amountInr} Securely"
            },
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (isPending) {
        Button(
          onClick = onRecheck,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("cashfree_recheck_btn"),
        ) {
          Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings?.pricingCheckStatus ?: "Check Payment Status", maxLines = 1, softWrap = false)
        }
      }

      if (isActivated) {
        Button(
          onClick = onDismiss,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("cashfree_done_btn"),
        ) {
          Text(strings?.pricingDone ?: "Done", maxLines = 1, softWrap = false)
        }
      } else {
        TextButton(
          onClick = onDismiss,
          enabled = !isBusy,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(strings?.pdfClose ?: "Close")
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}