package com.example.domain

import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class ProfitAndLossReport(
  val grossSalesPaise: Long,
  val salesReturnPaise: Long,
  val netSalesPaise: Long,
  val grossPurchasesPaise: Long,
  val purchaseReturnPaise: Long,
  val netPurchasesPaise: Long,
  val totalExpensesPaise: Long,
  val estimatedCogsPaise: Long,
  val grossProfitPaise: Long,
  val netProfitPaise: Long,
)

data class BillWiseProfitRow(
  val invoiceId: String,
  val invoiceNumber: String,
  val partyName: String,
  val dateMs: Long,
  val saleTaxablePaise: Long,
  val costPaise: Long,
  val profitPaise: Long,
)

data class BalanceSheetSnapshot(
  val cashAndBankPaise: Long,
  val receivablesPaise: Long,
  val closingStockCostPaise: Long,
  val totalAssetsPaise: Long,
  val payablesPaise: Long,
  val netWorthEstimatePaise: Long,
)

data class GstrSummary(
  val totalTaxablePaise: Long,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val cessPaise: Long,
  val b2bCount: Int,
  val b2cCount: Int,
  val cdnCount: Int,
)

object ReportsAndComplianceEngine {

  fun computeProfitAndLoss(
    vouchers: List<InvoiceWithLines>,
    expenses: List<ExpenseEntity>,
    itemsById: Map<String, ItemEntity>,
  ): ProfitAndLossReport {
    val active = vouchers.filter { it.invoice.status != "CANCELLED" && !it.invoice.deleted }
    val sales = active.filter { it.invoice.voucherType == VoucherType.SALES_INVOICE.code }
    val creditNotes = active.filter { it.invoice.voucherType == VoucherType.CREDIT_NOTE.code }
    val purchases = active.filter { it.invoice.voucherType == VoucherType.PURCHASE.code }
    val debitNotes = active.filter { it.invoice.voucherType == VoucherType.DEBIT_NOTE.code }

    val grossSales = sales.sumOf { it.invoice.subtotalPaise }
    val salesRet = creditNotes.sumOf { it.invoice.subtotalPaise }
    val netSales = grossSales - salesRet

    val grossPurch = purchases.sumOf { it.invoice.subtotalPaise }
    val purchRet = debitNotes.sumOf { it.invoice.subtotalPaise }
    val netPurch = grossPurch - purchRet

    val expTotal = expenses.filter { !it.deleted }.sumOf { it.amountPaise - it.gstPaise }

    val cogs =
      sales.sumOf { inv ->
        inv.lines.sumOf { line ->
          val purchaseRate = itemsById[line.itemId]?.purchasePricePaise ?: 0L
          BigDecimal(line.qtyMilli)
            .divide(BigDecimal(1000))
            .multiply(BigDecimal(purchaseRate))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
        }
      } -
        creditNotes.sumOf { inv ->
          inv.lines.sumOf { line ->
            val purchaseRate = itemsById[line.itemId]?.purchasePricePaise ?: 0L
            BigDecimal(line.qtyMilli)
              .divide(BigDecimal(1000))
              .multiply(BigDecimal(purchaseRate))
              .setScale(0, RoundingMode.HALF_UP)
              .toLong()
          }
        }

    val grossProfit = netSales - cogs
    val netProfit = grossProfit - expTotal
    return ProfitAndLossReport(
      grossSalesPaise = grossSales,
      salesReturnPaise = salesRet,
      netSalesPaise = netSales,
      grossPurchasesPaise = grossPurch,
      purchaseReturnPaise = purchRet,
      netPurchasesPaise = netPurch,
      totalExpensesPaise = expTotal,
      estimatedCogsPaise = cogs,
      grossProfitPaise = grossProfit,
      netProfitPaise = netProfit,
    )
  }

  fun computeBillWiseProfit(
    vouchers: List<InvoiceWithLines>,
    itemsById: Map<String, ItemEntity>,
  ): List<BillWiseProfitRow> {
    return vouchers
      .filter {
        it.invoice.status != "CANCELLED" &&
          !it.invoice.deleted &&
          it.invoice.voucherType == VoucherType.SALES_INVOICE.code
      }
      .map { inv ->
        val cost =
          inv.lines.sumOf { line ->
            val purchaseRate = itemsById[line.itemId]?.purchasePricePaise ?: 0L
            BigDecimal(line.qtyMilli)
              .divide(BigDecimal(1000))
              .multiply(BigDecimal(purchaseRate))
              .setScale(0, RoundingMode.HALF_UP)
              .toLong()
          }
        BillWiseProfitRow(
          invoiceId = inv.invoice.id,
          invoiceNumber = inv.invoice.invoiceNumber,
          partyName = inv.invoice.partyName,
          dateMs = inv.invoice.invoiceDateMs,
          saleTaxablePaise = inv.invoice.subtotalPaise,
          costPaise = cost,
          profitPaise = inv.invoice.subtotalPaise - cost,
        )
      }
  }

  fun computeBalanceSheet(
    accounts: List<BankAccountEntity>,
    partyBalances: List<Long>,
    items: List<ItemEntity>,
  ): BalanceSheetSnapshot {
    val cb = accounts.filter { !it.deleted }.sumOf { it.currentBalancePaise }
    val recv = partyBalances.filter { it > 0L }.sum()
    val pay = partyBalances.filter { it < 0L }.sumOf { -it }
    val stockVal =
      items
        .filter { !it.deleted && it.itemType == "PRODUCT" }
        .sumOf { item ->
          val unitCost = if (item.purchasePricePaise > 0L) item.purchasePricePaise else item.salePricePaise
          BigDecimal(item.stockQtyMilli)
            .divide(BigDecimal(1000))
            .multiply(BigDecimal(unitCost))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
        }
    val assets = cb + recv + stockVal
    return BalanceSheetSnapshot(
      cashAndBankPaise = cb,
      receivablesPaise = recv,
      closingStockCostPaise = stockVal,
      totalAssetsPaise = assets,
      payablesPaise = pay,
      netWorthEstimatePaise = assets - pay,
    )
  }

  fun computeGstrSummary(
    vouchers: List<InvoiceWithLines>,
    forSales: Boolean,
  ): GstrSummary {
    val targetTypes =
      if (forSales) setOf(VoucherType.SALES_INVOICE.code)
      else setOf(VoucherType.PURCHASE.code)
    val noteTypes =
      if (forSales) setOf(VoucherType.CREDIT_NOTE.code)
      else setOf(VoucherType.DEBIT_NOTE.code)

    val docs =
      vouchers.filter {
        it.invoice.status != "CANCELLED" &&
          !it.invoice.deleted &&
          it.invoice.gstInvoice &&
          it.invoice.voucherType in targetTypes
      }
    val notes =
      vouchers.filter {
        it.invoice.status != "CANCELLED" &&
          !it.invoice.deleted &&
          it.invoice.gstInvoice &&
          it.invoice.voucherType in noteTypes
      }

    val taxable = docs.sumOf { it.invoice.subtotalPaise } - notes.sumOf { it.invoice.subtotalPaise }
    val cgst = docs.sumOf { it.invoice.cgstPaise } - notes.sumOf { it.invoice.cgstPaise }
    val sgst = docs.sumOf { it.invoice.sgstPaise } - notes.sumOf { it.invoice.sgstPaise }
    val igst = docs.sumOf { it.invoice.igstPaise } - notes.sumOf { it.invoice.igstPaise }
    val cess = docs.sumOf { it.invoice.cessPaise } - notes.sumOf { it.invoice.cessPaise }

    val b2b = docs.count { it.invoice.partyGstin.isNotBlank() }
    val b2c = docs.size - b2b
    return GstrSummary(
      totalTaxablePaise = taxable,
      cgstPaise = cgst,
      sgstPaise = sgst,
      igstPaise = igst,
      cessPaise = cess,
      b2bCount = b2b,
      b2cCount = b2c,
      cdnCount = notes.size,
    )
  }

  /**
   * Builds GST Portal-compatible GSTR-1 JSON for offline upload on gst.gov.in.
   */
  fun buildGstr1Json(
    business: BusinessEntity,
    vouchers: List<InvoiceWithLines>,
    fpMonthYear: String, // "MMYYYY" e.g. "122026"
  ): String {
    val dateFmt = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH)
    val sales =
      vouchers.filter {
        it.invoice.status != "CANCELLED" &&
          !it.invoice.deleted &&
          it.invoice.gstInvoice &&
          it.invoice.voucherType == VoucherType.SALES_INVOICE.code
      }
    val creditNotes =
      vouchers.filter {
        it.invoice.status != "CANCELLED" &&
          !it.invoice.deleted &&
          it.invoice.gstInvoice &&
          it.invoice.voucherType == VoucherType.CREDIT_NOTE.code
      }

    // B2B grouped by buyer GSTIN
    val b2bGroups = sales.filter { it.invoice.partyGstin.isNotBlank() }.groupBy { it.invoice.partyGstin }
    val b2bArray = JSONArray()
    for ((ctin, invList) in b2bGroups) {
      val invArr = JSONArray()
      for (item in invList) {
        val inv = item.invoice
        val itms = JSONArray()
        item.lines.groupBy { it.taxRateBps }.entries.forEachIndexed { idx, (rateBps, lines) ->
          val txval = lines.sumOf { it.taxablePaise } / 100.0
          val camt = lines.sumOf { it.cgstPaise } / 100.0
          val samt = lines.sumOf { it.sgstPaise } / 100.0
          val iamt = lines.sumOf { it.igstPaise } / 100.0
          val csamt = lines.sumOf { it.cessPaise } / 100.0
          itms.put(
            JSONObject().apply {
              put("num", idx + 1)
              put(
                "itm_det",
                JSONObject().apply {
                  put("rt", rateBps / 100.0)
                  put("txval", round2(txval))
                  if (inv.supplyType == SupplyType.INTER_STATE.name) {
                    put("iamt", round2(iamt))
                  } else {
                    put("camt", round2(camt))
                    put("samt", round2(samt))
                  }
                  put("csamt", round2(csamt))
                },
              )
            }
          )
        }
        invArr.put(
          JSONObject().apply {
            put("inum", inv.invoiceNumber)
            put("idt", dateFmt.format(Date(inv.invoiceDateMs)))
            put("val", round2(inv.grandTotalPaise / 100.0))
            put("pos", inv.partyStateCode)
            put("rchrg", "N")
            put("inv_typ", "R")
            put("itms", itms)
          }
        )
      }
      b2bArray.put(
        JSONObject().apply {
          put("ctin", ctin)
          put("inv", invArr)
        }
      )
    }

    // B2CL (Inter-state > 2,50,000 without GSTIN) vs B2CS
    val b2cAll = sales.filter { it.invoice.partyGstin.isBlank() }
    val b2clList =
      b2cAll.filter {
        it.invoice.supplyType == SupplyType.INTER_STATE.name && it.invoice.grandTotalPaise > 25_000_000L
      }
    val b2csList = b2cAll - b2clList.toSet()

    val b2csArray = JSONArray()
    val b2csAgg = mutableMapOf<Triple<String, String, Int>, MutableList<ComputedLineTotals>>()
    for (item in b2csList) {
      val inv = item.invoice
      val splyTy = if (inv.supplyType == SupplyType.INTER_STATE.name) "INTER" else "INTRA"
      for (line in item.lines) {
        val key = Triple(inv.partyStateCode, splyTy, line.taxRateBps)
        b2csAgg
          .getOrPut(key) { mutableListOf() }
          .add(ComputedLineTotals(line.taxablePaise, line.cgstPaise, line.sgstPaise, line.igstPaise, line.cessPaise))
      }
    }
    for ((key, rows) in b2csAgg) {
      b2csArray.put(
        JSONObject().apply {
          put("sply_ty", key.second)
          put("pos", key.first)
          put("typ", "OE")
          put("rt", key.third / 100.0)
          put("txval", round2(rows.sumOf { it.tx } / 100.0))
          if (key.second == "INTER") {
            put("iamt", round2(rows.sumOf { it.igst } / 100.0))
          } else {
            put("camt", round2(rows.sumOf { it.cgst } / 100.0))
            put("samt", round2(rows.sumOf { it.sgst } / 100.0))
          }
          put("csamt", round2(rows.sumOf { it.cess } / 100.0))
        }
      )
    }

    // HSN summary
    val hsnAgg = mutableMapOf<Pair<String, Int>, MutableList<HsnAccum>>()
    for (item in sales) {
      for (line in item.lines) {
        val hsn = line.hsnSac.ifBlank { "9997" }
        hsnAgg
          .getOrPut(hsn to line.taxRateBps) { mutableListOf() }
          .add(
            HsnAccum(
              uqc = line.unit.ifBlank { "PCS" },
              qty = line.qtyMilli / 1000.0,
              valAmt = line.totalPaise / 100.0,
              txval = line.taxablePaise / 100.0,
              cgst = line.cgstPaise / 100.0,
              sgst = line.sgstPaise / 100.0,
              igst = line.igstPaise / 100.0,
              cess = line.cessPaise / 100.0,
            )
          )
      }
    }
    val hsnData = JSONArray()
    hsnAgg.entries.forEachIndexed { idx, (key, list) ->
      hsnData.put(
        JSONObject().apply {
          put("num", idx + 1)
          put("hsn_sc", key.first)
          put("uqc", list.first().uqc)
          put("qty", round2(list.sumOf { it.qty }))
          put("rt", key.second / 100.0)
          put("val", round2(list.sumOf { it.valAmt }))
          put("txval", round2(list.sumOf { it.txval }))
          put("iamt", round2(list.sumOf { it.igst }))
          put("camt", round2(list.sumOf { it.cgst }))
          put("samt", round2(list.sumOf { it.sgst }))
          put("csamt", round2(list.sumOf { it.cess }))
        }
      )
    }

    // CDNR (Credit Notes to registered parties)
    val cdnrArray = JSONArray()
    creditNotes
      .filter { it.invoice.partyGstin.isNotBlank() }
      .groupBy { it.invoice.partyGstin }
      .forEach { (ctin, list) ->
        val ntArr = JSONArray()
        list.forEach { item ->
          val inv = item.invoice
          ntArr.put(
            JSONObject().apply {
              put("nt_num", inv.invoiceNumber)
              put("nt_dt", dateFmt.format(Date(inv.invoiceDateMs)))
              put("ntty", "C")
              put("val", round2(inv.grandTotalPaise / 100.0))
              put("pos", inv.partyStateCode)
            }
          )
        }
        cdnrArray.put(JSONObject().apply { put("ctin", ctin); put("nt", ntArr) })
      }

    val root =
      JSONObject().apply {
        put("gstin", business.gstin)
        put("fp", fpMonthYear)
        put("version", "GST3.0.4")
        put("b2b", b2bArray)
        put("b2cs", b2csArray)
        if (cdnrArray.length() > 0) put("cdnr", cdnrArray)
        put("hsn", JSONObject().apply { put("data", hsnData) })
      }
    return root.toString(2)
  }

  /**
   * Builds Tally Prime / ERP 9 compatible XML envelope for vouchers.
   */
  fun buildTallyXml(
    business: BusinessEntity,
    vouchers: List<InvoiceWithLines>,
  ): String {
    val tallyDate = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH)
    val sb = StringBuilder()
    sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    sb.append("<ENVELOPE>\n <HEADER>\n  <TALLYREQUEST>Import Data</TALLYREQUEST>\n </HEADER>\n <BODY>\n  <IMPORTDATA>\n")
    sb.append("   <REQUESTDESC>\n    <REPORTNAME>Vouchers</REPORTNAME>\n    <STATICVARIABLES>\n")
    sb.append("     <SVCURRENTCOMPANY>${escapeXml(business.legalName)}</SVCURRENTCOMPANY>\n")
    sb.append("    </STATICVARIABLES>\n   </REQUESTDESC>\n   <REQUESTDATA>\n")

    for (item in vouchers) {
      val inv = item.invoice
      if (inv.status == "CANCELLED" || inv.deleted) continue
      val vTypeName =
        when (VoucherType.fromCode(inv.voucherType)) {
          VoucherType.SALES_INVOICE -> "Sales"
          VoucherType.PURCHASE -> "Purchase"
          VoucherType.CREDIT_NOTE -> "Credit Note"
          VoucherType.DEBIT_NOTE -> "Debit Note"
          else -> continue
        }
      val dt = tallyDate.format(Date(inv.invoiceDateMs))
      val totalRs = String.format(Locale.ENGLISH, "%.2f", inv.grandTotalPaise / 100.0)
      val partySign = if (vTypeName == "Sales" || vTypeName == "Debit Note") "-$totalRs" else totalRs
      sb.append("    <TALLYMESSAGE xmlns:UDF=\"TallyUDF\">\n")
      sb.append("     <VOUCHER VCHTYPE=\"$vTypeName\" ACTION=\"Create\">\n")
      sb.append("      <DATE>$dt</DATE>\n")
      sb.append("      <VOUCHERTYPENAME>$vTypeName</VOUCHERTYPENAME>\n")
      sb.append("      <VOUCHERNUMBER>${escapeXml(inv.invoiceNumber)}</VOUCHERNUMBER>\n")
      sb.append("      <PARTYLEDGERNAME>${escapeXml(inv.partyName)}</PARTYLEDGERNAME>\n")
      sb.append("      <ALLLEDGERENTRIES.LIST>\n")
      sb.append("       <LEDGERNAME>${escapeXml(inv.partyName)}</LEDGERNAME>\n")
      sb.append("       <ISDEEMEDPOSITIVE>${if (vTypeName == "Sales") "Yes" else "No"}</ISDEEMEDPOSITIVE>\n")
      sb.append("       <AMOUNT>$partySign</AMOUNT>\n")
      sb.append("      </ALLLEDGERENTRIES.LIST>\n")
      for (line in item.lines) {
        val amt = String.format(Locale.ENGLISH, "%.2f", line.taxablePaise / 100.0)
        sb.append("      <ALLINVENTORYENTRIES.LIST>\n")
        sb.append("       <STOCKITEMNAME>${escapeXml(line.name)}</STOCKITEMNAME>\n")
        sb.append("       <ACTUALQTY>${GstCalculator.formatQty(line.qtyMilli)} ${escapeXml(line.unit)}</ACTUALQTY>\n")
        sb.append("       <AMOUNT>$amt</AMOUNT>\n")
        sb.append("      </ALLINVENTORYENTRIES.LIST>\n")
      }
      sb.append("     </VOUCHER>\n    </TALLYMESSAGE>\n")
    }
    sb.append("   </REQUESTDATA>\n  </IMPORTDATA>\n </BODY>\n</ENVELOPE>\n")
    return sb.toString()
  }

  fun buildVouchersCsv(vouchers: List<InvoiceWithLines>): String {
    val df = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
    val sb = StringBuilder("Type,Number,Date,Party,GSTIN,Supply,Taxable,CGST,SGST,IGST,Cess,Total,Paid,Status\n")
    for (item in vouchers) {
      val i = item.invoice
      if (i.deleted) continue
      sb.append(
        listOf(
          i.voucherType,
          csvCell(i.invoiceNumber),
          df.format(Date(i.invoiceDateMs)),
          csvCell(i.partyName),
          csvCell(i.partyGstin),
          i.supplyType,
          GstCalculator.paiseToPlainRupees(i.subtotalPaise),
          GstCalculator.paiseToPlainRupees(i.cgstPaise),
          GstCalculator.paiseToPlainRupees(i.sgstPaise),
          GstCalculator.paiseToPlainRupees(i.igstPaise),
          GstCalculator.paiseToPlainRupees(i.cessPaise),
          GstCalculator.paiseToPlainRupees(i.grandTotalPaise),
          GstCalculator.paiseToPlainRupees(i.paidPaise),
          i.status,
        ).joinToString(",")
      ).append("\n")
    }
    return sb.toString()
  }

  fun buildItemsCsv(items: List<ItemEntity>): String {
    val sb = StringBuilder("Name,Type,SKU,HSN_SAC,Unit,SalePrice,PurchasePrice,MRP,GstPercent,TaxInclusive,StockQty,LowStockAlert,Barcode\n")
    for (it in items) {
      if (it.deleted) continue
      sb.append(
        listOf(
          csvCell(it.name),
          it.itemType,
          csvCell(it.sku),
          csvCell(it.hsnSac),
          csvCell(it.unit),
          GstCalculator.paiseToPlainRupees(it.salePricePaise),
          GstCalculator.paiseToPlainRupees(it.purchasePricePaise),
          GstCalculator.paiseToPlainRupees(it.mrpPaise),
          (it.taxRateBps / 100.0).toString(),
          it.taxInclusive.toString(),
          GstCalculator.formatQty(it.stockQtyMilli),
          GstCalculator.formatQty(it.lowStockAlertMilli),
          csvCell(it.barcodeValue),
        ).joinToString(",")
      ).append("\n")
    }
    return sb.toString()
  }

  fun buildPartiesCsv(parties: List<PartyEntity>): String {
    val sb = StringBuilder("Name,Type,Phone,Email,GSTIN,PAN,StateCode,Address,OpeningBalance,CreditLimit,CreditDays\n")
    for (p in parties) {
      if (p.deleted) continue
      sb.append(
        listOf(
          csvCell(p.name),
          p.partyType,
          csvCell(p.phone),
          csvCell(p.email),
          csvCell(p.gstin),
          csvCell(p.pan),
          p.stateCode,
          csvCell(p.billingAddress),
          GstCalculator.paiseToPlainRupees(p.openingBalancePaise),
          GstCalculator.paiseToPlainRupees(p.creditLimitPaise),
          p.creditPeriodDays.toString(),
        ).joinToString(",")
      ).append("\n")
    }
    return sb.toString()
  }

  private fun csvCell(v: String): String {
    val escaped = v.replace("\"", "\"\"")
    return "\"$escaped\""
  }

  private fun escapeXml(s: String): String =
    s.replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")

  private fun round2(v: Double): Double =
    BigDecimal(v).setScale(2, RoundingMode.HALF_UP).toDouble()

  private data class ComputedLineTotals(val tx: Long, val cgst: Long, val sgst: Long, val igst: Long, val cess: Long)
  private data class HsnAccum(
    val uqc: String,
    val qty: Double,
    val valAmt: Double,
    val txval: Double,
    val cgst: Double,
    val sgst: Double,
    val igst: Double,
    val cess: Double,
  )
}
