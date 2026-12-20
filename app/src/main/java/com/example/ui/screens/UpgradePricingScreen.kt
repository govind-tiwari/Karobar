package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.domain.BillingCycle
import com.example.domain.EntitlementState
import com.example.domain.KarobarPricingCatalog
import com.example.domain.KarobarUpiConfig
import com.example.domain.PlanOffer
import com.example.domain.PlanTier
import com.example.pdf.QrAndBarcodeHelper
import com.example.ui.components.FlobizSectionCard
import com.example.ui.components.StatusPill
import com.example.ui.components.openKarobarSupportWhatsApp
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.TabularMoneyLarge
import com.example.ui.theme.TabularMoneyMedium
import java.io.File
import java.io.FileOutputStream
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
  businessCount: Int = 1,
  invoiceTermsCount: Int = 0,
  quotationTermsCount: Int = 0,
  initialFocusTier: PlanTier = PlanTier.PLUS,
  onStartTrial: () -> Unit,
  onSubmitPaymentReference: (PlanTier, BillingCycle, String) -> Unit,
  onRefreshPlanStatus: () -> Unit,
  onShowMessage: (String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val ledgerColors = LocalLedgerColors.current
  var selectedCycle by remember { mutableStateOf(BillingCycle.ANNUAL) }
  var showComparison by remember { mutableStateOf(false) }
  var checkoutOffer by remember { mutableStateOf<PlanOffer?>(null) }
  val activeTier = entitlement.effectiveTier()
  val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Plans & Pricing", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            val statusText = when {
              !entitlement.billingEnforcementEnabled -> "Current: Early Access (All Features Unlocked)"
              entitlement.isPaidPlanActive() -> {
                val exp = if (entitlement.expiresAtMs > 0L) " • Valid till ${dateFmt.format(Date(entitlement.expiresAtMs))}" else ""
                "Current: ${entitlement.planTier.displayName}$exp"
              }
              entitlement.isTrialActive() -> "Current: 14-Day Plus Trial (${entitlement.trialDaysRemaining()} day${if (entitlement.trialDaysRemaining() == 1) "" else "s"} left)"
              else -> "Current: Free Forever"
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
            Text("Your Plan Allowances (${activeTier.displayName})", style = MaterialTheme.typography.titleMedium)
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
                  "First 500 Businesses Only",
                  style = MaterialTheme.typography.labelMedium,
                  color = ledgerColors.onGstContainer,
                )
              }
              Text(
                "Lock Year 1 at ₹99 (Plus) or ₹299 (Business) — one-time UPI payment, no autopay trap.",
                style = MaterialTheme.typography.bodySmall,
                color = ledgerColors.onGstContainer,
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { checkoutOffer = KarobarPricingCatalog.plusFounder },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.weight(1f).testTag("founder_plus_btn"),
                ) {
                  Text("Plus ₹99 Yr 1", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                  onClick = { checkoutOffer = KarobarPricingCatalog.businessFounder },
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
            BillingCycle.THREE_YEAR to "3 Years (Save ₹498)",
          ).forEach { (cycle, label) ->
            FilterChip(
              selected = selectedCycle == cycle,
              onClick = { selectedCycle = cycle },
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
          badge = plusOffer.badge ?: "Most Popular",
          highlighted = initialFocusTier == PlanTier.PLUS || activeTier == PlanTier.PLUS,
          bullets = listOf(
            "Everything in Free + up to 2 Businesses & Auto Cloud Sync",
            "All 11 executive PDF themes + remove Karobar footer",
            "Custom Header/Footer banners & uploaded/typed signature",
            "10 reusable separate Invoice & Quotation Terms templates",
            "Thermal 58/80mm print, A4 barcode stickers, POS & OCR scan",
            "All 21 reports, Excel, Tally XML, GSTR-2B & CA Pack ZIP",
          ),
          ctaLabel = when {
            activeTier == PlanTier.PLUS && entitlement.isPaidPlanActive() -> "Renew / Extend Plus (UPI)"
            canTrial -> "Start 14-Day Free Trial (No Card)"
            else -> "Unlock Plus — ₹${plusOffer.amountInr} via UPI"
          },
          ctaEnabled = true,
          onCta = {
            if (canTrial) onStartTrial() else checkoutOffer = plusOffer
          },
          secondaryLabel = if (canTrial) "Pay Now — ₹${plusOffer.amountInr} via UPI" else null,
          onSecondary = if (canTrial) { { checkoutOffer = plusOffer } } else null,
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
          badge = bizOffer.badge ?: "Best for Teams",
          highlighted = initialFocusTier == PlanTier.BUSINESS && activeTier != PlanTier.PLUS,
          bullets = listOf(
            "Everything in Plus + Unlimited Businesses & GSTINs",
            "Up to 5 Staff / CA users with PIN RBAC & Audit Trail",
            "Staff Attendance, Overtime, Advances & Payslip PDFs",
            "Multi-Godown / Warehouses & bulk stock transfer slips",
            "Customer Loyalty & Rewards points program",
            "Priority WhatsApp onboarding & support (+91 99343 09053)",
          ),
          ctaLabel = if (activeTier == PlanTier.BUSINESS && entitlement.isPaidPlanActive()) {
            "Renew / Extend Business (UPI)"
          } else {
            "Unlock Business — ₹${bizOffer.amountInr} via UPI"
          },
          ctaEnabled = true,
          onCta = { checkoutOffer = bizOffer },
          modifier = Modifier.widthIn(max = 720.dp).testTag("plan_card_BUSINESS"),
        )
      }

      // Zero-Risk Reversal Trust Strip
      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.Verified, contentDescription = null, tint = ledgerColors.collect)
              Text("Zero-Risk Guarantee", style = MaterialTheme.typography.titleMedium)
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
              Text("Ask on WhatsApp (${KarobarUpiConfig.SUPPORT_WHATSAPP_DISPLAY})", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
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
              Text("Compare All Features", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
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
                Triple("Auto Cloud Sync", "Manual JSON", "Auto / Multi-staff"),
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
              Text("Refer a Shop Owner → Both Get 1 Free Month!", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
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
              Text("Share Referral Code ($referralCode)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      // Optional Pay-As-You-Go Add-Ons Preview
      item {
        FlobizSectionCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Optional Pay-As-You-Go Add-Ons", style = MaterialTheme.typography.titleMedium)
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
    UpiCheckoutSheet(
      offer = offer,
      userEmail = userEmail,
      userId = userId,
      onDismiss = { checkoutOffer = null },
      onSubmitReference = { utr ->
        onSubmitPaymentReference(offer.tier, offer.cycle, utr)
        checkoutOffer = null
      },
      onShowMessage = onShowMessage,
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
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  Card(
    colors = CardDefaults.cardColors(
      containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
    ),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(
      if (highlighted) 2.dp else 1.dp,
      if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpiCheckoutSheet(
  offer: PlanOffer,
  userEmail: String,
  userId: String,
  onDismiss: () -> Unit,
  onSubmitReference: (String) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val orderRef = remember(offer) { "KB-${System.currentTimeMillis() % 1_000_000L}" }
  var utrInput by remember { mutableStateOf("") }
  var includeAmountInQr by remember { mutableStateOf(true) }
  val intentUpiUri = remember(offer, orderRef) {
    KarobarUpiConfig.buildSubscriptionUpiUri(offer.tier, offer.cycle, offer.amountInr, orderRef, includeAmount = true)
  }
  val qrUpiUri = remember(offer, orderRef, includeAmountInQr) {
    KarobarUpiConfig.buildSubscriptionUpiUri(offer.tier, offer.cycle, offer.amountInr, orderRef, includeAmount = includeAmountInQr)
  }
  val qrBitmap = remember(qrUpiUri) {
    QrAndBarcodeHelper.generateQrBitmap(qrUpiUri, sizePx = 512)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .testTag("upi_checkout_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text("Complete Payment via UPI", style = MaterialTheme.typography.titleLarge)
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("${offer.tier.displayName} • ${offer.cycle.label}", style = MaterialTheme.typography.titleSmall)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              "Amount: ₹${offer.amountInr} (One-time)",
              style = TabularMoneyMedium,
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = {
                copyTextToClipboard(context, "Karobar Amount", offer.amountInr.toString())
                onShowMessage("Amount ₹${offer.amountInr} copied")
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Copy", style = MaterialTheme.typography.labelSmall)
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("UPI ID: ${KarobarUpiConfig.UPI_ID}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
              Text("Payee: ${KarobarUpiConfig.PAYEE_NAME} • Ref: $orderRef", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(
              onClick = {
                copyTextToClipboard(context, "Karobar UPI ID", KarobarUpiConfig.UPI_ID)
                onShowMessage("UPI ID copied: ${KarobarUpiConfig.UPI_ID}")
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
              modifier = Modifier.testTag("copy_upi_id_btn"),
            ) {
              Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Copy ID", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }

      // Reliable Scan / Upload QR card (avoids third-party intent Risk Policy blocks)
      Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            "Step 1: Scan or Upload QR to Pay (Recommended)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (qrBitmap != null) {
            Box(
              modifier = Modifier
                .size(188.dp)
                .background(Color.White, RoundedCornerShape(10.dp))
                .padding(10.dp)
                .testTag("upi_qr_image"),
              contentAlignment = Alignment.Center,
            ) {
              Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "UPI Payment QR for ${KarobarUpiConfig.UPI_ID}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = includeAmountInQr,
              onClick = { includeAmountInQr = !includeAmountInQr },
              label = {
                Text(
                  if (includeAmountInQr) "Amount pre-filled (₹${offer.amountInr})" else "Enter amount manually",
                  style = MaterialTheme.typography.labelSmall,
                  maxLines = 1,
                )
              },
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                val poster = qrBitmap?.let {
                  buildUpiQrPosterBitmap(it, offer.amountInr, orderRef, includeAmountInQr)
                }
                if (poster == null) {
                  onShowMessage("Could not prepare QR image. Please copy the UPI ID above.")
                  return@OutlinedButton
                }
                val saved = saveBitmapToGallery(context, poster, "Karobar_UPI_$orderRef")
                if (saved) {
                  onShowMessage("QR saved to Gallery (Pictures/Karobar). Open PhonePe / Paytm / GPay → Scan QR → Upload from Gallery.")
                } else {
                  onShowMessage("Could not save to Gallery. Use Share QR or Copy UPI ID.")
                }
              },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).testTag("save_upi_qr_btn"),
            ) {
              Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Save QR", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = {
                val poster = qrBitmap?.let {
                  buildUpiQrPosterBitmap(it, offer.amountInr, orderRef, includeAmountInQr)
                }
                if (poster == null) {
                  onShowMessage("Could not prepare QR image.")
                  return@OutlinedButton
                }
                val shared = shareUpiQrBitmap(context, poster, orderRef, offer.amountInr)
                if (!shared) {
                  onShowMessage("Could not share QR image. Copy the UPI ID above instead.")
                }
              },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).testTag("share_upi_qr_btn"),
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Share QR", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
          }
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                Icons.Filled.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(top = 1.dp).size(16.dp),
              )
              Text(
                "Some apps (Paytm / PhonePe) block direct app-to-app links to personal UPI IDs with a \"UPI Risk Policy\" alert. Save & upload this QR or copy the UPI ID above to pay safely.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
      }

      OutlinedButton(
        onClick = {
          val launched = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(intentUpiUri))
            context.startActivity(Intent.createChooser(intent, "Pay ₹${offer.amountInr} with UPI App"))
          }.isSuccess
          if (!launched) {
            onShowMessage("No UPI app found. Save the QR or pay manually to ${KarobarUpiConfig.UPI_ID}.")
          }
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("launch_upi_intent_btn"),
      ) {
        Icon(Icons.Filled.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Or Open UPI App Directly (₹${offer.amountInr})", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
      }

      Text("Step 2: Enter UTR / Transaction Reference ID", style = MaterialTheme.typography.titleSmall)

      OutlinedTextField(
        value = utrInput,
        onValueChange = { utrInput = it },
        label = { Text("Enter UTR / Transaction Reference ID") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("upi_utr_input"),
      )

      Button(
        onClick = {
          val cleanUtr = utrInput.trim()
          if (cleanUtr.length < 6) {
            onShowMessage("Please enter a valid UTR / Transaction Reference ID from your UPI app.")
            return@Button
          }
          val msg = buildString {
            appendLine("Hi Karobar, I completed UPI payment for activation:")
            appendLine("Plan: ${offer.tier.displayName} (${offer.cycle.label})")
            appendLine("Amount: ₹${offer.amountInr}")
            appendLine("Order Ref: $orderRef")
            appendLine("UTR: $cleanUtr")
            if (userEmail.isNotBlank()) appendLine("Account Email: $userEmail")
            if (userId.isNotBlank()) appendLine("User ID: $userId")
          }
          onSubmitReference(cleanUtr)
          openKarobarSupportWhatsApp(context, msg)
        },
        enabled = utrInput.trim().length >= 6,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("submit_upi_payment_btn"),
      ) {
        Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Submit UTR & Notify on WhatsApp", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
      }

      Text(
        "Your plan is activated directly from our database after payment verification. Tap the refresh icon on the Plans screen anytime to sync.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
        Text("Cancel")
      }
      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun buildUpiQrPosterBitmap(
  qrBitmap: Bitmap,
  amountInr: Int,
  orderRef: String,
  includeAmount: Boolean,
): Bitmap {
  val width = 720
  val height = 880
  val poster = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(poster)
  canvas.drawColor(AndroidColor.WHITE)

  val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.parseColor("#111827")
    textSize = 40f
    isFakeBoldText = true
    textAlign = Paint.Align.CENTER
  }
  val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.parseColor("#4B5563")
    textSize = 26f
    textAlign = Paint.Align.CENTER
  }
  val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = AndroidColor.parseColor("#1F2937")
    textSize = 28f
    isFakeBoldText = true
    textAlign = Paint.Align.CENTER
  }

  val centerX = width / 2f
  canvas.drawText(KarobarUpiConfig.PAYEE_NAME, centerX, 68f, titlePaint)
  canvas.drawText(
    if (includeAmount) "Scan & Pay ₹$amountInr" else "Scan & Enter ₹$amountInr",
    centerX,
    112f,
    subPaint,
  )

  val qrSize = 540
  val left = (width - qrSize) / 2
  val top = 148
  val dest = android.graphics.Rect(left, top, left + qrSize, top + qrSize)
  canvas.drawBitmap(qrBitmap, null, dest, null)

  canvas.drawText("UPI: ${KarobarUpiConfig.UPI_ID}", centerX, 754f, monoPaint)
  canvas.drawText("Order Ref: $orderRef • Any UPI App", centerX, 800f, subPaint)
  return poster
}

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileNameBase: String): Boolean {
  return runCatching {
    val safeName = "${fileNameBase.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.png"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Karobar")
        put(MediaStore.Images.Media.IS_PENDING, 1)
      }
      val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
      context.contentResolver.openOutputStream(uri)?.use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
      } ?: return false
      values.clear()
      values.put(MediaStore.Images.Media.IS_PENDING, 0)
      context.contentResolver.update(uri, values, null, null)
      true
    } else {
      val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Karobar").apply { mkdirs() }
      val file = File(dir, safeName)
      FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
      true
    }
  }.getOrDefault(false)
}

private fun shareUpiQrBitmap(context: Context, bitmap: Bitmap, orderRef: String, amountInr: Int): Boolean {
  return runCatching {
    val outFile = File(context.cacheDir, "karobar_upi_qr_$orderRef.png")
    FileOutputStream(outFile).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
      type = "image/png"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_TEXT, "Karobar UPI Payment QR — ₹$amountInr\nUPI ID: ${KarobarUpiConfig.UPI_ID}\nRef: $orderRef")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share UPI Payment QR"))
    true
  }.getOrDefault(false)
}
