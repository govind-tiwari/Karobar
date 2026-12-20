package com.example.domain

enum class VoucherType(
  val code: String,
  val label: String,
  val shortLabel: String,
  val defaultPrefix: String,
  val stockImpact: Int, // -1 = stock out, +1 = stock in, 0 = no stock change
  val partyBalanceSign: Int, // +1 = increases receivable, -1 = reduces receivable / increases payable, 0 = non-posting
  val isGstDocument: Boolean,
  val convertsTo: String? = null,
) {
  SALES_INVOICE("SALES_INVOICE", "Sales Invoice", "Invoice", "INV-", -1, +1, true),
  QUOTATION("QUOTATION", "Quotation / Estimate", "Quotation", "QT-", 0, 0, true, "SALES_INVOICE"),
  PROFORMA("PROFORMA", "Proforma Invoice", "Proforma", "PF-", 0, 0, true, "SALES_INVOICE"),
  SALES_ORDER("SALES_ORDER", "Sales Order", "Sales Order", "SO-", 0, 0, true, "SALES_INVOICE"),
  DELIVERY_CHALLAN("DELIVERY_CHALLAN", "Delivery Challan", "Challan", "DC-", -1, 0, false, "SALES_INVOICE"),
  CREDIT_NOTE("CREDIT_NOTE", "Credit Note / Sales Return", "Credit Note", "CN-", +1, -1, true),
  PURCHASE("PURCHASE", "Purchase Bill", "Purchase", "PUR-", +1, -1, true),
  PURCHASE_ORDER("PURCHASE_ORDER", "Purchase Order", "PO", "PO-", 0, 0, true, "PURCHASE"),
  DEBIT_NOTE("DEBIT_NOTE", "Debit Note / Purchase Return", "Debit Note", "DN-", -1, +1, true),
  ;

  companion object {
    fun fromCode(code: String?): VoucherType =
      entries.firstOrNull { it.code == code } ?: SALES_INVOICE
  }
}

enum class InvoiceTheme(
  val id: String,
  val displayName: String,
  val isA5: Boolean = false,
  val isThermal: Boolean = false,
) {
  MODERN("MODERN", "Modern"),
  SIMPLE("SIMPLE", "Simple"),
  ADVANCED_GST("ADVANCED_GST", "Advanced GST"),
  ADVANCED_GST_A5("ADVANCED_GST_A5", "Advanced GST (A5)", isA5 = true),
  BILLBOOK("BILLBOOK", "Lekha Classic"),
  BILLBOOK_A5("BILLBOOK_A5", "Lekha Classic (A5)", isA5 = true),
  A5_LANDSCAPE("A5_LANDSCAPE", "Half-Page A5 Compact", isA5 = true),
  STYLISH("STYLISH", "Stylish"),
  TALLY("TALLY", "Tally Style"),
  LUXURY("LUXURY", "Luxury"),
  THERMAL("THERMAL", "Thermal 80mm", isThermal = true),
  ;

  companion object {
    fun fromId(id: String?): InvoiceTheme =
      entries.firstOrNull { it.id == id } ?: MODERN
  }
}

data class CurrencyOption(
  val code: String,
  val symbol: String,
  val name: String,
  val defaultInrRate: Double,
)

object SupportedCurrencies {
  val all = listOf(
    CurrencyOption("INR", "₹", "Indian Rupee", 1.0),
    CurrencyOption("USD", "$", "US Dollar", 84.5),
    CurrencyOption("EUR", "€", "Euro", 91.2),
    CurrencyOption("GBP", "£", "British Pound", 107.0),
    CurrencyOption("AED", "AED ", "UAE Dirham", 23.0),
    CurrencyOption("SGD", "S$", "Singapore Dollar", 63.0),
    CurrencyOption("AUD", "A$", "Australian Dollar", 54.5),
    CurrencyOption("CAD", "C$", "Canadian Dollar", 60.5),
  )

  fun find(code: String): CurrencyOption =
    all.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: all.first()
}

data class SourceTaxRule(
  val id: String,
  val taxType: String, // "TDS" or "TCS"
  val name: String,
  val section: String,
  val rateBps: Int,
)

object PreSeededTaxRules {
  val all = listOf(
    SourceTaxRule("tds_194c_1", "TDS", "Contractor (Ind/HUF) 1%", "194C", 100),
    SourceTaxRule("tds_194c_2", "TDS", "Contractor (Other) 2%", "194C", 200),
    SourceTaxRule("tds_194h_5", "TDS", "Commission / Brokerage 5%", "194H", 500),
    SourceTaxRule("tds_194i_10", "TDS", "Rent (Land/Building) 10%", "194I", 1000),
    SourceTaxRule("tds_194j_10", "TDS", "Professional Fees 10%", "194J", 1000),
    SourceTaxRule("tds_194q_01", "TDS", "Purchase of Goods 0.1%", "194Q", 10),
    SourceTaxRule("tcs_206c_01", "TCS", "Sale of Goods >50L 0.1%", "206C(1H)", 10),
    SourceTaxRule("tcs_scrap_1", "TCS", "Scrap Sale 1%", "206C(1)", 100),
  )
}

data class HsnPreset(
  val code: String,
  val description: String,
  val defaultGstBps: Int,
  val isService: Boolean = false,
)

object OfflineHsnCatalog {
  val presets = listOf(
    HsnPreset("1001", "Wheat & Meslin / Food Grains", 0),
    HsnPreset("0401", "Milk & Dairy Products", 0),
    HsnPreset("0901", "Coffee & Tea", 500),
    HsnPreset("1701", "Sugar & Jaggery", 500),
    HsnPreset("1905", "Bread, Biscuits & Bakery Products", 1800),
    HsnPreset("2106", "Food Preparations / Packaged Foods", 1800),
    HsnPreset("2201", "Packaged Drinking Water", 1800),
    HsnPreset("3004", "Medicaments / Pharmaceuticals", 1200),
    HsnPreset("3401", "Soap & Detergents", 1800),
    HsnPreset("3923", "Plastic Packaging Materials", 1800),
    HsnPreset("4820", "Notebooks, Registers & Stationery", 1200),
    HsnPreset("5208", "Woven Fabrics of Cotton", 500),
    HsnPreset("6109", "T-shirts & Apparels", 500),
    HsnPreset("6403", "Footwear", 1200),
    HsnPreset("7214", "Iron & Steel Bars / Rods", 1800),
    HsnPreset("7318", "Screws, Bolts & Hardware", 1800),
    HsnPreset("8471", "Computers, Laptops & Hardware", 1800),
    HsnPreset("8481", "Taps, Valves & Plumbing Pipes", 1800),
    HsnPreset("8504", "Electrical Transformers / Chargers", 1800),
    HsnPreset("8517", "Smartphones & Telecom Devices", 1800),
    HsnPreset("8708", "Auto Parts & Accessories", 2800),
    HsnPreset("9403", "Furniture & Fixtures", 1800),
    HsnPreset("9954", "Construction & Civil Work Services", 1800, isService = true),
    HsnPreset("9965", "Goods Transport / Freight Services", 500, isService = true),
    HsnPreset("9973", "Leasing & Rental Services", 1800, isService = true),
    HsnPreset("9983", "IT, Software & Consulting Services", 1800, isService = true),
    HsnPreset("9985", "Repair & Maintenance Services", 1800, isService = true),
    HsnPreset("9997", "Other Personal & Business Services", 1800, isService = true),
  )

  fun search(query: String): List<HsnPreset> {
    val q = query.trim()
    if (q.isEmpty()) return presets
    return presets.filter {
      it.code.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true)
    }
  }
}

object AppUnits {
  val defaults = listOf("PCS", "NOS", "KG", "GM", "LTR", "ML", "MTR", "BOX", "BAG", "DOZ", "PKT", "SET", "HRS", "DAY")
}

data class NamedChargeItem(
  val name: String,
  val amountPaise: Long,
)

data class BusinessCustomConfig(
  val partyFieldNames: List<String> = emptyList(),
  val itemFieldNames: List<String> = emptyList(),
  val defaultCreditDays: Int = 15,
  val showPurchasePriceInItems: Boolean = true,
  val showGstInItems: Boolean = true,
  val defaultLowStockQty: Long = 5_000L,
  val businessType: String = "Retailer",
)

data class TermsTemplateItem(
  val id: String,
  val docType: String, // "INVOICE" or "QUOTATION"
  val title: String,
  val content: String,
  val isDefault: Boolean = false,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class InvoiceExtendedConfig(
  val customColumnHeaders: List<String> = emptyList(),
  val invoiceCopyLabel: String = "Original for Recipient",
  val posAutoPrint: Boolean = false,
  val useAppLanguageOnPdf: Boolean = false,
  val customHeaderEnabled: Boolean = false,
  val customHeaderText: String = "",
  val customHeaderImagePath: String = "",
  val customFooterEnabled: Boolean = false,
  val customFooterText: String = "",
  val customFooterImagePath: String = "",
  val signatureImagePathOverride: String = "",
  val signatureRemoved: Boolean = false,
  val signatureMode: String = "",
  val typedSignatureText: String = "",
  val typedSignatureStyle: String = "",
  val typedSignatureColorHex: String = "",
  val themeIdOverride: String = "",
  val themeColorHexOverride: String = "",
  val termsTemplates: List<TermsTemplateItem> = emptyList(),
  val termsTemplateId: String = "",
  val termsTextOverride: String = "",
)

object BusinessConfigCodec {
  fun parseCustomConfig(json: String): BusinessCustomConfig {
    if (json.isBlank()) return BusinessCustomConfig()
    return runCatching {
      val obj = org.json.JSONObject(json)
      val pFields = mutableListOf<String>()
      val pArr = obj.optJSONArray("partyFieldNames")
      if (pArr != null) {
        for (i in 0 until pArr.length()) {
          val v = pArr.optString(i).trim()
          if (v.isNotEmpty()) pFields += v
        }
      }
      val iFields = mutableListOf<String>()
      val iArr = obj.optJSONArray("itemFieldNames")
      if (iArr != null) {
        for (i in 0 until iArr.length()) {
          val v = iArr.optString(i).trim()
          if (v.isNotEmpty()) iFields += v
        }
      }
      BusinessCustomConfig(
        partyFieldNames = pFields,
        itemFieldNames = iFields,
        defaultCreditDays = obj.optInt("defaultCreditDays", 15).coerceIn(0, 365),
        showPurchasePriceInItems = obj.optBoolean("showPurchasePriceInItems", true),
        showGstInItems = obj.optBoolean("showGstInItems", true),
        defaultLowStockQty = obj.optLong("defaultLowStockQty", 5_000L).coerceAtLeast(0L),
        businessType = obj.optString("businessType", "Retailer").ifBlank { "Retailer" },
      )
    }.getOrDefault(BusinessCustomConfig())
  }

  fun encodeCustomConfig(cfg: BusinessCustomConfig): String =
    org.json.JSONObject().apply {
      put("partyFieldNames", org.json.JSONArray(cfg.partyFieldNames.take(6)))
      put("itemFieldNames", org.json.JSONArray(cfg.itemFieldNames.take(6)))
      put("defaultCreditDays", cfg.defaultCreditDays.coerceIn(0, 365))
      put("showPurchasePriceInItems", cfg.showPurchasePriceInItems)
      put("showGstInItems", cfg.showGstInItems)
      put("defaultLowStockQty", cfg.defaultLowStockQty.coerceAtLeast(0L))
      put("businessType", cfg.businessType.trim().ifBlank { "Retailer" })
    }.toString()

  fun parseInvoiceConfig(json: String): InvoiceExtendedConfig {
    if (json.isBlank()) return InvoiceExtendedConfig()
    return runCatching {
      val obj = org.json.JSONObject(json)
      val cols = mutableListOf<String>()
      val arr = obj.optJSONArray("customColumnHeaders")
      if (arr != null) {
        for (i in 0 until arr.length()) {
          val v = arr.optString(i).trim()
          if (v.isNotEmpty()) cols += v
        }
      }
      val tTemplates = mutableListOf<TermsTemplateItem>()
      val tArr = obj.optJSONArray("termsTemplates")
      if (tArr != null) {
        for (i in 0 until tArr.length()) {
          val o = tArr.optJSONObject(i) ?: continue
          val id = o.optString("id").trim()
          val title = o.optString("title").trim()
          val content = o.optString("content").trim()
          val docType = if (o.optString("docType").equals("QUOTATION", ignoreCase = true)) "QUOTATION" else "INVOICE"
          if (id.isNotEmpty() && title.isNotEmpty() && content.isNotEmpty()) {
            tTemplates += TermsTemplateItem(
              id = id,
              docType = docType,
              title = title,
              content = content,
              isDefault = o.optBoolean("isDefault", false),
              updatedAtMs = o.optLong("updatedAtMs", 0L),
            )
          }
        }
      }
      InvoiceExtendedConfig(
        customColumnHeaders = cols.take(3),
        invoiceCopyLabel = obj.optString("invoiceCopyLabel", "Original for Recipient").ifBlank { "Original for Recipient" },
        posAutoPrint = obj.optBoolean("posAutoPrint", false),
        useAppLanguageOnPdf = obj.optBoolean("useAppLanguageOnPdf", false),
        customHeaderEnabled = obj.optBoolean("customHeaderEnabled", false),
        customHeaderText = obj.optString("customHeaderText", ""),
        customHeaderImagePath = obj.optString("customHeaderImagePath", ""),
        customFooterEnabled = obj.optBoolean("customFooterEnabled", false),
        customFooterText = obj.optString("customFooterText", ""),
        customFooterImagePath = obj.optString("customFooterImagePath", ""),
        signatureImagePathOverride = obj.optString("signatureImagePathOverride", ""),
        signatureRemoved = obj.optBoolean("signatureRemoved", false),
        signatureMode = obj.optString("signatureMode", ""),
        typedSignatureText = obj.optString("typedSignatureText", ""),
        typedSignatureStyle = obj.optString("typedSignatureStyle", ""),
        typedSignatureColorHex = obj.optString("typedSignatureColorHex", ""),
        themeIdOverride = obj.optString("themeIdOverride", ""),
        themeColorHexOverride = obj.optString("themeColorHexOverride", ""),
        termsTemplates = tTemplates.take(10),
        termsTemplateId = obj.optString("termsTemplateId", ""),
        termsTextOverride = obj.optString("termsTextOverride", ""),
      )
    }.getOrDefault(InvoiceExtendedConfig())
  }

  fun encodeInvoiceConfig(cfg: InvoiceExtendedConfig): String =
    org.json.JSONObject().apply {
      put("customColumnHeaders", org.json.JSONArray(cfg.customColumnHeaders.map { it.trim() }.filter { it.isNotEmpty() }.take(3)))
      put("invoiceCopyLabel", cfg.invoiceCopyLabel.trim().ifBlank { "Original for Recipient" })
      put("posAutoPrint", cfg.posAutoPrint)
      put("useAppLanguageOnPdf", cfg.useAppLanguageOnPdf)
      if (cfg.customHeaderEnabled) put("customHeaderEnabled", true)
      if (cfg.customHeaderText.isNotBlank()) put("customHeaderText", cfg.customHeaderText.trim().take(240))
      if (cfg.customHeaderImagePath.isNotBlank()) put("customHeaderImagePath", cfg.customHeaderImagePath)
      if (cfg.customFooterEnabled) put("customFooterEnabled", true)
      if (cfg.customFooterText.isNotBlank()) put("customFooterText", cfg.customFooterText.trim().take(240))
      if (cfg.customFooterImagePath.isNotBlank()) put("customFooterImagePath", cfg.customFooterImagePath)
      if (cfg.signatureImagePathOverride.isNotBlank()) put("signatureImagePathOverride", cfg.signatureImagePathOverride)
      if (cfg.signatureRemoved) put("signatureRemoved", true)
      if (cfg.signatureMode.isNotBlank()) put("signatureMode", cfg.signatureMode)
      if (cfg.typedSignatureText.isNotBlank()) put("typedSignatureText", cfg.typedSignatureText.trim().take(64))
      if (cfg.typedSignatureStyle.isNotBlank()) put("typedSignatureStyle", cfg.typedSignatureStyle)
      if (cfg.typedSignatureColorHex.isNotBlank()) put("typedSignatureColorHex", cfg.typedSignatureColorHex)
      if (cfg.themeIdOverride.isNotBlank()) put("themeIdOverride", cfg.themeIdOverride)
      if (cfg.themeColorHexOverride.isNotBlank()) put("themeColorHexOverride", cfg.themeColorHexOverride)
      if (cfg.termsTemplates.isNotEmpty()) {
        val arr = org.json.JSONArray()
        cfg.termsTemplates.take(10).forEach { tpl ->
          val cleanDocType = if (tpl.docType.equals("QUOTATION", ignoreCase = true)) "QUOTATION" else "INVOICE"
          arr.put(org.json.JSONObject().apply {
            put("id", tpl.id.take(40))
            put("docType", cleanDocType)
            put("title", tpl.title.trim().take(60))
            put("content", tpl.content.trim().take(600))
            if (tpl.isDefault) put("isDefault", true)
            if (tpl.updatedAtMs > 0L) put("updatedAtMs", tpl.updatedAtMs)
          })
        }
        put("termsTemplates", arr)
      }
      if (cfg.termsTemplateId.isNotBlank()) put("termsTemplateId", cfg.termsTemplateId.take(40))
      if (cfg.termsTextOverride.isNotBlank()) put("termsTextOverride", cfg.termsTextOverride.trim().take(1200))
    }.toString()

  /**
   * Resolves the Terms & Conditions category strictly separated between QUOTATION and INVOICE.
   * Quotations do NOT automatically inherit Invoice terms.
   */
  fun termsDocTypeForVoucher(voucherTypeCode: String?): String =
    when (VoucherType.fromCode(voucherTypeCode)) {
      VoucherType.QUOTATION, VoucherType.PROFORMA -> "QUOTATION"
      else -> "INVOICE"
    }

  fun resolveDefaultTermsText(
    businessTerms: String,
    bizConfig: InvoiceExtendedConfig,
    voucherTypeCode: String?,
  ): String {
    val docType = termsDocTypeForVoucher(voucherTypeCode)
    val matching = bizConfig.termsTemplates.filter { it.docType.equals(docType, ignoreCase = true) }
    val explicitDefault = matching.firstOrNull { it.isDefault }?.content
    if (!explicitDefault.isNullOrBlank()) return explicitDefault
    // Only fall back to legacy business.termsAndConditions for INVOICE documents (never leak invoice terms onto quotations)
    return if (docType == "INVOICE") businessTerms else ""
  }

  fun parseExtraCharges(json: String): List<NamedChargeItem> {
    if (json.isBlank()) return emptyList()
    return runCatching {
      val arr = org.json.JSONArray(json)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          val name = o.optString("name").trim()
          val amt = o.optLong("amountPaise", 0L)
          if (name.isNotEmpty() && amt > 0L) add(NamedChargeItem(name, amt))
        }
      }
    }.getOrDefault(emptyList())
  }

  fun encodeExtraCharges(items: List<NamedChargeItem>): String {
    val clean = items.filter { it.name.isNotBlank() && it.amountPaise > 0L }
    if (clean.isEmpty()) return ""
    return org.json.JSONArray().apply {
      clean.forEach { ch ->
        put(org.json.JSONObject().apply {
          put("name", ch.name.trim().take(40))
          put("amountPaise", ch.amountPaise)
        })
      }
    }.toString()
  }

  fun parseLineColumnValues(json: String): Map<String, String> {
    if (json.isBlank()) return emptyMap()
    return runCatching {
      val obj = org.json.JSONObject(json)
      buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val v = obj.optString(k).trim()
          if (v.isNotEmpty()) put(k, v)
        }
      }
    }.getOrDefault(emptyMap())
  }

  fun encodeLineColumnValues(values: Map<String, String>): String {
    val clean = values.filterValues { it.isNotBlank() }
    if (clean.isEmpty()) return ""
    return org.json.JSONObject().apply {
      clean.forEach { (k, v) -> put(k, v.trim().take(40)) }
    }.toString()
  }
}
