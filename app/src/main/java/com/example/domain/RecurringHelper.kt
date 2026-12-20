package com.example.domain

import com.example.data.local.ExpenseEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.LekhaDao
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.SyncStatus
import java.util.Calendar
import org.json.JSONArray
import org.json.JSONObject

data class RecurringLineSpec(
  val itemId: String,
  val name: String,
  val hsnSac: String,
  val unit: String,
  val qtyMilli: Long,
  val ratePaise: Long,
  val discountPaise: Long = 0L,
  val taxRateBps: Int = 1800,
  val taxInclusive: Boolean = false,
  val cessRateBps: Int = 0,
)

object RecurringScheduleHelper {

  fun encodeLines(lines: List<RecurringLineSpec>): String {
    val arr = JSONArray()
    for (l in lines) {
      arr.put(
        JSONObject().apply {
          put("itemId", l.itemId)
          put("name", l.name)
          put("hsnSac", l.hsnSac)
          put("unit", l.unit)
          put("qtyMilli", l.qtyMilli)
          put("ratePaise", l.ratePaise)
          put("discountPaise", l.discountPaise)
          put("taxRateBps", l.taxRateBps)
          put("taxInclusive", l.taxInclusive)
          put("cessRateBps", l.cessRateBps)
        }
      )
    }
    return arr.toString()
  }

  fun decodeLines(linesJson: String): List<RecurringLineSpec> {
    if (linesJson.isBlank()) return emptyList()
    return try {
      val arr = JSONArray(linesJson)
      (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        RecurringLineSpec(
          itemId = o.optString("itemId"),
          name = o.optString("name", "Item"),
          hsnSac = o.optString("hsnSac"),
          unit = o.optString("unit", "PCS"),
          qtyMilli = o.optLong("qtyMilli", 1000L),
          ratePaise = o.optLong("ratePaise", 0L),
          discountPaise = o.optLong("discountPaise", 0L),
          taxRateBps = o.optInt("taxRateBps", 1800),
          taxInclusive = o.optBoolean("taxInclusive", false),
          cessRateBps = o.optInt("cessRateBps", 0),
        )
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun computeNextRunMs(fromMs: Long, frequency: String, intervalCount: Int): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = fromMs }
    val step = intervalCount.coerceAtLeast(1)
    when (frequency.uppercase()) {
      "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, step)
      "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, step)
      "QUARTERLY" -> cal.add(Calendar.MONTH, 3 * step)
      "YEARLY" -> cal.add(Calendar.YEAR, step)
      else -> cal.add(Calendar.MONTH, step)
    }
    return cal.timeInMillis
  }

  suspend fun processDueTemplates(dao: LekhaDao, nowMs: Long = System.currentTimeMillis()): Int {
    val due = dao.getDueRecurringTemplates(nowMs)
    var generated = 0
    for (tpl in due) {
      val biz = dao.getBusinessById(tpl.businessId) ?: continue
      val specs = decodeLines(tpl.linesJson)
      if (specs.isEmpty()) continue
      if (tpl.voucherType == "EXPENSE") {
        val totalPaise = specs.sumOf { (it.qtyMilli * it.ratePaise) / 1000L }
        val avgGstBps = specs.firstOrNull()?.taxRateBps ?: 0
        val gstPaise =
          if (avgGstBps > 0) (totalPaise * avgGstBps) / (10000 + avgGstBps)
          else 0L
        val expId = LekhaDao.newId()
        val exp =
          ExpenseEntity(
            id = expId,
            userId = tpl.userId,
            businessId = tpl.businessId,
            expenseNumber = "EXP-${expId.takeLast(6).uppercase()}",
            categoryName = tpl.title.ifBlank { "Recurring Expense" }.take(80),
            partyId = tpl.partyId,
            partyName = tpl.partyName,
            paymentMode = "CASH",
            amountPaise = totalPaise.coerceAtLeast(0L),
            gstPaise = gstPaise,
            gstRateBps = avgGstBps,
            notes = tpl.notes.ifBlank { "Auto-recurring expense (${tpl.title})" }.take(250),
            expenseDateMs = nowMs,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = nowMs,
          )
        dao.recordExpenseAtomically(exp)
        val nextRun = computeNextRunMs(tpl.nextRunMs.coerceAtLeast(nowMs), tpl.frequency, tpl.intervalCount)
        dao.upsertRecurringTemplate(
          tpl.copy(
            lastRunMs = nowMs,
            nextRunMs = nextRun,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = nowMs,
          )
        )
        generated++
        continue
      }
      val party = dao.getPartyById(tpl.partyId) ?: continue
      val vType = VoucherType.fromCode(tpl.voucherType)
      val gstAllowed = biz.gstRegistered && biz.gstRegType == "REGULAR" && vType.isGstDocument
      val lineInputs =
        specs.map {
          InvoiceLineInput(
            itemId = it.itemId,
            name = it.name,
            hsnSac = it.hsnSac,
            unit = it.unit,
            qtyMilli = it.qtyMilli,
            ratePaise = it.ratePaise,
            discountPaise = it.discountPaise,
            taxRateBps = it.taxRateBps,
            taxInclusive = it.taxInclusive,
            cessRateBps = it.cessRateBps,
          )
        }
      val calc =
        GstCalculator.calculateInvoice(
          lines = lineInputs,
          businessStateCode = biz.stateCode,
          partyStateCode = party.stateCode,
          gstInvoice = gstAllowed,
        )
      val invId = LekhaDao.newId()
      val seq = if (vType == VoucherType.SALES_INVOICE) biz.nextInvoiceNumber else (nowMs % 100_000L).coerceAtLeast(1L)
      val prefix = if (vType == VoucherType.SALES_INVOICE) biz.invoicePrefix else vType.defaultPrefix
      val invNumber = "$prefix${seq.toString().padStart(4, '0')}"
      val inv =
        InvoiceEntity(
          id = invId,
          userId = tpl.userId,
          businessId = tpl.businessId,
          partyId = party.id,
          partyName = party.name,
          partyGstin = party.gstin,
          partyStateCode = party.stateCode,
          invoiceNumber = invNumber,
          invoiceSeq = seq,
          invoiceDateMs = nowMs,
          dueDateMs = nowMs + (party.creditPeriodDays.coerceAtLeast(1) * 86_400_000L),
          supplyType = calc.supplyType.name,
          gstInvoice = gstAllowed,
          subtotalPaise = calc.subtotalPaise,
          discountPaise = calc.totalDiscountPaise,
          additionalChargesPaise = calc.additionalChargesPaise,
          cgstPaise = calc.cgstPaise,
          sgstPaise = calc.sgstPaise,
          igstPaise = calc.igstPaise,
          cessPaise = calc.cessPaise,
          roundOffPaise = calc.roundOffPaise,
          grandTotalPaise = calc.grandTotalPaise,
          paidPaise = 0L,
          status = if (calc.grandTotalPaise == 0L) "PAID" else "UNPAID",
          notes = tpl.notes.ifBlank { "Auto-issued (${tpl.title})" },
          voucherType = vType.code,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = nowMs,
        )
      val entityLines =
        calc.lines.map { c ->
          InvoiceLineEntity(
            id = LekhaDao.newId(),
            invoiceId = invId,
            itemId = c.itemId,
            name = c.name,
            hsnSac = c.hsnSac,
            unit = c.unit,
            qtyMilli = c.qtyMilli,
            ratePaise = c.ratePaise,
            discountPaise = c.discountPaise,
            taxRateBps = c.taxRateBps,
            taxablePaise = c.taxablePaise,
            cgstPaise = c.cgstPaise,
            sgstPaise = c.sgstPaise,
            igstPaise = c.igstPaise,
            totalPaise = c.totalPaise,
            cessPaise = c.cessPaise,
          )
        }
      dao.createInvoiceAtomically(inv, entityLines, upfrontPayment = null, redeemedLoyaltyPoints = 0L)
      val nextRun = computeNextRunMs(tpl.nextRunMs.coerceAtLeast(nowMs), tpl.frequency, tpl.intervalCount)
      dao.upsertRecurringTemplate(
        tpl.copy(
          lastRunMs = nowMs,
          nextRunMs = nextRun,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = nowMs,
        )
      )
      generated++
    }
    return generated
  }
}
