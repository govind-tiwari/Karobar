package com.example

import com.example.domain.GstCalculator
import com.example.domain.IndianStates
import com.example.domain.InvoiceLineInput
import com.example.domain.SupplyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun `QA-GST-01 intra-state calculation splits CGST and SGST evenly`() {
    val result =
      GstCalculator.calculateInvoice(
        lines =
          listOf(
            InvoiceLineInput(
              itemId = "i1",
              name = "Steel Rod",
              hsnSac = "7214",
              unit = "PCS",
              qtyMilli = 2000L, // 2 units
              ratePaise = 50_000L, // ₹500.00
              discountPaise = 10_000L, // ₹100.00 (10%)
              taxRateBps = 1800, // 18%
              taxInclusive = false,
            )
          ),
        businessStateCode = "27",
        partyStateCode = "27",
        gstInvoice = true,
        autoRoundOff = true,
      )

    assertEquals(SupplyType.INTRA_STATE, result.supplyType)
    assertEquals(90_000L, result.subtotalPaise) // ₹900.00
    assertEquals(8_100L, result.cgstPaise) // ₹81.00
    assertEquals(8_100L, result.sgstPaise) // ₹81.00
    assertEquals(0L, result.igstPaise)
    assertEquals(106_200L, result.grandTotalPaise) // ₹1,062.00
  }

  @Test
  fun `QA-GST-02 inter-state calculation applies full IGST`() {
    val result =
      GstCalculator.calculateInvoice(
        lines =
          listOf(
            InvoiceLineInput(
              itemId = "i2",
              name = "Consulting Service",
              hsnSac = "9983",
              unit = "HRS",
              qtyMilli = 1000L,
              ratePaise = 100_000L, // ₹1,000.00
              discountPaise = 0L,
              taxRateBps = 1200, // 12%
              taxInclusive = false,
            )
          ),
        businessStateCode = "27",
        partyStateCode = "29",
        gstInvoice = true,
        autoRoundOff = true,
      )

    assertEquals(SupplyType.INTER_STATE, result.supplyType)
    assertEquals(100_000L, result.subtotalPaise)
    assertEquals(0L, result.cgstPaise)
    assertEquals(0L, result.sgstPaise)
    assertEquals(12_000L, result.igstPaise) // ₹120.00
    assertEquals(112_000L, result.grandTotalPaise) // ₹1,120.00
  }

  @Test
  fun `tax-inclusive reverse calculation extracts taxable value and tax`() {
    val result =
      GstCalculator.calculateInvoice(
        lines =
          listOf(
            InvoiceLineInput(
              itemId = "i3",
              name = "Packaged Item",
              hsnSac = "2106",
              unit = "BOX",
              qtyMilli = 1000L,
              ratePaise = 11_800L, // ₹118.00 inclusive of 18% GST
              discountPaise = 0L,
              taxRateBps = 1800,
              taxInclusive = true,
            )
          ),
        businessStateCode = "27",
        partyStateCode = "27",
        gstInvoice = true,
        autoRoundOff = false,
      )

    assertEquals(10_000L, result.subtotalPaise) // ₹100.00
    assertEquals(900L, result.cgstPaise) // ₹9.00
    assertEquals(900L, result.sgstPaise) // ₹9.00
    assertEquals(11_800L, result.grandTotalPaise)
  }

  @Test
  fun `non-GST bill of supply zeros all taxes and applies auto round-off`() {
    val result =
      GstCalculator.calculateInvoice(
        lines =
          listOf(
            InvoiceLineInput(
              itemId = "i4",
              name = "Exempt Grain",
              hsnSac = "1001",
              unit = "KG",
              qtyMilli = 1500L, // 1.5 KG
              ratePaise = 3_370L, // ₹33.70 -> 50.55 -> ₹50.55
              discountPaise = 0L,
              taxRateBps = 1800,
              taxInclusive = false,
            )
          ),
        businessStateCode = "07",
        partyStateCode = "07",
        gstInvoice = false,
        autoRoundOff = true,
      )

    assertEquals(0L, result.cgstPaise)
    assertEquals(0L, result.sgstPaise)
    assertEquals(0L, result.igstPaise)
    assertEquals(5_055L, result.subtotalPaise)
    assertEquals(45L, result.roundOffPaise)
    assertEquals(5_100L, result.grandTotalPaise)
  }

  @Test
  fun `indian formatting, words, and GSTIN validation work accurately`() {
    assertEquals("₹1,23,456.78", GstCalculator.formatInr(12_345_678L))
    assertEquals("Rupees One Thousand Sixty Two Only", GstCalculator.amountInWords(106_200L))
    assertTrue(IndianStates.isValidGstin("27ABCDE1234F1Z5"))
    assertEquals("27", IndianStates.fromGstin("27ABCDE1234F1Z5")?.code)
    assertFalse(IndianStates.isValidGstin("99ABCDE1234F1Z5"))
    assertFalse(IndianStates.isValidGstin("INVALID"))
  }
}
