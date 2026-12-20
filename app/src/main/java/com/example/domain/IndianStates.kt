package com.example.domain

data class IndianState(
  val code: String,
  val name: String,
)

object IndianStates {
  val all: List<IndianState> =
    listOf(
      IndianState("01", "Jammu & Kashmir"),
      IndianState("02", "Himachal Pradesh"),
      IndianState("03", "Punjab"),
      IndianState("04", "Chandigarh"),
      IndianState("05", "Uttarakhand"),
      IndianState("06", "Haryana"),
      IndianState("07", "Delhi"),
      IndianState("08", "Rajasthan"),
      IndianState("09", "Uttar Pradesh"),
      IndianState("10", "Bihar"),
      IndianState("11", "Sikkim"),
      IndianState("12", "Arunachal Pradesh"),
      IndianState("13", "Nagaland"),
      IndianState("14", "Manipur"),
      IndianState("15", "Mizoram"),
      IndianState("16", "Tripura"),
      IndianState("17", "Meghalaya"),
      IndianState("18", "Assam"),
      IndianState("19", "West Bengal"),
      IndianState("20", "Jharkhand"),
      IndianState("21", "Odisha"),
      IndianState("22", "Chhattisgarh"),
      IndianState("23", "Madhya Pradesh"),
      IndianState("24", "Gujarat"),
      IndianState("26", "Dadra & Nagar Haveli and Daman & Diu"),
      IndianState("27", "Maharashtra"),
      IndianState("29", "Karnataka"),
      IndianState("30", "Goa"),
      IndianState("31", "Lakshadweep"),
      IndianState("32", "Kerala"),
      IndianState("33", "Tamil Nadu"),
      IndianState("34", "Puducherry"),
      IndianState("35", "Andaman & Nicobar Islands"),
      IndianState("36", "Telangana"),
      IndianState("37", "Andhra Pradesh"),
      IndianState("38", "Ladakh"),
      IndianState("97", "Other Territory"),
    )

  private val gstinRegex = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
  private val panRegex = Regex("^[A-Z]{5}[0-9]{4}[A-Z]{1}$")

  fun findByCode(code: String): IndianState? = all.firstOrNull { it.code == code.trim() }

  fun fromGstin(gstin: String): IndianState? {
    val clean = gstin.trim().uppercase()
    if (clean.length < 2) return null
    return findByCode(clean.substring(0, 2))
  }

  fun extractPanFromGstin(gstin: String): String? {
    val clean = gstin.trim().uppercase()
    if (clean.length < 12) return null
    val candidate = clean.substring(2, 12)
    return if (panRegex.matches(candidate)) candidate else null
  }

  fun isValidPan(pan: String): Boolean {
    val clean = pan.trim().uppercase()
    if (clean.isEmpty()) return true
    return panRegex.matches(clean)
  }

  private const val GSTIN_CHARSET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"

  fun isValidGstin(gstin: String): Boolean {
    val clean = gstin.trim().uppercase()
    if (clean.isEmpty()) return true
    return gstinRegex.matches(clean) && findByCode(clean.substring(0, 2)) != null
  }

  /**
   * Computes the official GSTN Mod-36 check digit for the first 14 characters of a GSTIN.
   */
  fun computeGstinCheckDigit(first14: String): Char? {
    val upper = first14.trim().uppercase()
    if (upper.length != 14) return null
    var sum = 0
    for (i in 0 until 14) {
      val codePoint = GSTIN_CHARSET.indexOf(upper[i])
      if (codePoint < 0) return null
      val factor = if (i % 2 == 0) 1 else 2
      val product = codePoint * factor
      sum += (product / 36) + (product % 36)
    }
    val remainder = sum % 36
    val checkCodePoint = (36 - remainder) % 36
    return GSTIN_CHARSET[checkCodePoint]
  }

  fun isValidGstinChecksum(gstin: String): Boolean {
    val clean = gstin.trim().uppercase()
    if (clean.length != 15 || !isValidGstin(clean)) return false
    val expected = computeGstinCheckDigit(clean.substring(0, 14)) ?: return false
    return clean[14] == expected
  }

  fun validateGstinForLookup(gstin: String): String? {
    val clean = gstin.trim().uppercase()
    if (clean.isEmpty()) return "Enter a 15-character GSTIN"
    if (clean.length != 15) return "GSTIN must be 15 characters (currently ${clean.length})"
    if (!gstinRegex.matches(clean)) return "Invalid GSTIN format (e.g. 10AFDPO0092A1ZB)"
    if (findByCode(clean.substring(0, 2)) == null) return "Invalid GSTIN state code '${clean.substring(0, 2)}'"
    if (!isValidGstinChecksum(clean)) return "Invalid GSTIN check digit — double-check the last character"
    return null
  }
}
