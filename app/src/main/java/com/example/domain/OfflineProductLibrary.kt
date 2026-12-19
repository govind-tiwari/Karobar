package com.example.domain

/**
 * Curated offline Indian retail & wholesale starter item presets (`navigation_product_library` parity).
 * Zero cloud APIs or paid product database required.
 */
data class StarterProductTemplate(
  val categoryGroup: String,
  val name: String,
  val hsnSac: String,
  val unit: String,
  val salePricePaise: Long,
  val purchasePricePaise: Long,
  val taxRateBps: Int,
  val isService: Boolean = false,
)

object OfflineProductLibrary {
  val industries = listOf(
    "Kirana & FMCG",
    "Electronics & Mobile",
    "Pharmacy & Healthcare",
    "Apparel & Footwear",
    "Hardware & Electrical",
  )

  val presets: List<StarterProductTemplate> = listOf(
    // Kirana & FMCG
    StarterProductTemplate("Kirana & FMCG", "Basmati Rice (5 kg Pack)", "1001", "BAG", 55_000L, 47_000L, 0),
    StarterProductTemplate("Kirana & FMCG", "Sunflower Cooking Oil (1 L)", "1512", "LTR", 15_500L, 13_800L, 500),
    StarterProductTemplate("Kirana & FMCG", "Toor Dal (1 kg)", "0713", "KG", 16_000L, 14_000L, 0),
    StarterProductTemplate("Kirana & FMCG", "Refined Sugar (1 kg)", "1701", "KG", 4_800L, 4_200L, 500),
    StarterProductTemplate("Kirana & FMCG", "Assam CTC Tea (250 g)", "0901", "PKT", 12_000L, 9_800L, 500),
    StarterProductTemplate("Kirana & FMCG", "Laundry Detergent (1 kg)", "3401", "PKT", 14_500L, 11_500L, 1800),

    // Electronics & Mobile
    StarterProductTemplate("Electronics & Mobile", "USB-C Fast Charger 25W", "8504", "PCS", 99_900L, 65_000L, 1800),
    StarterProductTemplate("Electronics & Mobile", "Wireless Earbuds TWS", "8518", "PCS", 149_900L, 95_000L, 1800),
    StarterProductTemplate("Electronics & Mobile", "Dual-Band Wi-Fi Router", "8517", "PCS", 189_900L, 142_000L, 1800),
    StarterProductTemplate("Electronics & Mobile", "Tempered Screen Guard", "3923", "PCS", 19_900L, 6_000L, 1800),
    StarterProductTemplate("Electronics & Mobile", "Laptop Service & OS Setup", "9983", "NOS", 80_000L, 0L, 1800, isService = true),

    // Pharmacy & Healthcare
    StarterProductTemplate("Pharmacy & Healthcare", "Paracetamol 650mg Strip (15 Tabs)", "3004", "PKT", 3_200L, 2_200L, 1200),
    StarterProductTemplate("Pharmacy & Healthcare", "Relief Cough Syrup 100ml", "3004", "PCS", 11_500L, 8_200L, 1200),
    StarterProductTemplate("Pharmacy & Healthcare", "Digital Thermometer", "9025", "PCS", 24_900L, 16_000L, 1800),
    StarterProductTemplate("Pharmacy & Healthcare", "Multivitamin Capsules (30s)", "2106", "BOX", 34_900L, 25_000L, 1800),

    // Apparel & Footwear
    StarterProductTemplate("Apparel & Footwear", "Cotton Crew T-Shirt", "6109", "PCS", 49_900L, 32_000L, 500),
    StarterProductTemplate("Apparel & Footwear", "Men's Slim Denim Jeans", "6203", "PCS", 129_900L, 82_000L, 1200),
    StarterProductTemplate("Apparel & Footwear", "Everyday Running Shoes", "6403", "PCS", 159_900L, 105_000L, 1200),
    StarterProductTemplate("Apparel & Footwear", "Cotton Socks (Pack of 3)", "6115", "SET", 24_900L, 15_000L, 500),

    // Hardware & Electrical
    StarterProductTemplate("Hardware & Electrical", "LED Bulb 9W Cool White", "8539", "PCS", 12_000L, 7_800L, 1800),
    StarterProductTemplate("Hardware & Electrical", "PVC Plumbing Pipe 2m", "3917", "PCS", 28_000L, 21_000L, 1800),
    StarterProductTemplate("Hardware & Electrical", "FR Copper Wire Coil (90m)", "8544", "BOX", 185_000L, 152_000L, 1800),
    StarterProductTemplate("Hardware & Electrical", "Hex Bolt & Nut Assortment", "7318", "KG", 19_000L, 14_000L, 1800),
    StarterProductTemplate("Hardware & Electrical", "OPC Cement Bag 50kg", "2523", "BAG", 41_000L, 36_500L, 2800),
  )

  fun forIndustry(industry: String): List<StarterProductTemplate> =
    if (industry == "All") presets else presets.filter { it.categoryGroup == industry }
}
