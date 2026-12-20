package com.example.domain

import android.net.Uri

enum class PlanTier(
  val rank: Int,
  val displayName: String,
  val tagline: String,
) {
  FREE(0, "Free Forever", "Unlimited billing & Khata with zero hidden charges"),
  PLUS(1, "Karobar Plus", "Pro themes, white-label branding, cloud sync & all 21 reports"),
  BUSINESS(2, "Karobar Business", "Unlimited firms, staff roles, payroll, godowns & loyalty"),
  ;

  companion object {
    fun fromCode(raw: String?): PlanTier =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FREE
  }
}

enum class BillingCycle(
  val id: String,
  val label: String,
  val durationDays: Long,
) {
  MONTHLY("MONTHLY", "Monthly", 30L),
  ANNUAL("ANNUAL", "Annual", 365L),
  THREE_YEAR("THREE_YEAR", "3 Years", 1095L),
  FOUNDER_YEAR1("FOUNDER_YEAR1", "Founder Year 1", 365L),
  ;

  companion object {
    fun fromId(raw: String?): BillingCycle =
      entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: ANNUAL
  }
}

data class PlanOffer(
  val tier: PlanTier,
  val cycle: BillingCycle,
  val amountInr: Int,
  val originalAnnualInr: Int?,
  val badge: String?,
  val subLabel: String,
) {
  val dailyEquivalentText: String
    get() {
      val perDay = amountInr.toDouble() / cycle.durationDays.toDouble()
      return String.format(java.util.Locale.ENGLISH, "₹%.2f/day", perDay)
    }

  val monthlyEquivalentText: String
    get() {
      val months = (cycle.durationDays / 30.4).coerceAtLeast(1.0)
      val perMonth = kotlin.math.round(amountInr / months).toInt()
      return "₹$perMonth/mo"
    }
}

data class AddOnPack(
  val id: String,
  val title: String,
  val priceInr: Int,
  val unitsLabel: String,
  val description: String,
)

enum class GatedFeature(
  val minTier: PlanTier,
  val label: String,
  val pitch: String,
  val shortBenefit: String,
) {
  PRO_THEMES(
    PlanTier.PLUS,
    "11 Executive PDF Themes",
    "Preview all 11 themes free; unlock applying & sharing Luxury, Tally, A5, Stylish, Advanced GST & Thermal themes with Plus.",
    "Unlock all 11 PDF themes",
  ),
  REMOVE_WATERMARK(
    PlanTier.PLUS,
    "Remove Karobar Footer",
    "Send 100% white-label invoices and quotations carrying only your business branding.",
    "Remove 'Created free with Karobar' line",
  ),
  CUSTOM_BANNERS(
    PlanTier.PLUS,
    "Custom Header & Footer Banners",
    "Add full-width company header & footer banner images to every PDF invoice and quotation.",
    "Upload header & footer banners",
  ),
  SIGNATURE_EMBED(
    PlanTier.PLUS,
    "Signature on Invoices",
    "Embed your uploaded or typed signature neatly under Totals on every invoice and quotation.",
    "Save & print your signature",
  ),
  EXTRA_TERMS_TEMPLATES(
    PlanTier.PLUS,
    "Multiple Terms Templates",
    "Save up to 10 separate Invoice & Quotation Terms & Conditions templates (Free includes 1 each).",
    "Save up to 10 reusable templates",
  ),
  AUTO_CLOUD_SYNC(
    PlanTier.PLUS,
    "Automatic Cloud Sync",
    "Keep your bills backed up and synced automatically across multiple Android phones.",
    "Auto multi-device cloud backup",
  ),
  THERMAL_PRINT(
    PlanTier.PLUS,
    "Bluetooth Thermal Printing",
    "Print fast 58mm/80mm counter receipts directly on Bluetooth ESC/POS thermal printers.",
    "Print 58mm/80mm receipts",
  ),
  STICKER_SHEETS(
    PlanTier.PLUS,
    "A4 Barcode Sticker Sheets",
    "Generate multi-SKU A4 adhesive barcode label grids with MRP, SKU and store name.",
    "Print A4 barcode label sheets",
  ),
  BATCH_SERIAL_VARIANTS(
    PlanTier.PLUS,
    "Batch, Expiry & IMEI Tracking",
    "Track FEFO expiry dates, product variants and serial/IMEI numbers (existing data stays readable forever).",
    "Add new batches, variants & IMEI",
  ),
  POS_COUNTER(
    PlanTier.PLUS,
    "POS Retail Counter Mode",
    "Tap-to-add retail grid checkout with automatic cash tendered & return change calculator.",
    "Fast counter POS checkout",
  ),
  RECURRING_SCHEDULES(
    PlanTier.PLUS,
    "Recurring Bills & Expenses",
    "Auto-schedule monthly rent, retainers and repeat invoices (existing schedules stay readable).",
    "Create & run recurring schedules",
  ),
  OCR_SCAN(
    PlanTier.PLUS,
    "OCR Bill Scanner",
    "Scan supplier bills with your camera to auto-extract GSTIN, invoice number and items.",
    "Scan bills from photo",
  ),
  ADVANCED_REPORTS(
    PlanTier.PLUS,
    "All 21 Business Reports",
    "Unlock Balance Sheet, Trial Balance, Margins, HSN/3B, Cash Flow, TDS/TCS, Valuation & GSTR-2B Match.",
    "Unlock 16 advanced reports",
  ),
  CA_EXPORT_PACK(
    PlanTier.PLUS,
    "CA Pack ZIP, Excel & Tally XML",
    "Send your CA ready-to-file GSTR-1/3B JSON, Excel (.xlsx), Tally XML & CSVs in one tap.",
    "One-tap CA compliance exports",
  ),
  BANK_RECON_AND_LOANS(
    PlanTier.PLUS,
    "Bank CSV Recon & Loan EMI",
    "Reconcile bank statement CSVs offline and track reducing-balance loan EMI splits.",
    "CSV recon & loan EMI tracking",
  ),
  BULK_REMINDERS(
    PlanTier.PLUS,
    "Bulk Payment Reminders",
    "Follow up faster on overdue parties from a single prioritized reminder queue.",
    "Queue bulk WhatsApp reminders",
  ),
  SECOND_BUSINESS(
    PlanTier.PLUS,
    "Manage 2 Businesses",
    "Run a second firm or GSTIN cleanly inside one app with isolated books.",
    "Add a 2nd business / GSTIN",
  ),
  UNLIMITED_BUSINESSES(
    PlanTier.BUSINESS,
    "Unlimited Businesses",
    "Manage 3+ firms, branches or client entities with separate prefixes & reports.",
    "Add 3+ businesses",
  ),
  STAFF_RBAC_AUDIT(
    PlanTier.BUSINESS,
    "Staff Roles, PINs & Audit Log",
    "Add up to 5 staff or CA users with role-based permissions and activity audit trail.",
    "Add staff roles & audit log",
  ),
  STAFF_PAYROLL(
    PlanTier.BUSINESS,
    "Staff Attendance & Payroll",
    "Track daily attendance, overtime, advances and share monthly Payslip PDFs.",
    "Attendance & payslip PDFs",
  ),
  MULTI_GODOWN(
    PlanTier.BUSINESS,
    "Multi-Godown Warehouses",
    "Track stock across multiple godowns and generate bulk warehouse transfer slips.",
    "Manage multiple warehouses",
  ),
  LOYALTY_REWARDS(
    PlanTier.BUSINESS,
    "Customer Loyalty & Rewards",
    "Reward repeat customers with automatic loyalty points and bill redemptions.",
    "Points & customer rewards",
  ),
}

data class EntitlementState(
  val planTier: PlanTier = PlanTier.FREE,
  val billingCycle: BillingCycle = BillingCycle.ANNUAL,
  val expiresAtMs: Long = 0L,
  val trialUsed: Boolean = false,
  val trialEndsAtMs: Long = 0L,
  val founderUsed: Boolean = false,
  val referralBonusDays: Int = 0,
  val referralCount: Int = 0,
  val lastPaymentUtr: String = "",
  val billingEnforcementEnabled: Boolean = false,
) {
  fun isTrialActive(nowMs: Long = System.currentTimeMillis()): Boolean =
    trialEndsAtMs > nowMs

  fun isPaidPlanActive(nowMs: Long = System.currentTimeMillis()): Boolean =
    planTier != PlanTier.FREE && (expiresAtMs == 0L || expiresAtMs > nowMs)

  fun effectiveTier(nowMs: Long = System.currentTimeMillis()): PlanTier =
    when {
      !billingEnforcementEnabled -> PlanTier.BUSINESS
      isPaidPlanActive(nowMs) -> planTier
      isTrialActive(nowMs) -> PlanTier.PLUS
      else -> PlanTier.FREE
    }

  fun trialDaysRemaining(nowMs: Long = System.currentTimeMillis()): Int =
    if (!isTrialActive(nowMs)) 0
    else (((trialEndsAtMs - nowMs) / 86_400_000L) + 1L).toInt().coerceAtLeast(1)

  fun daysUntilExpiry(nowMs: Long = System.currentTimeMillis()): Int? {
    if (planTier == PlanTier.FREE || expiresAtMs <= 0L) return null
    if (expiresAtMs <= nowMs) return 0
    return (((expiresAtMs - nowMs) / 86_400_000L) + 1L).toInt().coerceAtLeast(1)
  }

  val isFounderEligible: Boolean
    get() = !founderUsed
}

object KarobarUpiConfig {
  const val UPI_ID: String = "mujhepaisachaiye@ybl"
  const val PAYEE_NAME: String = "Karobar"
  const val SUPPORT_WHATSAPP_NUMBER: String = "919934309053"
  const val SUPPORT_WHATSAPP_DISPLAY: String = "+91 99343 09053"
  const val TRIAL_DURATION_DAYS: Long = 14L
  const val REFERRAL_BONUS_DAYS: Int = 30
  const val DEFAULT_ENFORCEMENT_ENABLED: Boolean = true

  fun buildSupportWhatsAppUri(message: String): String =
    "https://wa.me/$SUPPORT_WHATSAPP_NUMBER?text=${Uri.encode(message)}"

  fun buildSubscriptionUpiUri(
    planTier: PlanTier,
    cycle: BillingCycle,
    amountInr: Int,
    orderRef: String,
    includeAmount: Boolean = true,
  ): String {
    val amt = String.format(java.util.Locale.ENGLISH, "%.2f", amountInr.toDouble())
    val cleanPlanName = planTier.displayName.removePrefix("Karobar ").trim()
    val note = "Karobar $cleanPlanName ${cycle.label} ($orderRef)"
    return Uri.Builder()
      .scheme("upi")
      .authority("pay")
      .appendQueryParameter("pa", UPI_ID)
      .appendQueryParameter("pn", PAYEE_NAME)
      .apply {
        if (includeAmount) appendQueryParameter("am", amt)
      }
      .appendQueryParameter("cu", "INR")
      .appendQueryParameter("tn", note)
      .build()
      .toString()
  }
}

object KarobarPricingCatalog {
  val plusMonthly = PlanOffer(PlanTier.PLUS, BillingCycle.MONTHLY, 49, null, null, "Billed monthly • No autopay")
  val plusAnnual = PlanOffer(PlanTier.PLUS, BillingCycle.ANNUAL, 299, 588, "Most Popular", "₹299 billed once a year")
  val plusThreeYear = PlanOffer(PlanTier.PLUS, BillingCycle.THREE_YEAR, 699, 897, "Save ₹198", "₹699 billed once for 3 years")
  val plusFounder = PlanOffer(PlanTier.PLUS, BillingCycle.FOUNDER_YEAR1, 99, 299, "Founder Offer", "First 500 businesses • Year 1 only")

  val businessMonthly = PlanOffer(PlanTier.BUSINESS, BillingCycle.MONTHLY, 99, null, null, "Billed monthly • No autopay")
  val businessAnnual = PlanOffer(PlanTier.BUSINESS, BillingCycle.ANNUAL, 699, 1188, "Best for Teams", "₹699 billed once a year")
  val businessThreeYear = PlanOffer(PlanTier.BUSINESS, BillingCycle.THREE_YEAR, 1599, 2097, "Save ₹498", "₹1,599 billed once for 3 years")
  val businessFounder = PlanOffer(PlanTier.BUSINESS, BillingCycle.FOUNDER_YEAR1, 299, 699, "Founder Offer", "First 500 businesses • Year 1 only")

  val addOnPacks = listOf(
    AddOnPack("wa_utility", "Automated WhatsApp Utility Pack", 99, "400 messages", "Auto payment reminders & receipts via official API (₹0.25/msg). Free wa.me share stays ₹0 forever."),
    AddOnPack("wa_marketing", "WhatsApp Marketing Broadcasts", 249, "200 messages", "Festival greetings & discount broadcasts (₹1.25/msg)."),
    AddOnPack("sms_pack", "Automated SMS Pack", 99, "300 SMS", "Transactional SMS alerts (₹0.33/SMS)."),
    AddOnPack("gsp_irn", "Live GST e-Invoice / e-Way Credits", 149, "100 IRNs", "Direct NIC GSP filing credits (offline JSON export stays ₹0 forever)."),
    AddOnPack("extra_seat", "Extra Staff Seat (Business)", 99, "1 seat / year", "Beyond the 5 included staff/CA users."),
  )

  fun offerFor(tier: PlanTier, cycle: BillingCycle): PlanOffer? =
    when (tier) {
      PlanTier.FREE -> null
      PlanTier.PLUS -> when (cycle) {
        BillingCycle.MONTHLY -> plusMonthly
        BillingCycle.ANNUAL -> plusAnnual
        BillingCycle.THREE_YEAR -> plusThreeYear
        BillingCycle.FOUNDER_YEAR1 -> plusFounder
      }
      PlanTier.BUSINESS -> when (cycle) {
        BillingCycle.MONTHLY -> businessMonthly
        BillingCycle.ANNUAL -> businessAnnual
        BillingCycle.THREE_YEAR -> businessThreeYear
        BillingCycle.FOUNDER_YEAR1 -> businessFounder
      }
    }
}

object FeatureGate {
  val coreFreeThemes: Set<String> = setOf(
    InvoiceTheme.SIMPLE.id,
    InvoiceTheme.MODERN.id,
    InvoiceTheme.BILLBOOK.id,
  )

  val coreFreeReportTabs: Set<Int> = setOf(0, 2, 4, 9, 10)

  fun isAllowed(
    feature: GatedFeature,
    entitlement: EntitlementState,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    if (!entitlement.billingEnforcementEnabled) return true
    return entitlement.effectiveTier(nowMs).rank >= feature.minTier.rank
  }

  fun isThemeAllowed(
    themeId: String,
    entitlement: EntitlementState,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    if (!entitlement.billingEnforcementEnabled) return true
    if (themeId in coreFreeThemes) return true
    return entitlement.effectiveTier(nowMs).rank >= PlanTier.PLUS.rank
  }

  fun isReportTabAllowed(
    tabIndex: Int,
    entitlement: EntitlementState,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    if (!entitlement.billingEnforcementEnabled) return true
    if (tabIndex in coreFreeReportTabs) return true
    return entitlement.effectiveTier(nowMs).rank >= PlanTier.PLUS.rank
  }

  fun maxBusinessesAllowed(
    entitlement: EntitlementState,
    nowMs: Long = System.currentTimeMillis(),
  ): Int =
    when (entitlement.effectiveTier(nowMs)) {
      PlanTier.FREE -> 1
      PlanTier.PLUS -> 2
      PlanTier.BUSINESS -> Int.MAX_VALUE
    }

  fun maxTermsTemplatesAllowed(
    entitlement: EntitlementState,
    nowMs: Long = System.currentTimeMillis(),
  ): Int =
    when (entitlement.effectiveTier(nowMs)) {
      PlanTier.FREE -> 1
      PlanTier.PLUS, PlanTier.BUSINESS -> 10
    }

  fun showKarobarFooter(
    entitlement: EntitlementState,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean =
    entitlement.billingEnforcementEnabled && entitlement.effectiveTier(nowMs) == PlanTier.FREE
}
