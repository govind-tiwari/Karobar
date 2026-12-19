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
  SALES_INVOICE("SALES_INVOICE", "Sales Invoice", "Invoice", "LB-", -1, +1, true),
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
