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
)

object GstCalculator {

  val gstSlabsBps = listOf(0, 500, 1200, 1800, 2800)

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

        val effectiveBps = if (gstInvoice) line.taxRateBps.coerceIn(0, 2800) else 0
        val taxablePaise: Long
        val taxPaise: Long

        if (effectiveBps == 0) {
          taxablePaise = netAfterDiscount
          taxPaise = 0L
        } else if (line.taxInclusive) {
          val divisor = BigDecimal(10000 + effectiveBps)
          taxablePaise =
            BigDecimal(netAfterDiscount)
              .multiply(BigDecimal(10000))
              .divide(divisor, 0, RoundingMode.HALF_UP)
              .toLong()
          taxPaise = (netAfterDiscount - taxablePaise).coerceAtLeast(0L)
        } else {
          taxablePaise = netAfterDiscount
          taxPaise =
            BigDecimal(taxablePaise)
              .multiply(BigDecimal(effectiveBps))
              .divide(BigDecimal(10000), 0, RoundingMode.HALF_UP)
              .toLong()
        }

        val cgst: Long
        val sgst: Long
        val igst: Long
        if (supplyType == SupplyType.INTRA_STATE) {
          cgst = taxPaise / 2L
          sgst = taxPaise - cgst
          igst = 0L
        } else {
          cgst = 0L
          sgst = 0L
          igst = taxPaise
        }

        val lineTotal = taxablePaise + cgst + sgst + igst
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
        )
      }

    val subtotalPaise = computedLines.sumOf { it.taxablePaise }
    val lineDiscountSum = computedLines.sumOf { it.discountPaise }
    val extraCharges = additionalChargesPaise.coerceAtLeast(0L)
    val cgstSum = computedLines.sumOf { it.cgstPaise }
    val sgstSum = computedLines.sumOf { it.sgstPaise }
    val igstSum = computedLines.sumOf { it.igstPaise }

    val preDiscountTotal = subtotalPaise + cgstSum + sgstSum + igstSum + extraCharges
    val appliedInvoiceDiscount = invoiceDiscountPaise.coerceIn(0L, preDiscountTotal)
    val rawTotal = (preDiscountTotal - appliedInvoiceDiscount).coerceAtLeast(0L)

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
    )
  }

  fun formatInr(paise: Long, includeSign: Boolean = false): String {
    val negative = paise < 0L
    val absPaise = abs(paise)
    val rupees = absPaise / 100L
    val remPaise = absPaise % 100L
    val formattedRupees = formatIndianGrouping(rupees)
    val prefix =
      when {
        negative -> "-₹"
        includeSign && paise > 0L -> "+₹"
        else -> "₹"
      }
    return "$prefix$formattedRupees.${remPaise.toString().padStart(2, '0')}"
  }

  fun formatQty(qtyMilli: Long): String {
    val whole = qtyMilli / 1000L
    val frac = abs(qtyMilli % 1000L)
    return if (frac == 0L) {
      whole.toString()
    } else {
      "$whole.${frac.toString().padStart(3, '0').trimEnd('0')}"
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
