package com.example.domain

import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CashBankTxnEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemBatchEntity
import com.example.data.local.ItemEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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

data class PurchaseRegisterRow(
  val invoiceId: String,
  val invoiceNumber: String,
  val supplierName: String,
  val supplierGstin: String,
  val dateMs: Long,
  val taxablePaise: Long,
  val gstPaise: Long,
  val grandTotalPaise: Long,
  val status: String,
)

data class BillMarginRow(
  val invoiceId: String,
  val invoiceNumber: String,
  val partyName: String,
  val salePaise: Long,
  val profitPaise: Long,
  val marginPct: Double,
)

data class StockValuationRow(
  val itemId: String,
  val itemName: String,
  val unit: String,
  val closingQtyMilli: Long,
  val inQtyMilli: Long,
  val outQtyMilli: Long,
  val costValuationPaise: Long,
  val saleValuationPaise: Long,
)

data class CashFlowRow(
  val label: String,
  val totalInflowPaise: Long,
  val totalOutflowPaise: Long,
  val netFlowPaise: Long,
)

data class Gstr2bMatchRow(
  val invoiceNumber: String,
  val supplierGstin: String,
  val supplierName: String,
  val booksTotalPaise: Long,
  val portalTotalPaise: Long,
  val status: String, // "MATCHED", "AMOUNT_MISMATCH", "MISSING_IN_BOOKS", "MISSING_IN_2B"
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

data class Gstr3bSummary(
  val outwardTaxablePaise: Long,
  val outwardTaxPaise: Long,
  val inwardItcEligibleTaxPaise: Long,
  val netGstPayablePaise: Long,
  val compositionTurnoverPaise: Long,
  val compositionTaxPaise: Long,
)

data class HsnSummaryRow(
  val hsnSac: String,
  val uqc: String,
  val taxRateBps: Int,
  val totalQtyMilli: Long,
  val taxablePaise: Long,
  val taxPaise: Long,
  val totalValuePaise: Long,
)

data class PartyLedgerRow(
  val id: String,
  val dateMs: Long,
  val voucherNo: String,
  val label: String,
  val debitPaise: Long,
  val creditPaise: Long,
  val runningBalancePaise: Long,
)

data class PartyAgeingRow(
  val partyId: String,
  val partyName: String,
  val partyType: String,
  val totalOutstandingPaise: Long,
  val bucket0To30Paise: Long,
  val bucket31To60Paise: Long,
  val bucket61To90Paise: Long,
  val bucketOver90Paise: Long,
)

data class ItemProfitabilityRow(
  val itemId: String,
  val name: String,
  val qtySoldMilli: Long,
  val revenuePaise: Long,
  val costPaise: Long,
  val marginPaise: Long,
  val marginPct: Double,
)

data class TdsTcsSummary(
  val totalTdsDeductedPaise: Long,
  val totalTcsCollectedPaise: Long,
  val breakdownBySection: Map<String, Long>,
)

data class TrialBalanceRow(
  val ledgerName: String,
  val groupName: String,
  val debitPaise: Long,
  val creditPaise: Long,
)

data class BankStatementRow(
  val dateText: String,
  val description: String,
  val amountPaise: Long,
  val isCredit: Boolean,
  val matchedLocally: Boolean,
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
    val cb = accounts.filter { !it.deleted && it.accountType != "LOAN" }.sumOf { it.currentBalancePaise }
    val loanPayable = accounts.filter { !it.deleted && it.accountType == "LOAN" }.sumOf { (-it.currentBalancePaise).coerceAtLeast(0L) }
    val recv = partyBalances.filter { it > 0L }.sum()
    val pay = partyBalances.filter { it < 0L }.sumOf { -it } + loanPayable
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

  fun computePartyLedger(
    party: PartyEntity,
    vouchers: List<InvoiceWithLines>,
    payments: List<PaymentEntity>,
  ): List<PartyLedgerRow> {
    data class RawEntry(
      val id: String,
      val dateMs: Long,
      val voucherNo: String,
      val label: String,
      val deltaPaise: Long,
    )
    val raw = mutableListOf<RawEntry>()
    for (iw in vouchers) {
      val inv = iw.invoice
      if (inv.partyId != party.id || inv.deleted || inv.status == "CANCELLED") continue
      val vType = VoucherType.fromCode(inv.voucherType)
      if (vType.partyBalanceSign == 0) continue
      raw +=
        RawEntry(
          id = inv.id,
          dateMs = inv.invoiceDateMs,
          voucherNo = inv.invoiceNumber,
          label = vType.label,
          deltaPaise = vType.partyBalanceSign.toLong() * inv.grandTotalPaise,
        )
    }
    for (pay in payments) {
      if (pay.partyId != party.id || pay.deleted || pay.chequeStatus != "CLEARED") continue
      val settled = pay.amountPaise + pay.discountPaise
      val delta = if (pay.direction == "IN") -settled else +settled
      raw +=
        RawEntry(
          id = pay.id,
          dateMs = pay.paymentDateMs,
          voucherNo = pay.referenceNo.ifBlank { pay.paymentMode },
          label = if (pay.direction == "IN") {
            if (pay.discountPaise > 0L) "Payment Received (+Disc)" else "Payment Received"
          } else {
            if (pay.discountPaise > 0L) "Payment Paid (+Disc)" else "Payment Paid"
          },
          deltaPaise = delta,
        )
    }

    var running = party.openingBalancePaise
    val out = mutableListOf<PartyLedgerRow>()
    if (party.openingBalancePaise != 0L) {
      out +=
        PartyLedgerRow(
          id = "opening_${party.id}",
          dateMs = 0L,
          voucherNo = "OPENING",
          label = "Opening Balance",
          debitPaise = if (party.openingBalancePaise > 0L) party.openingBalancePaise else 0L,
          creditPaise = if (party.openingBalancePaise < 0L) -party.openingBalancePaise else 0L,
          runningBalancePaise = running,
        )
    }
    for (entry in raw.sortedBy { it.dateMs }) {
      running += entry.deltaPaise
      out +=
        PartyLedgerRow(
          id = entry.id,
          dateMs = entry.dateMs,
          voucherNo = entry.voucherNo,
          label = entry.label,
          debitPaise = if (entry.deltaPaise > 0L) entry.deltaPaise else 0L,
          creditPaise = if (entry.deltaPaise < 0L) -entry.deltaPaise else 0L,
          runningBalancePaise = running,
        )
    }
    return out
  }

  fun computePartyAgeing(
    parties: List<PartyEntity>,
    vouchers: List<InvoiceWithLines>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<PartyAgeingRow> {
    val activeInvoices = vouchers.map { it.invoice }.filter { !it.deleted && it.status != "CANCELLED" }
    val dayMs = 86_400_000L
    return parties
      .filter { !it.deleted }
      .mapNotNull { party ->
        val partyDocs =
          activeInvoices.filter {
            it.partyId == party.id &&
              it.voucherType in listOf(VoucherType.SALES_INVOICE.code, VoucherType.PURCHASE.code) &&
              it.grandTotalPaise > it.paidPaise
          }
        var b0 = 0L
        var b31 = 0L
        var b61 = 0L
        var b90 = 0L
        for (doc in partyDocs) {
          val pending = (doc.grandTotalPaise - doc.paidPaise).coerceAtLeast(0L)
          val sign = if (doc.voucherType == VoucherType.PURCHASE.code) -1L else 1L
          val refMs = doc.dueDateMs ?: doc.invoiceDateMs
          val ageDays = ((nowMs - refMs) / dayMs).coerceAtLeast(0L)
          when {
            ageDays <= 30L -> b0 += sign * pending
            ageDays <= 60L -> b31 += sign * pending
            ageDays <= 90L -> b61 += sign * pending
            else -> b90 += sign * pending
          }
        }
        val total = b0 + b31 + b61 + b90
        if (total == 0L) null
        else PartyAgeingRow(party.id, party.name, party.partyType, total, b0, b31, b61, b90)
      }
      .sortedByDescending { kotlin.math.abs(it.totalOutstandingPaise) }
  }

  fun computeItemProfitability(
    vouchers: List<InvoiceWithLines>,
    itemsById: Map<String, ItemEntity>,
  ): List<ItemProfitabilityRow> {
    data class Acc(var qtyMilli: Long = 0L, var rev: Long = 0L, var cost: Long = 0L)
    val map = mutableMapOf<String, Pair<String, Acc>>()
    val activeSales =
      vouchers.filter {
        !it.invoice.deleted &&
          it.invoice.status != "CANCELLED" &&
          it.invoice.voucherType == VoucherType.SALES_INVOICE.code
      }
    for (iw in activeSales) {
      for (line in iw.lines) {
        val key = line.itemId.ifBlank { line.name }
        val pair = map.getOrPut(key) { line.name to Acc() }
        val acc = pair.second
        acc.qtyMilli += line.qtyMilli
        acc.rev += line.taxablePaise
        val purchaseRate = itemsById[line.itemId]?.purchasePricePaise ?: 0L
        acc.cost +=
          BigDecimal(line.qtyMilli)
            .divide(BigDecimal(1000))
            .multiply(BigDecimal(purchaseRate))
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
      }
    }
    return map.entries.map { (id, pair) ->
      val acc = pair.second
      val margin = acc.rev - acc.cost
      val pct = if (acc.rev > 0L) (margin * 100.0) / acc.rev.toDouble() else 0.0
      ItemProfitabilityRow(id, pair.first, acc.qtyMilli, acc.rev, acc.cost, margin, round2(pct))
    }.sortedByDescending { it.marginPaise }
  }

  fun computeTdsTcsSummary(
    vouchers: List<InvoiceWithLines>,
    payments: List<PaymentEntity>,
  ): TdsTcsSummary {
    val active = vouchers.map { it.invoice }.filter { !it.deleted && it.status != "CANCELLED" }
    val invTds = active.sumOf { it.tdsPaise }
    val invTcs = active.sumOf { it.tcsPaise }
    val payTds = payments.filter { !it.deleted }.sumOf { it.tdsPaise }
    val map = mutableMapOf<String, Long>()
    for (inv in active) {
      if (inv.tdsPaise > 0L) {
        val sec = inv.taxSourceName.ifBlank { "TDS" }
        map[sec] = (map[sec] ?: 0L) + inv.tdsPaise
      }
      if (inv.tcsPaise > 0L) {
        val sec = inv.taxSourceName.ifBlank { "TCS" }
        map[sec] = (map[sec] ?: 0L) + inv.tcsPaise
      }
    }
    if (payTds > 0L) {
      map["TDS on Payments"] = (map["TDS on Payments"] ?: 0L) + payTds
    }
    return TdsTcsSummary(invTds + payTds, invTcs, map)
  }

  fun computeTrialBalance(
    accounts: List<BankAccountEntity>,
    partyBalances: List<Long>,
    items: List<ItemEntity>,
    vouchers: List<InvoiceWithLines>,
    expenses: List<ExpenseEntity>,
  ): List<TrialBalanceRow> {
    val pnl = computeProfitAndLoss(vouchers, expenses, items.associateBy { it.id })
    val gstr = computeGstr3bSummary(BusinessEntity("", "", ""), vouchers, expenses)
    val cashBank = accounts.filter { !it.deleted && it.accountType != "LOAN" }.sumOf { it.currentBalancePaise }
    val loans = accounts.filter { !it.deleted && it.accountType == "LOAN" }.sumOf { (-it.currentBalancePaise).coerceAtLeast(0L) }
    val receivables = partyBalances.filter { it > 0L }.sum()
    val payables = partyBalances.filter { it < 0L }.sumOf { -it }
    val out = mutableListOf<TrialBalanceRow>()
    if (cashBank >= 0L) out += TrialBalanceRow("Cash & Bank Accounts", "Current Assets", cashBank, 0L)
    else out += TrialBalanceRow("Bank Overdraft / Cash Credit", "Current Liabilities", 0L, -cashBank)
    if (loans > 0L) out += TrialBalanceRow("Loans & OD Liabilities", "Loans", 0L, loans)
    if (receivables > 0L) out += TrialBalanceRow("Sundry Debtors (Receivables)", "Current Assets", receivables, 0L)
    if (payables > 0L) out += TrialBalanceRow("Sundry Creditors (Payables)", "Current Liabilities", 0L, payables)
    if (pnl.netSalesPaise > 0L) out += TrialBalanceRow("Sales Account", "Direct Income", 0L, pnl.netSalesPaise)
    if (pnl.netPurchasesPaise > 0L) out += TrialBalanceRow("Purchase Account", "Direct Expenses", pnl.netPurchasesPaise, 0L)
    if (pnl.totalExpensesPaise > 0L) out += TrialBalanceRow("Indirect Expenses", "Indirect Expenses", pnl.totalExpensesPaise, 0L)
    if (gstr.outwardTaxPaise > 0L) out += TrialBalanceRow("Output GST Liability", "Duties & Taxes", 0L, gstr.outwardTaxPaise)
    if (gstr.inwardItcEligibleTaxPaise > 0L) out += TrialBalanceRow("Input GST Credit (ITC)", "Duties & Taxes", gstr.inwardItcEligibleTaxPaise, 0L)
    return out
  }

  fun computeHsnSummary(vouchers: List<InvoiceWithLines>): List<HsnSummaryRow> {
    val activeSales =
      vouchers.filter {
        !it.invoice.deleted &&
          it.invoice.status != "CANCELLED" &&
          it.invoice.voucherType == VoucherType.SALES_INVOICE.code
      }
    val map = mutableMapOf<Pair<String, Int>, HsnSummaryRow>()
    for (iw in activeSales) {
      for (l in iw.lines) {
        val hsn = l.hsnSac.ifBlank { "9997" }
        val key = hsn to l.taxRateBps
        val prev = map[key]
        val tax = l.cgstPaise + l.sgstPaise + l.igstPaise + l.cessPaise
        map[key] =
          if (prev == null) {
            HsnSummaryRow(hsn, l.unit.ifBlank { "PCS" }, l.taxRateBps, l.qtyMilli, l.taxablePaise, tax, l.totalPaise)
          } else {
            prev.copy(
              totalQtyMilli = prev.totalQtyMilli + l.qtyMilli,
              taxablePaise = prev.taxablePaise + l.taxablePaise,
              taxPaise = prev.taxPaise + tax,
              totalValuePaise = prev.totalValuePaise + l.totalPaise,
            )
          }
      }
    }
    return map.values.sortedByDescending { it.taxablePaise }
  }

  fun computeGstr3bSummary(
    business: BusinessEntity,
    vouchers: List<InvoiceWithLines>,
    expenses: List<ExpenseEntity>,
  ): Gstr3bSummary {
    val outward = computeGstrSummary(vouchers, forSales = true)
    val inward = computeGstrSummary(vouchers, forSales = false)
    val expItc = expenses.filter { !it.deleted }.sumOf { it.gstPaise }
    val outTax = outward.cgstPaise + outward.sgstPaise + outward.igstPaise + outward.cessPaise
    val inItc = inward.cgstPaise + inward.sgstPaise + inward.igstPaise + inward.cessPaise + expItc
    val compositionTurnover =
      if (business.gstRegType == "COMPOSITION") {
        vouchers
          .filter {
            !it.invoice.deleted &&
              it.invoice.status != "CANCELLED" &&
              it.invoice.voucherType == VoucherType.SALES_INVOICE.code
          }
          .sumOf { it.invoice.grandTotalPaise }
      } else 0L
    val compTax =
      if (business.gstRegType == "COMPOSITION") (compositionTurnover / 100L) // 1% standard composition estimate
      else 0L
    return Gstr3bSummary(
      outwardTaxablePaise = outward.totalTaxablePaise,
      outwardTaxPaise = outTax,
      inwardItcEligibleTaxPaise = inItc,
      netGstPayablePaise = (outTax - inItc).coerceAtLeast(0L),
      compositionTurnoverPaise = compositionTurnover,
      compositionTaxPaise = compTax,
    )
  }

  fun buildGstr3bJson(
    business: BusinessEntity,
    vouchers: List<InvoiceWithLines>,
    expenses: List<ExpenseEntity>,
    fpMonthYear: String,
  ): String {
    val g3b = computeGstr3bSummary(business, vouchers, expenses)
    val out = computeGstrSummary(vouchers, forSales = true)
    val inw = computeGstrSummary(vouchers, forSales = false)
    return JSONObject()
      .apply {
        put("gstin", business.gstin)
        put("ret_period", fpMonthYear)
        put("gst_reg_type", business.gstRegType)
        put(
          "sup_details",
          JSONObject().apply {
            put("osup_det", JSONObject().apply {
              put("txval", round2(out.totalTaxablePaise / 100.0))
              put("iamt", round2(out.igstPaise / 100.0))
              put("camt", round2(out.cgstPaise / 100.0))
              put("samt", round2(out.sgstPaise / 100.0))
              put("csamt", round2(out.cessPaise / 100.0))
            })
          },
        )
        put(
          "itc_elg",
          JSONObject().apply {
            put("itc_avl", JSONObject().apply {
              put("iamt", round2(inw.igstPaise / 100.0))
              put("camt", round2(inw.cgstPaise / 100.0))
              put("samt", round2(inw.sgstPaise / 100.0))
              put("csamt", round2(inw.cessPaise / 100.0))
              put("tot_with_expense_itc", round2(g3b.inwardItcEligibleTaxPaise / 100.0))
            })
          },
        )
        put("net_gst_payable_rs", round2(g3b.netGstPayablePaise / 100.0))
        if (business.gstRegType == "COMPOSITION") {
          put("cmp08_turnover_rs", round2(g3b.compositionTurnoverPaise / 100.0))
          put("cmp08_estimated_tax_rs", round2(g3b.compositionTaxPaise / 100.0))
        }
      }
      .toString(2)
  }

  /**
   * Builds offline NIC E-Way Bill JSON schema v1.0.0422 ready for portal bulk upload.
   */
  fun buildEwayBillJson(
    business: BusinessEntity,
    party: PartyEntity?,
    iw: InvoiceWithLines,
  ): String {
    val inv = iw.invoice
    val df = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
    val itemList =
      JSONArray(
        iw.lines.mapIndexed { idx, l ->
          JSONObject().apply {
            put("itemNo", idx + 1)
            put("productName", l.name.take(100))
            put("hsnCode", l.hsnSac.filter { it.isDigit() }.toIntOrNull() ?: 9997)
            put("quantity", l.qtyMilli / 1000.0)
            put("qtyUnit", l.unit.take(4))
            put("taxableAmount", round2(l.taxablePaise / 100.0))
            put("sgstRate", if (inv.supplyType == SupplyType.INTRA_STATE.name) (l.taxRateBps / 200.0) else 0.0)
            put("cgstRate", if (inv.supplyType == SupplyType.INTRA_STATE.name) (l.taxRateBps / 200.0) else 0.0)
            put("igstRate", if (inv.supplyType == SupplyType.INTER_STATE.name) (l.taxRateBps / 100.0) else 0.0)
          }
        }
      )
    val bill =
      JSONObject().apply {
        put("supplyType", if (inv.voucherType == VoucherType.PURCHASE.code) "I" else "O")
        put("subSupplyType", "1")
        put("docType", "INV")
        put("docNo", inv.invoiceNumber)
        put("docDate", df.format(Date(inv.invoiceDateMs)))
        put("fromGstin", business.gstin.ifBlank { "URP" })
        put("fromTrdName", business.legalName)
        put("fromAddr1", business.address)
        put("fromStateCode", business.stateCode.toIntOrNull() ?: 27)
        put("toGstin", inv.partyGstin.ifBlank { "URP" })
        put("toTrdName", inv.partyName)
        put("toAddr1", inv.shippingAddress.ifBlank { party?.billingAddress.orEmpty() })
        put("toStateCode", inv.partyStateCode.toIntOrNull() ?: 27)
        put("totalValue", round2(inv.subtotalPaise / 100.0))
        put("cgstValue", round2(inv.cgstPaise / 100.0))
        put("sgstValue", round2(inv.sgstPaise / 100.0))
        put("igstValue", round2(inv.igstPaise / 100.0))
        put("totInvValue", round2(inv.grandTotalPaise / 100.0))
        put("transMode", "1")
        put("transDistance", inv.transportDistanceKm.coerceAtLeast(0))
        put("transporterName", inv.transporterName)
        put("vehicleNo", inv.vehicleNo)
        put("itemList", itemList)
      }
    return JSONObject()
      .apply {
        put("version", "1.0.0422")
        put("billLists", JSONArray().apply { put(bill) })
      }
      .toString(2)
  }

  /**
   * Parses bank statement CSV rows (`Date,Description,Amount,Type(CR/DR)` or `Date,Description,Debit,Credit`)
   * and matches against existing local cash/bank transactions.
   */
  fun parseBankStatementCsv(
    csvText: String,
    localTxns: List<CashBankTxnEntity>,
  ): List<BankStatementRow> {
    val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()
    val startIdx = if (lines.first().contains("Date", ignoreCase = true)) 1 else 0
    val rows = mutableListOf<BankStatementRow>()
    for (idx in startIdx until lines.size) {
      val cols = lines[idx].split(",").map { it.trim().trim('"') }
      val dt = cols.getOrNull(0).orEmpty()
      val desc = cols.getOrNull(1).orEmpty()
      val col2 = cols.getOrNull(2).orEmpty()
      val col3 = cols.getOrNull(3).orEmpty()
      val (amt, isCredit) =
        when {
          col3.equals("CR", ignoreCase = true) || col3.equals("CREDIT", ignoreCase = true) ->
            GstCalculator.parseRupeesToPaise(col2) to true
          col3.equals("DR", ignoreCase = true) || col3.equals("DEBIT", ignoreCase = true) ->
            GstCalculator.parseRupeesToPaise(col2) to false
          else -> {
            val dr = GstCalculator.parseRupeesToPaise(col2)
            val cr = GstCalculator.parseRupeesToPaise(col3)
            if (cr > 0L) cr to true else dr to false
          }
        }
      if (amt <= 0L) continue
      val matched = localTxns.any { !it.deleted && it.amountPaise == amt }
      rows += BankStatementRow(dt, desc, amt, isCredit, matched)
    }
    return rows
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
    val cdnNotes =
      vouchers.filter {
        it.invoice.status != "CANCELLED" &&
          !it.invoice.deleted &&
          it.invoice.gstInvoice &&
          (it.invoice.voucherType == VoucherType.CREDIT_NOTE.code ||
            it.invoice.voucherType == VoucherType.DEBIT_NOTE.code)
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

    // CDNR (Credit and Debit Notes to registered parties)
    val cdnrArray = JSONArray()
    cdnNotes
      .filter { it.invoice.partyGstin.isNotBlank() }
      .groupBy { it.invoice.partyGstin }
      .forEach { (ctin, list) ->
        val ntArr = JSONArray()
        list.forEach { item ->
          val inv = item.invoice
          val isInterState = inv.supplyType == SupplyType.INTER_STATE.name
          val ntty = if (inv.voucherType == VoucherType.DEBIT_NOTE.code) "D" else "C"
          val itms = JSONArray()
          item.lines.groupBy { it.taxRateBps }.entries.forEachIndexed { idx, (rateBps, lines) ->
            val txval = paiseToRupees(lines.sumOf { it.taxablePaise })
            val camt = paiseToRupees(lines.sumOf { it.cgstPaise })
            val samt = paiseToRupees(lines.sumOf { it.sgstPaise })
            val iamt = paiseToRupees(lines.sumOf { it.igstPaise })
            val csamt = paiseToRupees(lines.sumOf { it.cessPaise })
            itms.put(
              JSONObject().apply {
                put("num", idx + 1)
                put(
                  "itm_det",
                  JSONObject().apply {
                    put("txval", txval)
                    put("rt", round2(rateBps / 100.0))
                    if (isInterState) {
                      put("iamt", iamt)
                    } else {
                      put("camt", camt)
                      put("samt", samt)
                    }
                    put("csamt", csamt)
                  },
                )
              }
            )
          }
          ntArr.put(
            JSONObject().apply {
              put("nt_num", inv.invoiceNumber)
              put("nt_dt", dateFmt.format(Date(inv.invoiceDateMs)))
              put("ntty", ntty)
              put("val", paiseToRupees(inv.grandTotalPaise))
              put("pos", inv.partyStateCode)
              put("itms", itms)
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

  private fun paiseToRupees(paise: Long): Double =
    BigDecimal.valueOf(paise, 2).toDouble()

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

  // =========================================================================
  // Extended Reports & Payroll Parity Models (Phase 8B)
  // =========================================================================

  data class PartyReportByItemRow(
    val partyId: String,
    val partyName: String,
    val itemId: String,
    val itemName: String,
    val qtyMilli: Long,
    val amountPaise: Long,
  )

  data class ItemReportByPartyRow(
    val itemId: String,
    val itemName: String,
    val partyName: String,
    val voucherCount: Int,
    val qtyMilli: Long,
    val totalPaise: Long,
  )

  data class BatchExpiryRow(
    val itemId: String,
    val itemName: String,
    val batchNo: String,
    val stockQtyMilli: Long,
    val unit: String,
    val expiryMs: Long,
    val daysRemaining: Long,
  )

  data class RateListRow(
    val itemId: String,
    val itemName: String,
    val hsnSac: String,
    val unit: String,
    val salePricePaise: Long,
    val purchasePricePaise: Long,
    val mrpPaise: Long,
    val taxRateBps: Int,
    val stockQtyMilli: Long,
  )

  data class StaffPayrollSummary(
    val staffId: String,
    val staffName: String,
    val role: String,
    val monthKey: String,
    val effectivePresentDays: Double,
    val absentDays: Double,
    val paidLeaveDays: Double,
    val dailyRatePaise: Long,
    val baseEarnedPaise: Long,
    val overtimePaise: Long,
    val bonusPaise: Long,
    val advancesAndDeductionsPaise: Long,
    val salaryPaidPaise: Long,
    val netBalanceDuePaise: Long,
  )

  fun computePartyReportByItem(vouchers: List<InvoiceWithLines>): List<PartyReportByItemRow> {
    val agg = mutableMapOf<Pair<String, String>, PartyReportByItemRow>()
    for (iw in vouchers) {
      val inv = iw.invoice
      if (inv.deleted || inv.status == "CANCELLED") continue
      if (inv.voucherType != VoucherType.SALES_INVOICE.code) continue
      for (line in iw.lines) {
        val itemKey = line.itemId.ifBlank { line.name }
        val key = inv.partyId.ifBlank { inv.partyName } to itemKey
        val existing = agg[key]
        agg[key] = PartyReportByItemRow(
          partyId = inv.partyId,
          partyName = inv.partyName,
          itemId = line.itemId,
          itemName = line.name,
          qtyMilli = (existing?.qtyMilli ?: 0L) + line.qtyMilli,
          amountPaise = (existing?.amountPaise ?: 0L) + line.totalPaise,
        )
      }
    }
    return agg.values.sortedByDescending { it.amountPaise }
  }

  fun computeItemReportByParty(vouchers: List<InvoiceWithLines>): List<ItemReportByPartyRow> {
    val agg = mutableMapOf<Pair<String, String>, ItemReportByPartyRow>()
    for (iw in vouchers) {
      val inv = iw.invoice
      if (inv.deleted || inv.status == "CANCELLED") continue
      if (inv.voucherType != VoucherType.SALES_INVOICE.code) continue
      for (line in iw.lines) {
        val itemKey = line.itemId.ifBlank { line.name }
        val key = itemKey to inv.partyName
        val existing = agg[key]
        agg[key] = ItemReportByPartyRow(
          itemId = line.itemId,
          itemName = line.name,
          partyName = inv.partyName,
          voucherCount = (existing?.voucherCount ?: 0) + 1,
          qtyMilli = (existing?.qtyMilli ?: 0L) + line.qtyMilli,
          totalPaise = (existing?.totalPaise ?: 0L) + line.totalPaise,
        )
      }
    }
    return agg.values.sortedWith(compareBy({ it.itemName.lowercase() }, { -it.totalPaise }))
  }

  fun computeBatchExpiryReport(
    items: List<ItemEntity>,
    nowMs: Long = System.currentTimeMillis(),
    batches: List<ItemBatchEntity> = emptyList(),
  ): List<BatchExpiryRow> {
    val activeItems = items.filter { !it.deleted && it.itemType == "PRODUCT" }
    val itemsById = activeItems.associateBy { it.id }
    val rows = mutableListOf<BatchExpiryRow>()
    val itemsWithBatches = mutableSetOf<String>()

    for (batch in batches) {
      if (batch.deleted) continue
      val exp = batch.expiryMs ?: continue
      val item = itemsById[batch.itemId] ?: continue
      itemsWithBatches += item.id
      rows += BatchExpiryRow(
        itemId = item.id,
        itemName = item.name,
        batchNo = batch.batchNo.ifBlank { "DEFAULT" },
        stockQtyMilli = batch.qtyMilli,
        unit = item.unit,
        expiryMs = exp,
        daysRemaining = (exp - nowMs) / 86_400_000L,
      )
    }

    for (item in activeItems) {
      if (item.id in itemsWithBatches) continue
      val exp = item.expiryMs ?: continue
      rows += BatchExpiryRow(
        itemId = item.id,
        itemName = item.name,
        batchNo = item.batchNo.ifBlank { "DEFAULT" },
        stockQtyMilli = item.stockQtyMilli,
        unit = item.unit,
        expiryMs = exp,
        daysRemaining = (exp - nowMs) / 86_400_000L,
      )
    }

    return rows.sortedBy { it.daysRemaining }
  }

  fun computeRateList(items: List<ItemEntity>): List<RateListRow> {
    return items
      .filter { !it.deleted }
      .sortedBy { it.name.lowercase() }
      .map { item ->
        RateListRow(
          itemId = item.id,
          itemName = item.name,
          hsnSac = item.hsnSac,
          unit = item.unit,
          salePricePaise = item.salePricePaise,
          purchasePricePaise = item.purchasePricePaise,
          mrpPaise = item.mrpPaise,
          taxRateBps = item.taxRateBps,
          stockQtyMilli = item.stockQtyMilli,
        )
      }
  }

  fun computeStaffPayrollForMonth(
    staff: List<com.example.data.local.StaffMemberEntity>,
    attendance: List<com.example.data.local.StaffAttendanceEntity>,
    salaryPayments: List<com.example.data.local.StaffSalaryPaymentEntity>,
    monthKey: String,
  ): List<StaffPayrollSummary> {
    return staff
      .filter { !it.deleted && it.active }
      .map { member ->
        val monthAtt = attendance.filter { !it.deleted && it.staffId == member.id && it.dateKey.startsWith(monthKey) }
        var presentDays = 0.0
        var absentDays = 0.0
        var paidLeaveDays = 0.0
        for (a in monthAtt) {
          when (a.status) {
            "PRESENT", "WEEKLY_OFF" -> presentDays += 1.0
            "HALF_DAY" -> presentDays += 0.5
            "PAID_LEAVE" -> paidLeaveDays += 1.0
            "ABSENT" -> absentDays += 1.0
          }
        }
        val payableDays = presentDays + paidLeaveDays
        val baseEarned = kotlin.math.round(payableDays * member.dailyRatePaise).toLong()
        val otPay = monthAtt.sumOf { it.overtimePayPaise }
        val monthPayEntries = salaryPayments.filter { !it.deleted && it.staffId == member.id && it.monthKey == monthKey }
        val bonus = monthPayEntries.filter { it.entryType == "BONUS" }.sumOf { it.amountPaise }
        val advDed = monthPayEntries.filter { it.entryType == "ADVANCE" || it.entryType == "DEDUCTION" }.sumOf { it.amountPaise }
        val salaryPaid = monthPayEntries.filter { it.entryType == "SALARY" }.sumOf { it.amountPaise }
        val netDue = baseEarned + otPay + bonus - advDed - salaryPaid
        StaffPayrollSummary(
          staffId = member.id,
          staffName = member.name,
          role = member.role,
          monthKey = monthKey,
          effectivePresentDays = presentDays,
          absentDays = absentDays,
          paidLeaveDays = paidLeaveDays,
          dailyRatePaise = member.dailyRatePaise,
          baseEarnedPaise = baseEarned,
          overtimePaise = otPay,
          bonusPaise = bonus,
          advancesAndDeductionsPaise = advDed,
          salaryPaidPaise = salaryPaid,
          netBalanceDuePaise = netDue,
        )
      }
  }

  /**
   * Generates an offline CA / Accountant ZIP archive containing GSTR-1 JSON, multi-sheet Excel,
   * Tally XML, CSVs, and a summary cover note using standard `ZipOutputStream`.
   */

  fun buildCaBundleZip(
    business: BusinessEntity,
    periodLabel: String,
    caName: String,
    caEmail: String,
    vouchers: List<InvoiceWithLines>,
    expenses: List<ExpenseEntity>,
    parties: List<PartyEntity>,
    items: List<ItemEntity>,
    bankAccounts: List<BankAccountEntity>,
    partyBalances: List<Long>,
    includeGstr1: Boolean = true,
    includeExcel: Boolean = true,
    includeTallyXml: Boolean = true,
    includeCsvs: Boolean = true,
    includeGstr3b: Boolean = true,
  ): ByteArray {
    val bos = ByteArrayOutputStream()
    val itemsById = items.associateBy { it.id }
    val pnl = computeProfitAndLoss(vouchers, expenses, itemsById)
    val hsn = computeHsnSummary(vouchers)
    val ageing = computePartyAgeing(parties, vouchers)
    val gstr3b = computeGstr3bSummary(business, vouchers, expenses)
    val df = SimpleDateFormat("MMyyyy", Locale.ENGLISH)
    val fp = df.format(Date())

    ZipOutputStream(bos).use { zip ->
      fun addEntry(name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
      }

      val cover = buildString {
        appendLine("KAROBAR — CA COMPLIANCE PACK")
        appendLine("Business: ${business.legalName} (GSTIN: ${business.gstin.ifBlank { "Unregistered" }})")
        appendLine("Period: $periodLabel")
        if (caName.isNotBlank()) appendLine("Prepared For CA: $caName ${caEmail.takeIf { it.isNotBlank() }?.let { "<$it>" } ?: ""}")
        appendLine("---")
        appendLine("Gross Sales: ${GstCalculator.formatInr(pnl.grossSalesPaise)}")
        appendLine("Net Profit: ${GstCalculator.formatInr(pnl.netProfitPaise)}")
        appendLine("Outward GST: ${GstCalculator.formatInr(gstr3b.outwardTaxPaise)}")
        appendLine("Eligible ITC: ${GstCalculator.formatInr(gstr3b.inwardItcEligibleTaxPaise)}")
        appendLine("Net GST Payable: ${GstCalculator.formatInr(gstr3b.netGstPayablePaise)}")
        appendLine("Closing Stock (Cost): ${GstCalculator.formatInr(computeBalanceSheet(bankAccounts, partyBalances, items).closingStockCostPaise)}")
      }
      addEntry("00_CA_Summary.txt", cover.toByteArray(Charsets.UTF_8))

      if (includeGstr1) {
        addEntry("01_GSTR1_OfficialSchema_$fp.json", buildGstr1Json(business, vouchers, fp).toByteArray(Charsets.UTF_8))
      }
      if (includeGstr3b) {
        addEntry("01B_GSTR3B_Summary_$fp.json", buildGstr3bJson(business, vouchers, expenses, fp).toByteArray(Charsets.UTF_8))
      }
      if (includeTallyXml) {
        addEntry("02_TallyPrime_Vouchers.xml", buildTallyXml(business, vouchers).toByteArray(Charsets.UTF_8))
      }
      if (includeExcel) {
        val cdnrVouchers =
          vouchers.filter {
            !it.invoice.deleted &&
              it.invoice.status != "CANCELLED" &&
              (it.invoice.voucherType == VoucherType.CREDIT_NOTE.code || it.invoice.voucherType == VoucherType.DEBIT_NOTE.code)
          }
        val sheets = listOf(
          XlsxSheet("P&L", listOf("Metric", "Amount"), listOf(
            listOf("Net Sales", GstCalculator.paiseToPlainRupees(pnl.netSalesPaise)),
            listOf("COGS", GstCalculator.paiseToPlainRupees(pnl.estimatedCogsPaise)),
            listOf("Expenses", GstCalculator.paiseToPlainRupees(pnl.totalExpensesPaise)),
            listOf("Net Profit", GstCalculator.paiseToPlainRupees(pnl.netProfitPaise)),
          )),
          XlsxSheet("HSN Summary", listOf("HSN", "Qty", "Taxable", "Tax", "Total"), hsn.map {
            listOf(it.hsnSac, GstCalculator.formatQty(it.totalQtyMilli), GstCalculator.paiseToPlainRupees(it.taxablePaise), GstCalculator.paiseToPlainRupees(it.taxPaise), GstCalculator.paiseToPlainRupees(it.totalValuePaise))
          }),
          XlsxSheet("Ageing", listOf("Party", "0-30d", "31-60d", "61-90d", "90+d", "Total"), ageing.map {
            listOf(it.partyName, GstCalculator.paiseToPlainRupees(it.bucket0To30Paise), GstCalculator.paiseToPlainRupees(it.bucket31To60Paise), GstCalculator.paiseToPlainRupees(it.bucket61To90Paise), GstCalculator.paiseToPlainRupees(it.bucketOver90Paise), GstCalculator.paiseToPlainRupees(it.totalOutstandingPaise))
          }),
          XlsxSheet("Credit Debit Notes", listOf("Note #", "Type", "Party", "GSTIN", "Taxable", "Total", "Reason/Notes"), cdnrVouchers.map { iw ->
            val v = iw.invoice
            listOf(v.invoiceNumber, v.voucherType, v.partyName, v.partyGstin, GstCalculator.paiseToPlainRupees(v.subtotalPaise), GstCalculator.paiseToPlainRupees(v.grandTotalPaise), v.notes)
          }),
        )
        addEntry("03_Financial_Reports.xlsx", XlsxWorkbookWriter.writeWorkbookBytes(sheets))
      }
      if (includeCsvs) {
        addEntry("04_Vouchers.csv", buildVouchersCsv(vouchers).toByteArray(Charsets.UTF_8))
        addEntry("05_Items.csv", buildItemsCsv(items).toByteArray(Charsets.UTF_8))
        addEntry("06_Parties.csv", buildPartiesCsv(parties).toByteArray(Charsets.UTF_8))
      }
    }
    return bos.toByteArray()
  }

  /** Purchase register breakdown covering PURCHASE & DEBIT_NOTE vouchers. */
  fun computePurchaseRegister(vouchers: List<InvoiceWithLines>): List<PurchaseRegisterRow> {
    return vouchers
      .filter { !it.invoice.deleted && it.invoice.status != "CANCELLED" && it.invoice.voucherType == VoucherType.PURCHASE.code }
      .sortedByDescending { it.invoice.invoiceDateMs }
      .map { iw ->
        val inv = iw.invoice
        PurchaseRegisterRow(
          invoiceId = inv.id,
          invoiceNumber = inv.invoiceNumber,
          supplierName = inv.partyName,
          supplierGstin = inv.partyGstin,
          dateMs = inv.invoiceDateMs,
          taxablePaise = inv.subtotalPaise,
          gstPaise = inv.cgstPaise + inv.sgstPaise + inv.igstPaise + inv.cessPaise,
          grandTotalPaise = inv.grandTotalPaise,
          status = inv.status,
        )
      }
  }

  /** Profit Margin % per sales invoice (`profit / taxableSale * 100`). */
  fun computeBillMarginReport(
    vouchers: List<InvoiceWithLines>,
    itemsById: Map<String, ItemEntity>,
  ): List<BillMarginRow> {
    return computeBillWiseProfit(vouchers, itemsById).map { row ->
      val pct = if (row.saleTaxablePaise > 0L) (row.profitPaise * 100.0) / row.saleTaxablePaise else 0.0
      BillMarginRow(
        invoiceId = row.invoiceId,
        invoiceNumber = row.invoiceNumber,
        partyName = row.partyName,
        salePaise = row.saleTaxablePaise,
        profitPaise = row.profitPaise,
        marginPct = pct,
      )
    }
  }

  /** Stock Summary Valuation combining closing Qty with voucher IN/OUT movement history. */
  fun computeStockValuationSummary(
    items: List<ItemEntity>,
    vouchers: List<InvoiceWithLines>,
  ): List<StockValuationRow> {
    val activeVouchers = vouchers.filter { !it.invoice.deleted && it.invoice.status != "CANCELLED" }
    val inByItem = mutableMapOf<String, Long>()
    val outByItem = mutableMapOf<String, Long>()
    for (iw in activeVouchers) {
      val impact = VoucherType.fromCode(iw.invoice.voucherType).stockImpact
      if (impact == 0) continue
      for (l in iw.lines) {
        if (l.itemId.isBlank()) continue
        val qty = l.qtyMilli + l.freeQtyMilli
        if (impact > 0) inByItem[l.itemId] = (inByItem[l.itemId] ?: 0L) + qty
        else outByItem[l.itemId] = (outByItem[l.itemId] ?: 0L) + qty
      }
    }
    return items
      .filter { !it.deleted && it.itemType == "PRODUCT" }
      .sortedBy { it.name.lowercase() }
      .map { item ->
        val costVal = (item.stockQtyMilli * item.purchasePricePaise) / 1000L
        val saleVal = (item.stockQtyMilli * item.salePricePaise) / 1000L
        StockValuationRow(
          itemId = item.id,
          itemName = item.name,
          unit = item.unit,
          closingQtyMilli = item.stockQtyMilli,
          inQtyMilli = inByItem[item.id] ?: 0L,
          outQtyMilli = outByItem[item.id] ?: 0L,
          costValuationPaise = costVal,
          saleValuationPaise = saleVal,
        )
      }
  }

  /** Cash Flow & Bank Book summary grouped by payment mode / category. */
  fun computeCashFlowReport(
    payments: List<PaymentEntity>,
    expenses: List<ExpenseEntity>,
    cashTxns: List<CashBankTxnEntity>,
  ): List<CashFlowRow> {
    val clearedPays = payments.filter { !it.deleted && it.chequeStatus == "CLEARED" }
    val activeExp = expenses.filter { !it.deleted }
    val modes = (clearedPays.map { it.paymentMode } + activeExp.map { it.paymentMode }).distinct().sorted()
    val rows = modes.map { mode ->
      val inflow = clearedPays.filter { it.paymentMode == mode && it.direction == "IN" }.sumOf { it.amountPaise }
      val outflow = clearedPays.filter { it.paymentMode == mode && it.direction == "OUT" }.sumOf { it.amountPaise } +
        activeExp.filter { it.paymentMode == mode }.sumOf { it.amountPaise }
      CashFlowRow(mode, inflow, outflow, inflow - outflow)
    }.toMutableList()
    val manualAdd = cashTxns.filter { !it.deleted && it.txnType == "ADD" }.sumOf { it.amountPaise }
    val manualRed = cashTxns.filter { !it.deleted && it.txnType == "REDUCE" }.sumOf { it.amountPaise }
    if (manualAdd > 0L || manualRed > 0L) {
      rows += CashFlowRow("Manual Adjustments", manualAdd, manualRed, manualAdd - manualRed)
    }
    return rows
  }

  /**
   * Pure offline GSTR-2B reconciliation matching pasted portal CSV (`InvoiceNo,SupplierGSTIN,SupplierName,TotalRupees`)
   * against recorded PURCHASE vouchers. Zero cloud APIs needed.
   */
  fun reconcileGstr2bCsv(
    csvText: String,
    vouchers: List<InvoiceWithLines>,
  ): List<Gstr2bMatchRow> {
    val bookPurchases = vouchers.filter {
      !it.invoice.deleted && it.invoice.status != "CANCELLED" && it.invoice.voucherType == VoucherType.PURCHASE.code
    }
    val bookByGstinAndNo = mutableMapOf<Pair<String, String>, InvoiceWithLines>()
    val bookByNo = mutableMapOf<String, MutableList<InvoiceWithLines>>()
    for (iw in bookPurchases) {
      val normGstin = iw.invoice.partyGstin.trim().uppercase()
      val normNo = iw.invoice.invoiceNumber.trim().uppercase()
      if (normGstin.isNotBlank()) bookByGstinAndNo[normGstin to normNo] = iw
      bookByNo.getOrPut(normNo) { mutableListOf() } += iw
    }
    val matchedBookIds = mutableSetOf<String>()
    val result = mutableListOf<Gstr2bMatchRow>()

    csvText.lineSequence()
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .forEachIndexed { idx, line ->
        val cols = splitCsvLine(line).map { it.trim() }
        if (idx == 0 && (cols.firstOrNull()?.contains("invoice", true) == true || cols.firstOrNull()?.contains("bill", true) == true)) {
          return@forEachIndexed
        }
        val invNo = cols.getOrNull(0).orEmpty()
        if (invNo.isBlank()) return@forEachIndexed
        val gstin = cols.getOrNull(1).orEmpty().uppercase()
        val sName = cols.getOrNull(2).orEmpty().ifBlank { gstin }
        val portalPaise = GstCalculator.parseRupeesToPaise(cols.getOrNull(3).orEmpty())
        val normNo = invNo.uppercase()
        val match =
          if (gstin.isNotBlank()) {
            bookByGstinAndNo[gstin to normNo]
              ?: bookByNo[normNo]?.firstOrNull { it.invoice.id !in matchedBookIds && it.invoice.partyGstin.isBlank() }
          } else {
            bookByNo[normNo]?.firstOrNull { it.invoice.id !in matchedBookIds }
          }
        if (match == null) {
          result += Gstr2bMatchRow(invNo, gstin, sName, 0L, portalPaise, "MISSING_IN_BOOKS")
        } else {
          matchedBookIds += match.invoice.id
          val diff = kotlin.math.abs(match.invoice.grandTotalPaise - portalPaise)
          val st = if (diff <= 100L) "MATCHED" else "AMOUNT_MISMATCH"
          result += Gstr2bMatchRow(match.invoice.invoiceNumber, gstin.ifBlank { match.invoice.partyGstin }, match.invoice.partyName, match.invoice.grandTotalPaise, portalPaise, st)
        }
      }

    bookPurchases.forEach { iw ->
      if (iw.invoice.id !in matchedBookIds) {
        result += Gstr2bMatchRow(iw.invoice.invoiceNumber, iw.invoice.partyGstin, iw.invoice.partyName, iw.invoice.grandTotalPaise, 0L, "MISSING_IN_2B")
      }
    }
    return result
  }

  private fun splitCsvLine(line: String): List<String> {
    val res = mutableListOf<String>()
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val ch = line[i]
      if (ch == '"') {
        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
          cur.append('"')
          i++
        } else {
          inQuotes = !inQuotes
        }
      } else if (ch == ',' && !inQuotes) {
        res += cur.toString()
        cur.clear()
      } else {
        cur.append(ch)
      }
      i++
    }
    res += cur.toString()
    return res
  }
}
