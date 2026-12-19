package com.example.domain

import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.LekhaDao
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.SyncStatus
import org.json.JSONArray
import org.json.JSONObject

data class RestoreSummary(
  val partiesRestored: Int,
  val itemsRestored: Int,
  val vouchersRestored: Int,
  val paymentsRestored: Int,
  val expensesRestored: Int,
)

object BackupAndImportManager {

  fun buildFullBackupJson(
    business: BusinessEntity,
    parties: List<PartyEntity>,
    items: List<ItemEntity>,
    invoices: List<InvoiceWithLines>,
    payments: List<PaymentEntity>,
    expenses: List<ExpenseEntity>,
    bankAccounts: List<BankAccountEntity>,
    godowns: List<GodownEntity>,
    categories: List<CategoryEntity>,
  ): String {
    val root = JSONObject()
    root.put("schemaVersion", 2)
    root.put("exportedAtMs", System.currentTimeMillis())
    root.put(
      "business",
      JSONObject().apply {
        put("id", business.id)
        put("legalName", business.legalName)
        put("tradeName", business.tradeName)
        put("phone", business.phone)
        put("email", business.email)
        put("gstin", business.gstin)
        put("gstRegistered", business.gstRegistered)
        put("stateCode", business.stateCode)
        put("stateName", business.stateName)
        put("address", business.address)
        put("invoicePrefix", business.invoicePrefix)
        put("nextInvoiceNumber", business.nextInvoiceNumber)
        put("upiId", business.upiId)
        put("termsAndConditions", business.termsAndConditions)
      },
    )
    root.put(
      "categories",
      JSONArray(
        categories.map { c ->
          JSONObject().apply {
            put("id", c.id)
            put("name", c.name)
            put("categoryType", c.categoryType)
          }
        }
      ),
    )
    root.put(
      "godowns",
      JSONArray(
        godowns.map { g ->
          JSONObject().apply {
            put("id", g.id)
            put("name", g.name)
            put("address", g.address)
            put("isDefault", g.isDefault)
          }
        }
      ),
    )
    root.put(
      "bankAccounts",
      JSONArray(
        bankAccounts.map { a ->
          JSONObject().apply {
            put("id", a.id)
            put("accountType", a.accountType)
            put("aliasName", a.aliasName)
            put("ifsc", a.ifsc)
            put("bankName", a.bankName)
            put("upiId", a.upiId)
            put("openingBalancePaise", a.openingBalancePaise)
            put("currentBalancePaise", a.currentBalancePaise)
          }
        }
      ),
    )
    root.put(
      "parties",
      JSONArray(
        parties.map { p ->
          JSONObject().apply {
            put("id", p.id)
            put("name", p.name)
            put("partyType", p.partyType)
            put("phone", p.phone)
            put("email", p.email)
            put("gstin", p.gstin)
            put("pan", p.pan)
            put("stateCode", p.stateCode)
            put("stateName", p.stateName)
            put("billingAddress", p.billingAddress)
            put("openingBalancePaise", p.openingBalancePaise)
            put("creditLimitPaise", p.creditLimitPaise)
            put("creditPeriodDays", p.creditPeriodDays)
          }
        }
      ),
    )
    root.put(
      "items",
      JSONArray(
        items.map { it ->
          JSONObject().apply {
            put("id", it.id)
            put("name", it.name)
            put("itemType", it.itemType)
            put("sku", it.sku)
            put("hsnSac", it.hsnSac)
            put("unit", it.unit)
            put("salePricePaise", it.salePricePaise)
            put("purchasePricePaise", it.purchasePricePaise)
            put("mrpPaise", it.mrpPaise)
            put("taxRateBps", it.taxRateBps)
            put("taxInclusive", it.taxInclusive)
            put("stockQtyMilli", it.stockQtyMilli)
            put("lowStockAlertMilli", it.lowStockAlertMilli)
            put("barcodeValue", it.barcodeValue)
          }
        }
      ),
    )
    root.put(
      "invoices",
      JSONArray(
        invoices.map { iw ->
          val inv = iw.invoice
          JSONObject().apply {
            put("id", inv.id)
            put("voucherType", inv.voucherType)
            put("partyId", inv.partyId)
            put("partyName", inv.partyName)
            put("partyGstin", inv.partyGstin)
            put("partyStateCode", inv.partyStateCode)
            put("invoiceNumber", inv.invoiceNumber)
            put("invoiceSeq", inv.invoiceSeq)
            put("invoiceDateMs", inv.invoiceDateMs)
            put("supplyType", inv.supplyType)
            put("gstInvoice", inv.gstInvoice)
            put("subtotalPaise", inv.subtotalPaise)
            put("discountPaise", inv.discountPaise)
            put("additionalChargesPaise", inv.additionalChargesPaise)
            put("cgstPaise", inv.cgstPaise)
            put("sgstPaise", inv.sgstPaise)
            put("igstPaise", inv.igstPaise)
            put("cessPaise", inv.cessPaise)
            put("roundOffPaise", inv.roundOffPaise)
            put("grandTotalPaise", inv.grandTotalPaise)
            put("paidPaise", inv.paidPaise)
            put("status", inv.status)
            put("notes", inv.notes)
            put(
              "lines",
              JSONArray(
                iw.lines.map { l ->
                  JSONObject().apply {
                    put("itemId", l.itemId)
                    put("name", l.name)
                    put("hsnSac", l.hsnSac)
                    put("unit", l.unit)
                    put("qtyMilli", l.qtyMilli)
                    put("ratePaise", l.ratePaise)
                    put("discountPaise", l.discountPaise)
                    put("taxRateBps", l.taxRateBps)
                    put("taxablePaise", l.taxablePaise)
                    put("cgstPaise", l.cgstPaise)
                    put("sgstPaise", l.sgstPaise)
                    put("igstPaise", l.igstPaise)
                    put("totalPaise", l.totalPaise)
                  }
                }
              ),
            )
          }
        }
      ),
    )
    root.put(
      "payments",
      JSONArray(
        payments.map { p ->
          JSONObject().apply {
            put("id", p.id)
            put("partyId", p.partyId)
            put("partyName", p.partyName)
            put("invoiceId", p.invoiceId ?: "")
            put("direction", p.direction)
            put("paymentMode", p.paymentMode)
            put("amountPaise", p.amountPaise)
            put("paymentDateMs", p.paymentDateMs)
            put("referenceNo", p.referenceNo)
            put("notes", p.notes)
          }
        }
      ),
    )
    root.put(
      "expenses",
      JSONArray(
        expenses.map { e ->
          JSONObject().apply {
            put("id", e.id)
            put("expenseNumber", e.expenseNumber)
            put("categoryName", e.categoryName)
            put("paymentMode", e.paymentMode)
            put("amountPaise", e.amountPaise)
            put("gstPaise", e.gstPaise)
            put("gstRateBps", e.gstRateBps)
            put("notes", e.notes)
            put("expenseDateMs", e.expenseDateMs)
          }
        }
      ),
    )
    return root.toString(2)
  }

  suspend fun restoreFullBackupJson(
    jsonText: String,
    userId: String,
    business: BusinessEntity,
    dao: LekhaDao,
  ): Result<RestoreSummary> {
    return try {
      val root = JSONObject(jsonText)
      val now = System.currentTimeMillis()
      val bizId = business.id

      val catArr = root.optJSONArray("categories")
      if (catArr != null) {
        for (i in 0 until catArr.length()) {
          val o = catArr.getJSONObject(i)
          val name = o.optString("name").trim()
          if (name.isNotEmpty()) {
            dao.upsertCategory(
              CategoryEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                name = name,
                categoryType = o.optString("categoryType", "ITEM"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
          }
        }
      }

      val gArr = root.optJSONArray("godowns")
      if (gArr != null) {
        for (i in 0 until gArr.length()) {
          val o = gArr.getJSONObject(i)
          val name = o.optString("name").trim()
          if (name.isNotEmpty()) {
            dao.upsertGodown(
              GodownEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                name = name,
                address = o.optString("address"),
                isDefault = o.optBoolean("isDefault", false),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
          }
        }
      }

      val accArr = root.optJSONArray("bankAccounts")
      if (accArr != null) {
        for (i in 0 until accArr.length()) {
          val o = accArr.getJSONObject(i)
          val alias = o.optString("aliasName").trim()
          if (alias.isNotEmpty()) {
            dao.upsertBankAccount(
              BankAccountEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                accountType = o.optString("accountType", "BANK"),
                aliasName = alias,
                ifsc = o.optString("ifsc"),
                bankName = o.optString("bankName"),
                upiId = o.optString("upiId"),
                openingBalancePaise = o.optLong("openingBalancePaise"),
                currentBalancePaise = o.optLong("currentBalancePaise"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
          }
        }
      }

      var partyCount = 0
      val pArr = root.optJSONArray("parties")
      if (pArr != null) {
        for (i in 0 until pArr.length()) {
          val o = pArr.getJSONObject(i)
          val name = o.optString("name").trim()
          if (name.isNotEmpty()) {
            val sc = o.optString("stateCode", business.stateCode).ifBlank { business.stateCode }
            dao.upsertParty(
              PartyEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                name = name,
                partyType = o.optString("partyType", o.optString("type", "CUSTOMER")),
                phone = o.optString("phone"),
                email = o.optString("email"),
                gstin = o.optString("gstin"),
                pan = o.optString("pan"),
                stateCode = sc,
                stateName = IndianStates.findByCode(sc)?.name ?: business.stateName,
                billingAddress = o.optString("billingAddress"),
                openingBalancePaise = o.optLong("openingBalancePaise"),
                creditLimitPaise = o.optLong("creditLimitPaise"),
                creditPeriodDays = o.optInt("creditPeriodDays", 15),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            partyCount++
          }
        }
      }

      var itemCount = 0
      val iArr = root.optJSONArray("items")
      if (iArr != null) {
        for (i in 0 until iArr.length()) {
          val o = iArr.getJSONObject(i)
          val name = o.optString("name").trim()
          if (name.isNotEmpty()) {
            dao.upsertItem(
              ItemEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                name = name,
                itemType = o.optString("itemType", "PRODUCT"),
                sku = o.optString("sku"),
                hsnSac = o.optString("hsnSac"),
                unit = o.optString("unit", "PCS").ifBlank { "PCS" },
                salePricePaise = o.optLong("salePricePaise"),
                purchasePricePaise = o.optLong("purchasePricePaise"),
                mrpPaise = o.optLong("mrpPaise"),
                taxRateBps = o.optInt("taxRateBps", 1800),
                taxInclusive = o.optBoolean("taxInclusive", false),
                stockQtyMilli = o.optLong("stockQtyMilli"),
                lowStockAlertMilli = o.optLong("lowStockAlertMilli", 5000L),
                barcodeValue = o.optString("barcodeValue"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            itemCount++
          }
        }
      }

      var invCount = 0
      val invArr = root.optJSONArray("invoices")
      if (invArr != null) {
        for (i in 0 until invArr.length()) {
          val o = invArr.getJSONObject(i)
          val invId = o.optString("id").ifBlank { LekhaDao.newId() }
          val num = o.optString("invoiceNumber").trim()
          if (num.isNotEmpty()) {
            val inv =
              InvoiceEntity(
                id = invId,
                userId = userId,
                businessId = bizId,
                partyId = o.optString("partyId").ifBlank { "restored_party" },
                partyName = o.optString("partyName", "Party"),
                partyGstin = o.optString("partyGstin"),
                partyStateCode = o.optString("partyStateCode", business.stateCode),
                invoiceNumber = num,
                invoiceSeq = o.optLong("invoiceSeq", i + 1L),
                invoiceDateMs = o.optLong("invoiceDateMs", now),
                supplyType = o.optString("supplyType", SupplyType.INTRA_STATE.name),
                gstInvoice = o.optBoolean("gstInvoice", true),
                subtotalPaise = o.optLong("subtotalPaise"),
                discountPaise = o.optLong("discountPaise"),
                additionalChargesPaise = o.optLong("additionalChargesPaise"),
                cgstPaise = o.optLong("cgstPaise"),
                sgstPaise = o.optLong("sgstPaise"),
                igstPaise = o.optLong("igstPaise"),
                cessPaise = o.optLong("cessPaise"),
                roundOffPaise = o.optLong("roundOffPaise"),
                grandTotalPaise = o.optLong("grandTotalPaise"),
                paidPaise = o.optLong("paidPaise"),
                status = o.optString("status", "UNPAID"),
                notes = o.optString("notes"),
                voucherType = o.optString("voucherType", "SALES_INVOICE"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            val linesArr = o.optJSONArray("lines")
            val lines = mutableListOf<InvoiceLineEntity>()
            if (linesArr != null) {
              for (j in 0 until linesArr.length()) {
                val lo = linesArr.getJSONObject(j)
                lines +=
                  InvoiceLineEntity(
                    id = LekhaDao.newId(),
                    invoiceId = invId,
                    itemId = lo.optString("itemId"),
                    name = lo.optString("name", "Item"),
                    hsnSac = lo.optString("hsnSac"),
                    unit = lo.optString("unit", "PCS"),
                    qtyMilli = lo.optLong("qtyMilli", 1000L),
                    ratePaise = lo.optLong("ratePaise"),
                    discountPaise = lo.optLong("discountPaise"),
                    taxRateBps = lo.optInt("taxRateBps"),
                    taxablePaise = lo.optLong("taxablePaise"),
                    cgstPaise = lo.optLong("cgstPaise"),
                    sgstPaise = lo.optLong("sgstPaise"),
                    igstPaise = lo.optLong("igstPaise"),
                    totalPaise = lo.optLong("totalPaise"),
                  )
              }
            }
            dao.upsertRemoteInvoice(inv, lines)
            invCount++
          }
        }
      }

      var payCount = 0
      val payArr = root.optJSONArray("payments")
      if (payArr != null) {
        for (i in 0 until payArr.length()) {
          val o = payArr.getJSONObject(i)
          val amt = o.optLong("amountPaise")
          if (amt > 0L) {
            dao.upsertPayment(
              PaymentEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                partyId = o.optString("partyId").ifBlank { "restored_party" },
                partyName = o.optString("partyName", "Party"),
                invoiceId = o.optString("invoiceId").takeIf { it.isNotBlank() },
                direction = o.optString("direction", "IN"),
                paymentMode = o.optString("paymentMode", "CASH"),
                amountPaise = amt,
                paymentDateMs = o.optLong("paymentDateMs", now),
                referenceNo = o.optString("referenceNo"),
                notes = o.optString("notes"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            payCount++
          }
        }
      }

      var expCount = 0
      val expArr = root.optJSONArray("expenses")
      if (expArr != null) {
        for (i in 0 until expArr.length()) {
          val o = expArr.getJSONObject(i)
          val amt = o.optLong("amountPaise")
          if (amt > 0L) {
            dao.upsertExpense(
              ExpenseEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                expenseNumber = o.optString("expenseNumber", "EXP-${i + 1}"),
                categoryName = o.optString("categoryName", "General"),
                paymentMode = o.optString("paymentMode", "CASH"),
                amountPaise = amt,
                gstPaise = o.optLong("gstPaise"),
                gstRateBps = o.optInt("gstRateBps"),
                notes = o.optString("notes"),
                expenseDateMs = o.optLong("expenseDateMs", now),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            expCount++
          }
        }
      }

      Result.success(RestoreSummary(partyCount, itemCount, invCount, payCount, expCount))
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  /**
   * Parses CSV rows into ItemEntity list: Name,Type,SKU,HSN,Unit,SalePrice,PurchasePrice,MRP,GstPercent,StockQty
   */
  fun parseItemsCsv(
    csvText: String,
    userId: String,
    businessId: String,
  ): List<ItemEntity> {
    val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()
    val startIdx = if (lines.first().contains("Name", ignoreCase = true)) 1 else 0
    val now = System.currentTimeMillis()
    val out = mutableListOf<ItemEntity>()
    for (idx in startIdx until lines.size) {
      val cols = splitCsvLine(lines[idx])
      val name = cols.getOrNull(0)?.trim().orEmpty()
      if (name.isEmpty()) continue
      val type = cols.getOrNull(1)?.trim()?.uppercase()?.takeIf { it in listOf("PRODUCT", "SERVICE") } ?: "PRODUCT"
      val sku = cols.getOrNull(2)?.trim().orEmpty()
      val hsn = cols.getOrNull(3)?.trim().orEmpty()
      val unit = cols.getOrNull(4)?.trim()?.ifBlank { "PCS" } ?: "PCS"
      val saleP = GstCalculator.parseRupeesToPaise(cols.getOrNull(5).orEmpty())
      val purchP = GstCalculator.parseRupeesToPaise(cols.getOrNull(6).orEmpty())
      val mrpP = GstCalculator.parseRupeesToPaise(cols.getOrNull(7).orEmpty())
      val gstPct = cols.getOrNull(8)?.trim()?.toDoubleOrNull() ?: 18.0
      val stockM = GstCalculator.parseQtyToMilli(cols.getOrNull(9).orEmpty())
      out +=
        ItemEntity(
          id = LekhaDao.newId(),
          userId = userId,
          businessId = businessId,
          name = name.take(120),
          itemType = type,
          sku = sku.take(40),
          hsnSac = hsn.take(12),
          unit = unit.take(20),
          salePricePaise = saleP,
          purchasePricePaise = purchP,
          mrpPaise = mrpP,
          taxRateBps = (gstPct * 100).toInt().coerceIn(0, 4000),
          stockQtyMilli = stockM,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
    }
    return out
  }

  /**
   * Parses CSV rows into PartyEntity list: Name,Type,Phone,Email,GSTIN,StateCode,Address,OpeningBalance
   */
  fun parsePartiesCsv(
    csvText: String,
    userId: String,
    businessId: String,
    defaultStateCode: String,
  ): List<PartyEntity> {
    val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()
    val startIdx = if (lines.first().contains("Name", ignoreCase = true)) 1 else 0
    val now = System.currentTimeMillis()
    val out = mutableListOf<PartyEntity>()
    for (idx in startIdx until lines.size) {
      val cols = splitCsvLine(lines[idx])
      val name = cols.getOrNull(0)?.trim().orEmpty()
      if (name.isEmpty()) continue
      val type = cols.getOrNull(1)?.trim()?.uppercase()?.takeIf { it in listOf("CUSTOMER", "SUPPLIER", "BOTH") } ?: "CUSTOMER"
      val phone = cols.getOrNull(2)?.trim().orEmpty()
      val email = cols.getOrNull(3)?.trim().orEmpty()
      val gstin = cols.getOrNull(4)?.trim()?.uppercase().orEmpty()
      val sc = cols.getOrNull(5)?.trim()?.takeIf { it.length == 2 } ?: defaultStateCode
      val addr = cols.getOrNull(6)?.trim().orEmpty()
      val openBal = GstCalculator.parseRupeesToPaise(cols.getOrNull(7).orEmpty())
      out +=
        PartyEntity(
          id = LekhaDao.newId(),
          userId = userId,
          businessId = businessId,
          name = name.take(120),
          partyType = type,
          phone = phone.take(20),
          email = email.take(120),
          gstin = gstin.take(15),
          stateCode = sc,
          stateName = IndianStates.findByCode(sc)?.name ?: "Maharashtra",
          billingAddress = addr.take(300),
          openingBalancePaise = openBal,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
    }
    return out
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
