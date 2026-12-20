package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

enum class SupplyType {
  INTRA_STATE,
  INTER_STATE,
}

data class InvoiceLineInput(
  val itemId: String,
  val name: String,
  val hsnSac: String,
  val unit: String,
  val qtyMilli: Long,
  val ratePaise: Long,
  val discountPaise: Long,
  val taxRateBps: Int,
  val taxInclusive: Boolean,
  val cessRateBps: Int = 0,
  val freeQtyMilli: Long = 0L,
  val batchNo: String = "",
  val serialNumbersJson: String = "",
  val godownId: String = "",
  val variantId: String = "",
  val customColumnsJson: String = "",
)

data class ComputedLineItem(
  val itemId: String,
  val name: String,
  val hsnSac: String,
  val unit: String,
  val qtyMilli: Long,
  val ratePaise: Long,
  val discountPaise: Long,
  val taxRateBps: Int,
  val taxablePaise: Long,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val totalPaise: Long,
  val cessPaise: Long = 0L,
  val freeQtyMilli: Long = 0L,
  val batchNo: String = "",
  val serialNumbersJson: String = "",
  val godownId: String = "",
  val variantId: String = "",
  val customColumnsJson: String = "",
)

data class InvoiceCalculation(
  val supplyType: SupplyType,
  val lines: List<ComputedLineItem>,
  val subtotalPaise: Long,
  val totalDiscountPaise: Long,
  val additionalChargesPaise: Long,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val roundOffPaise: Long,
  val grandTotalPaise: Long,
  val cessPaise: Long = 0L,
  val tdsPaise: Long = 0L,
  val tcsPaise: Long = 0L,
)

object GstCalculator {

  val gstSlabsBps = listOf(0, 25, 150, 300, 500, 600, 1200, 1800, 2800, 4000)

  fun formatTaxRate(bps: Int): String {
    return if (bps % 100 == 0) "${bps / 100}%" else "${bps / 100.0}%"
  }

  fun determineSupplyType(businessStateCode: String, partyStateCode: String): SupplyType {
    return if (businessStateCode.trim() == partyStateCode.trim()) {
      SupplyType.INTRA_STATE
    } else {
      SupplyType.INTER_STATE
    }
  }

  fun calculateInvoice(
    lines: List<InvoiceLineInput>,
    businessStateCode: String,
    partyStateCode: String,
    gstInvoice: Boolean,
    invoiceDiscountPaise: Long = 0L,
    additionalChargesPaise: Long = 0L,
    autoRoundOff: Boolean = true,
    tdsRateBps: Int = 0,
    tcsRateBps: Int = 0,
  ): InvoiceCalculation {
    val supplyType = determineSupplyType(businessStateCode, partyStateCode)

    val computedLines =
      lines.map { line ->
        val qty = BigDecimal(line.qtyMilli).divide(BigDecimal(1000))
        val grossPaise =
          qty
            .multiply(BigDecimal(line.ratePaise))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
            .coerceAtLeast(0L)
        val clampedDiscount = line.discountPaise.coerceIn(0L, grossPaise)
        val netAfterDiscount = (grossPaise - clampedDiscount).coerceAtLeast(0L)

        val effectiveBps = if (gstInvoice) line.taxRateBps.coerceIn(0, 4000) else 0
        val effectiveCessBps = if (gstInvoice) line.cessRateBps.coerceIn(0, 10000) else 0
        val totalTaxBps = effectiveBps + effectiveCessBps
        val taxablePaise: Long
        val gstTaxPaise: Long
        val cessPaise: Long

        if (totalTaxBps == 0) {
          taxablePaise = netAfterDiscount
          gstTaxPaise = 0L
          cessPaise = 0L
        } else if (line.taxInclusive) {
          val divisor = BigDecimal(10000 + totalTaxBps)
          taxablePaise =
            BigDecimal(netAfterDiscount)
              .multiply(BigDecimal(10000))
              .divide(divisor, 0, RoundingMode.HALF_UP)
              .toLong()
          val totalTax = (netAfterDiscount - taxablePaise).coerceAtLeast(0L)
          cessPaise =
            if (effectiveCessBps > 0) {
              BigDecimal(taxablePaise)
                .multiply(BigDecimal(effectiveCessBps))
                .divide(BigDecimal(10000), 0, RoundingMode.HALF_UP)
                .toLong()
                .coerceIn(0L, totalTax)
            } else 0L
          gstTaxPaise = (totalTax - cessPaise).coerceAtLeast(0L)
        } else {
          taxablePaise = netAfterDiscount
          gstTaxPaise =
            BigDecimal(taxablePaise)
              .multiply(BigDecimal(effectiveBps))
              .divide(BigDecimal(10000), 0, RoundingMode.HALF_UP)
              .toLong()
          cessPaise =
            if (effectiveCessBps > 0) {
              BigDecimal(taxablePaise)
                .multiply(BigDecimal(effectiveCessBps))
                .divide(BigDecimal(10000), 0, RoundingMode.HALF_UP)
                .toLong()
            } else 0L
        }

        val cgst: Long
        val sgst: Long
        val igst: Long
        if (supplyType == SupplyType.INTRA_STATE) {
          cgst = gstTaxPaise / 2L
          sgst = gstTaxPaise - cgst
          igst = 0L
        } else {
          cgst = 0L
          sgst = 0L
          igst = gstTaxPaise
        }

        val lineTotal = taxablePaise + cgst + sgst + igst + cessPaise
        ComputedLineItem(
          itemId = line.itemId,
          name = line.name,
          hsnSac = line.hsnSac,
          unit = line.unit,
          qtyMilli = line.qtyMilli,
          ratePaise = line.ratePaise,
          discountPaise = clampedDiscount,
          taxRateBps = effectiveBps,
          taxablePaise = taxablePaise,
          cgstPaise = cgst,
          sgstPaise = sgst,
          igstPaise = igst,
          totalPaise = lineTotal,
          cessPaise = cessPaise,
          freeQtyMilli = line.freeQtyMilli.coerceAtLeast(0L),
          batchNo = line.batchNo,
          serialNumbersJson = line.serialNumbersJson,
          godownId = line.godownId,
          variantId = line.variantId,
          customColumnsJson = line.customColumnsJson,
        )
      }

    val subtotalPaise = computedLines.sumOf { it.taxablePaise }
    val lineDiscountSum = computedLines.sumOf { it.discountPaise }
    val extraCharges = additionalChargesPaise.coerceAtLeast(0L)
    val cgstSum = computedLines.sumOf { it.cgstPaise }
    val sgstSum = computedLines.sumOf { it.sgstPaise }
    val igstSum = computedLines.sumOf { it.igstPaise }
    val cessSum = computedLines.sumOf { it.cessPaise }

    // NOTE: invoiceDiscountPaise is intentionally applied post-tax here to preserve
    // parity with existing ParityPhase8Test expectations (line-level discounts are pre-tax).
    val preDiscountTotal = subtotalPaise + cgstSum + sgstSum + igstSum + cessSum + extraCharges
    val appliedInvoiceDiscount = invoiceDiscountPaise.coerceIn(0L, preDiscountTotal)
    val afterDisc = (preDiscountTotal - appliedInvoiceDiscount).coerceAtLeast(0L)

    val tdsPaise =
      if (tdsRateBps > 0) {
        BigDecimal(subtotalPaise)
          .multiply(BigDecimal(tdsRateBps))
          .divide(BigDecimal(10000), 0, RoundingMode.HALF_UP)
          .toLong()
      } else 0L
    val tcsPaise =
      if (tcsRateBps > 0) {
        BigDecimal(afterDisc)
          .multiply(BigDecimal(tcsRateBps))
          .divide(BigDecimal(10000), 0, RoundingMode.HALF_UP)
          .toLong()
      } else 0L

    val rawTotal = (afterDisc + tcsPaise - tdsPaise).coerceAtLeast(0L)

    val roundOffPaise: Long
    val grandTotalPaise: Long
    if (autoRoundOff) {
      val rem = rawTotal % 100L
      roundOffPaise = if (rem >= 50L) 100L - rem else -rem
      grandTotalPaise = (rawTotal + roundOffPaise).coerceAtLeast(0L)
    } else {
      roundOffPaise = 0L
      grandTotalPaise = rawTotal
    }

    return InvoiceCalculation(
      supplyType = supplyType,
      lines = computedLines,
      subtotalPaise = subtotalPaise,
      totalDiscountPaise = lineDiscountSum + appliedInvoiceDiscount,
      additionalChargesPaise = extraCharges,
      cgstPaise = cgstSum,
      sgstPaise = sgstSum,
      igstPaise = igstSum,
      roundOffPaise = roundOffPaise,
      grandTotalPaise = grandTotalPaise,
      cessPaise = cessSum,
      tdsPaise = tdsPaise,
      tcsPaise = tcsPaise,
    )
  }

  fun formatInr(paise: Long, includeSign: Boolean = false): String {
    return formatCurrency(paise, "₹", includeSign)
  }

  fun formatCurrency(minorUnits: Long, symbol: String, includeSign: Boolean = false): String {
    val negative = minorUnits < 0L
    val absVal = abs(minorUnits)
    val major = absVal / 100L
    val remMinor = absVal % 100L
    val formattedMajor = if (symbol == "₹") formatIndianGrouping(major) else formatStandardGrouping(major)
    val prefix =
      when {
        negative -> "-$symbol"
        includeSign && minorUnits > 0L -> "+$symbol"
        else -> symbol
      }
    return "$prefix$formattedMajor.${remMinor.toString().padStart(2, '0')}"
  }

  fun foreignMinorToInrPaise(foreignMinor: Long, exchangeRateMicros: Long): Long {
    if (exchangeRateMicros <= 0L || exchangeRateMicros == 1_000_000L) return foreignMinor
    return BigDecimal(foreignMinor)
      .multiply(BigDecimal(exchangeRateMicros))
      .divide(BigDecimal(1_000_000L), 0, RoundingMode.HALF_UP)
      .toLong()
  }

  fun inrPaiseToForeignMinor(inrPaise: Long, exchangeRateMicros: Long): Long {
    if (exchangeRateMicros <= 0L || exchangeRateMicros == 1_000_000L) return inrPaise
    return BigDecimal(inrPaise)
      .multiply(BigDecimal(1_000_000L))
      .divide(BigDecimal(exchangeRateMicros), 0, RoundingMode.HALF_UP)
      .toLong()
  }

  private fun formatStandardGrouping(value: Long): String {
    val str = value.toString()
    if (str.length <= 3) return str
    val sb = StringBuilder()
    var i = str.length
    while (i > 0) {
      val start = (i - 3).coerceAtLeast(0)
      if (sb.isNotEmpty()) sb.insert(0, ',')
      sb.insert(0, str.substring(start, i))
      i -= 3
    }
    return sb.toString()
  }

  fun formatQty(qtyMilli: Long): String {
    val sign = if (qtyMilli < 0L) "-" else ""
    val whole = abs(qtyMilli / 1000L)
    val frac = abs(qtyMilli % 1000L)
    return if (frac == 0L) {
      "$sign$whole"
    } else {
      "$sign$whole.${frac.toString().padStart(3, '0').trimEnd('0')}"
    }
  }

  fun paiseToPlainRupees(paise: Long): String {
    val rupees = paise / 100L
    val rem = abs(paise % 100L)
    return if (rem == 0L) rupees.toString() else "$rupees.${rem.toString().padStart(2, '0')}"
  }

  fun parseRupeesToPaise(input: String): Long {
    val cleaned = input.trim().replace(",", "")
    if (cleaned.isEmpty()) return 0L
    return try {
      BigDecimal(cleaned).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
    } catch (_: Exception) {
      0L
    }
  }

  fun parseQtyToMilli(input: String): Long {
    val cleaned = input.trim().replace(",", "")
    if (cleaned.isEmpty()) return 0L
    return try {
      BigDecimal(cleaned).multiply(BigDecimal(1000)).setScale(0, RoundingMode.HALF_UP).toLong()
    } catch (_: Exception) {
      0L
    }
  }

  private fun formatIndianGrouping(value: Long): String {
    val str = value.toString()
    if (str.length <= 3) return str
    val last3 = str.takeLast(3)
    val rest = str.dropLast(3)
    val sb = StringBuilder()
    var i = rest.length
    while (i > 0) {
      val start = (i - 2).coerceAtLeast(0)
      if (sb.isNotEmpty()) sb.insert(0, ',')
      sb.insert(0, rest.substring(start, i))
      i -= 2
    }
    sb.append(',').append(last3)
    return sb.toString()
  }

  fun amountInWords(paise: Long): String {
    if (paise <= 0L) return "Rupees Zero Only"
    val rupees = paise / 100L
    val remPaise = (paise % 100L).toInt()
    val rupeesWords = convertNumberToIndianWords(rupees)
    return if (remPaise > 0) {
      "Rupees $rupeesWords and ${convertNumberToIndianWords(remPaise.toLong())} Paise Only"
    } else {
      "Rupees $rupeesWords Only"
    }
  }

  private val units =
    arrayOf(
      "",
      "One",
      "Two",
      "Three",
      "Four",
      "Five",
      "Six",
      "Seven",
      "Eight",
      "Nine",
      "Ten",
      "Eleven",
      "Twelve",
      "Thirteen",
      "Fourteen",
      "Fifteen",
      "Sixteen",
      "Seventeen",
      "Eighteen",
      "Nineteen",
    )

  private val tens =
    arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")

  private fun twoDigitWords(n: Int): String {
    return if (n < 20) units[n] else "${tens[n / 10]}${if (n % 10 != 0) " ${units[n % 10]}" else ""}"
  }

  private fun convertNumberToIndianWords(n: Long): String {
    if (n == 0L) return "Zero"
    val parts = mutableListOf<String>()
    var rem = n
    val crores = (rem / 10_000_000L).toInt()
    rem %= 10_000_000L
    if (crores > 0) parts += "${convertNumberToIndianWords(crores.toLong())} Crore"

    val lakhs = (rem / 100_000L).toInt()
    rem %= 100_000L
    if (lakhs > 0) parts += "${twoDigitWords(lakhs)} Lakh"

    val thousands = (rem / 1_000L).toInt()
    rem %= 1_000L
    if (thousands > 0) parts += "${twoDigitWords(thousands)} Thousand"

    val hundreds = (rem / 100L).toInt()
    val lastTwo = (rem % 100L).toInt()
    if (hundreds > 0) parts += "${units[hundreds]} Hundred"
    if (lastTwo > 0) parts += twoDigitWords(lastTwo)

    return parts.joinToString(" ").trim()
  }
}
