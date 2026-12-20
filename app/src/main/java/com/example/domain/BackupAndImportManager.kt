package com.example.domain

import com.example.data.local.AuditLogEntity
import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CashBankTxnEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ExpenseLineEntity
import com.example.data.local.GodownEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.ItemGodownStockEntity
import com.example.data.local.ItemBatchEntity
import com.example.data.local.ItemSerialEntity
import com.example.data.local.ItemVariantEntity
import com.example.data.local.LekhaDao
import com.example.data.local.PartyAddressEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PartyItemPriceEntity
import com.example.data.local.PartyReminderEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RecurringTemplateEntity
import com.example.data.local.StaffAttendanceEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.StaffSalaryPaymentEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SyncStatus
import com.example.data.local.VoucherSequenceEntity
import org.json.JSONArray
import org.json.JSONObject

data class RestoreSummary(
  val partiesRestored: Int,
  val itemsRestored: Int,
  val vouchersRestored: Int,
  val paymentsRestored: Int,
  val expensesRestored: Int,
  val extrasRestored: Int = 0,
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
    itemGodownStocks: List<ItemGodownStockEntity> = emptyList(),
    stockMovements: List<StockMovementEntity> = emptyList(),
    itemSerials: List<ItemSerialEntity> = emptyList(),
    partyItemPrices: List<PartyItemPriceEntity> = emptyList(),
    cashBankTxns: List<CashBankTxnEntity> = emptyList(),
    partyReminders: List<PartyReminderEntity> = emptyList(),
    voucherSequences: List<VoucherSequenceEntity> = emptyList(),
    recurringTemplates: List<RecurringTemplateEntity> = emptyList(),
    staffMembers: List<StaffMemberEntity> = emptyList(),
    staffAttendance: List<StaffAttendanceEntity> = emptyList(),
    staffSalaryPayments: List<StaffSalaryPaymentEntity> = emptyList(),
    partyAddresses: List<PartyAddressEntity> = emptyList(),
    itemVariants: List<ItemVariantEntity> = emptyList(),
    expenseLines: List<ExpenseLineEntity> = emptyList(),
    itemBatches: List<ItemBatchEntity> = emptyList(),
    auditLogs: List<AuditLogEntity> = emptyList(),
  ): String {
    val root = JSONObject()
    root.put("schemaVersion", 5)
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
        put("fyStartMonth", business.fyStartMonth)
        put("gstRegType", business.gstRegType)
        put("isGodownEnabled", business.isGodownEnabled)
        put("selectedThemeId", business.selectedThemeId)
        put("themeColorHex", business.themeColorHex)
        put("loyaltyEnabled", business.loyaltyEnabled)
        put("loyaltyPointsPer100Rs", business.loyaltyPointsPer100Rs)
        put("allowNegativeStock", business.allowNegativeStock)
        put("referralCode", business.referralCode)
        put("referredByCode", business.referredByCode)
        put("customFieldsConfigJson", business.customFieldsConfigJson)
        put("invoiceSettingsJson", business.invoiceSettingsJson)
      },
    )
    root.put(
      "categories",
      JSONArray(
        categories.filter { !it.deleted }.map { c ->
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
        godowns.filter { !it.deleted }.map { g ->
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
      "itemGodownStocks",
      JSONArray(
        itemGodownStocks.filter { !it.deleted }.map { gs ->
          JSONObject().apply {
            put("id", gs.id)
            put("itemId", gs.itemId)
            put("godownId", gs.godownId)
            put("qtyMilli", gs.qtyMilli)
          }
        }
      ),
    )
    root.put(
      "bankAccounts",
      JSONArray(
        bankAccounts.filter { !it.deleted }.map { a ->
          JSONObject().apply {
            put("id", a.id)
            put("accountType", a.accountType)
            put("aliasName", a.aliasName)
            put("accountNoMasked", a.accountNoMasked)
            put("ifsc", a.ifsc)
            put("bankName", a.bankName)
            put("branchName", a.branchName)
            put("upiId", a.upiId)
            put("openingBalancePaise", a.openingBalancePaise)
            put("currentBalancePaise", a.currentBalancePaise)
            put("isDefault", a.isDefault)
            put("loanInterestRateBps", a.loanInterestRateBps)
            put("loanTenureMonths", a.loanTenureMonths)
            put("loanEmiDay", a.loanEmiDay)
            put("loanStartMs", a.loanStartMs)
          }
        }
      ),
    )
    root.put(
      "cashBankTxns",
      JSONArray(
        cashBankTxns.filter { !it.deleted }.map { t ->
          JSONObject().apply {
            put("id", t.id)
            put("accountId", t.accountId)
            put("counterAccountId", t.counterAccountId)
            put("txnType", t.txnType)
            put("amountPaise", t.amountPaise)
            put("voucherId", t.voucherId)
            put("notes", t.notes)
            put("txnDateMs", t.txnDateMs)
          }
        }
      ),
    )
    root.put(
      "parties",
      JSONArray(
        parties.filter { !it.deleted }.map { p ->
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
            put("shippingAddress", p.shippingAddress)
            put("openingBalancePaise", p.openingBalancePaise)
            put("creditLimitPaise", p.creditLimitPaise)
            put("creditPeriodDays", p.creditPeriodDays)
            put("categoryId", p.categoryId)
            put("loyaltyPoints", p.loyaltyPoints)
            if (p.dobMs != null) put("dobMs", p.dobMs)
            put("notes", p.notes)
            put("contactPerson", p.contactPerson)
            put("customFieldsJson", p.customFieldsJson)
            if (p.lastRemindedAtMs != null) put("lastRemindedAtMs", p.lastRemindedAtMs)
          }
        }
      ),
    )
    root.put(
      "items",
      JSONArray(
        items.filter { !it.deleted }.map { it ->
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
            put("wholesalePricePaise", it.wholesalePricePaise)
            put("wholesaleMinQtyMilli", it.wholesaleMinQtyMilli)
            put("taxRateBps", it.taxRateBps)
            put("cessRateBps", it.cessRateBps)
            put("taxInclusive", it.taxInclusive)
            put("purchaseTaxInclusive", it.purchaseTaxInclusive)
            put("stockQtyMilli", it.stockQtyMilli)
            put("lowStockAlertMilli", it.lowStockAlertMilli)
            put("barcodeValue", it.barcodeValue)
            put("categoryId", it.categoryId)
            put("altUnit", it.altUnit)
            put("altUnitConversionMilli", it.altUnitConversionMilli)
            put("batchNo", it.batchNo)
            if (it.expiryMs != null) put("expiryMs", it.expiryMs)
            put("serialTracking", it.serialTracking)
            put("imageUri", it.imageUri)
            put("customFieldsJson", it.customFieldsJson)
          }
        }
      ),
    )
    root.put(
      "itemSerials",
      JSONArray(
        itemSerials.filter { !it.deleted }.map { s ->
          JSONObject().apply {
            put("id", s.id)
            put("itemId", s.itemId)
            put("godownId", s.godownId)
            put("serialNo", s.serialNo)
            put("status", s.status)
            put("purchaseVoucherId", s.purchaseVoucherId)
            put("saleVoucherId", s.saleVoucherId)
          }
        }
      ),
    )
    root.put(
      "partyItemPrices",
      JSONArray(
        partyItemPrices.filter { !it.deleted }.map { pip ->
          JSONObject().apply {
            put("id", pip.id)
            put("partyId", pip.partyId)
            put("itemId", pip.itemId)
            put("customPricePaise", pip.customPricePaise)
          }
        }
      ),
    )
    root.put(
      "invoices",
      JSONArray(
        invoices.filter { !it.invoice.deleted }.map { iw ->
          val inv = iw.invoice
          JSONObject().apply {
            put("id", inv.id)
            put("voucherType", inv.voucherType)
            put("sourceVoucherId", inv.sourceVoucherId)
            put("partyId", inv.partyId)
            put("partyName", inv.partyName)
            put("partyGstin", inv.partyGstin)
            put("partyStateCode", inv.partyStateCode)
            put("invoiceNumber", inv.invoiceNumber)
            put("invoiceSeq", inv.invoiceSeq)
            put("invoiceDateMs", inv.invoiceDateMs)
            if (inv.dueDateMs != null) put("dueDateMs", inv.dueDateMs)
            put("supplyType", inv.supplyType)
            put("gstInvoice", inv.gstInvoice)
            put("subtotalPaise", inv.subtotalPaise)
            put("discountPaise", inv.discountPaise)
            put("additionalChargesPaise", inv.additionalChargesPaise)
            put("cgstPaise", inv.cgstPaise)
            put("sgstPaise", inv.sgstPaise)
            put("igstPaise", inv.igstPaise)
            put("cessPaise", inv.cessPaise)
            put("tdsPaise", inv.tdsPaise)
            put("tcsPaise", inv.tcsPaise)
            put("taxSourceName", inv.taxSourceName)
            put("roundOffPaise", inv.roundOffPaise)
            put("grandTotalPaise", inv.grandTotalPaise)
            put("paidPaise", inv.paidPaise)
            put("status", inv.status)
            put("notes", inv.notes)
            put("currencyCode", inv.currencyCode)
            put("exchangeRateMicros", inv.exchangeRateMicros)
            put("godownId", inv.godownId)
            put("shippingAddress", inv.shippingAddress)
            put("poNumber", inv.poNumber)
            put("ewayBillNo", inv.ewayBillNo)
            put("vehicleNo", inv.vehicleNo)
            put("transporterName", inv.transporterName)
            put("transportDistanceKm", inv.transportDistanceKm)
            put("createdByStaffId", inv.createdByStaffId)
            put("createdByStaffName", inv.createdByStaffName)
            put("extraChargesJson", inv.extraChargesJson)
            put("customColumnsJson", inv.customColumnsJson)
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
                    put("freeQtyMilli", l.freeQtyMilli)
                    put("ratePaise", l.ratePaise)
                    put("discountPaise", l.discountPaise)
                    put("taxRateBps", l.taxRateBps)
                    put("taxablePaise", l.taxablePaise)
                    put("cgstPaise", l.cgstPaise)
                    put("sgstPaise", l.sgstPaise)
                    put("igstPaise", l.igstPaise)
                    put("cessPaise", l.cessPaise)
                    put("totalPaise", l.totalPaise)
                    put("batchNo", l.batchNo)
                    put("serialNumbersJson", l.serialNumbersJson)
                    put("godownId", l.godownId)
                    put("variantId", l.variantId)
                    put("customColumnsJson", l.customColumnsJson)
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
        payments.filter { !it.deleted }.map { p ->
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
            put("tdsPaise", p.tdsPaise)
            put("accountId", p.accountId)
            put("allocationsJson", p.allocationsJson)
            put("chequeStatus", p.chequeStatus)
            if (p.chequeDateMs != null) put("chequeDateMs", p.chequeDateMs)
            put("bankName", p.bankName)
            put("discountPaise", p.discountPaise)
            put("receiptNumber", p.receiptNumber)
          }
        }
      ),
    )
    root.put(
      "expenses",
      JSONArray(
        expenses.filter { !it.deleted }.map { e ->
          JSONObject().apply {
            put("id", e.id)
            put("expenseNumber", e.expenseNumber)
            put("categoryId", e.categoryId)
            put("categoryName", e.categoryName)
            put("partyId", e.partyId)
            put("partyName", e.partyName)
            put("paymentMode", e.paymentMode)
            put("accountId", e.accountId)
            put("amountPaise", e.amountPaise)
            put("gstPaise", e.gstPaise)
            put("gstRateBps", e.gstRateBps)
            put("notes", e.notes)
            put("expenseDateMs", e.expenseDateMs)
          }
        }
      ),
    )
    root.put(
      "stockMovements",
      JSONArray(
        stockMovements.filter { !it.deleted }.map { m ->
          JSONObject().apply {
            put("id", m.id)
            put("itemId", m.itemId)
            put("godownId", m.godownId)
            put("destGodownId", m.destGodownId)
            put("voucherId", m.voucherId)
            put("movementType", m.movementType)
            put("qtyDeltaMilli", m.qtyDeltaMilli)
            put("unitCostPaise", m.unitCostPaise)
            put("remarks", m.remarks)
            put("occurredAtMs", m.occurredAtMs)
          }
        }
      ),
    )
    root.put(
      "partyReminders",
      JSONArray(
        partyReminders.filter { !it.deleted }.map { r ->
          JSONObject().apply {
            put("id", r.id)
            put("partyId", r.partyId)
            put("partyName", r.partyName)
            put("title", r.title)
            put("notes", r.notes)
            put("remindAtMs", r.remindAtMs)
            put("completed", r.completed)
          }
        }
      ),
    )
    root.put(
      "voucherSequences",
      JSONArray(
        voucherSequences.filter { !it.deleted }.map { vs ->
          JSONObject().apply {
            put("id", vs.id)
            put("voucherType", vs.voucherType)
            put("fiscalYear", vs.fiscalYear)
            put("prefix", vs.prefix)
            put("nextSeq", vs.nextSeq)
          }
        }
      ),
    )
    root.put(
      "recurringTemplates",
      JSONArray(
        recurringTemplates.filter { !it.deleted }.map { rt ->
          JSONObject().apply {
            put("id", rt.id)
            put("title", rt.title)
            put("partyId", rt.partyId)
            put("partyName", rt.partyName)
            put("voucherType", rt.voucherType)
            put("frequency", rt.frequency)
            put("intervalCount", rt.intervalCount)
            put("nextRunMs", rt.nextRunMs)
            if (rt.lastRunMs != null) put("lastRunMs", rt.lastRunMs)
            put("active", rt.active)
            put("linesJson", rt.linesJson)
            put("notes", rt.notes)
            put("autoSendReminder", rt.autoSendReminder)
          }
        }
      ),
    )
    root.put(
      "staffMembers",
      JSONArray(
        staffMembers.filter { !it.deleted }.map { st ->
          JSONObject().apply {
            put("id", st.id)
            put("name", st.name)
            put("phone", st.phone)
            put("role", st.role)
            put("pinHash", st.pinHash)
            put("active", st.active)
            put("dailyRatePaise", st.dailyRatePaise)
            put("salaryCycle", st.salaryCycle)
            put("email", st.email)
            put("linkedUid", st.linkedUid)
            put("inviteCode", st.inviteCode)
          }
        }
      ),
    )
    root.put(
      "staffAttendance",
      JSONArray(
        staffAttendance.filter { !it.deleted }.map { a ->
          JSONObject().apply {
            put("id", a.id); put("staffId", a.staffId); put("staffName", a.staffName)
            put("dateKey", a.dateKey); put("status", a.status)
            put("overtimeMinutes", a.overtimeMinutes); put("overtimePayPaise", a.overtimePayPaise); put("notes", a.notes)
          }
        }
      ),
    )
    root.put(
      "staffSalaryPayments",
      JSONArray(
        staffSalaryPayments.filter { !it.deleted }.map { sp ->
          JSONObject().apply {
            put("id", sp.id); put("staffId", sp.staffId); put("staffName", sp.staffName)
            put("monthKey", sp.monthKey); put("entryType", sp.entryType); put("amountPaise", sp.amountPaise)
            put("paymentMode", sp.paymentMode); put("accountId", sp.accountId); put("paidAtMs", sp.paidAtMs); put("notes", sp.notes)
          }
        }
      ),
    )
    root.put(
      "partyAddresses",
      JSONArray(
        partyAddresses.filter { !it.deleted }.map { ad ->
          JSONObject().apply {
            put("id", ad.id); put("partyId", ad.partyId); put("label", ad.label)
            put("addressLine", ad.addressLine); put("city", ad.city); put("stateCode", ad.stateCode)
            put("pincode", ad.pincode); put("isDefault", ad.isDefault)
          }
        }
      ),
    )
    root.put(
      "itemVariants",
      JSONArray(
        itemVariants.filter { !it.deleted }.map { v ->
          JSONObject().apply {
            put("id", v.id); put("itemId", v.itemId); put("variantName", v.variantName)
            put("sku", v.sku); put("barcodeValue", v.barcodeValue); put("salePricePaise", v.salePricePaise)
            put("purchasePricePaise", v.purchasePricePaise); put("stockQtyMilli", v.stockQtyMilli)
          }
        }
      ),
    )
    root.put(
      "expenseLines",
      JSONArray(
        expenseLines.filter { !it.deleted }.map { el ->
          JSONObject().apply {
            put("id", el.id); put("expenseId", el.expenseId); put("itemName", el.itemName)
            put("qtyMilli", el.qtyMilli); put("ratePaise", el.ratePaise); put("taxRateBps", el.taxRateBps); put("amountPaise", el.amountPaise)
          }
        }
      ),
    )
    root.put(
      "itemBatches",
      JSONArray(
        itemBatches.filter { !it.deleted }.map { b ->
          JSONObject().apply {
            put("id", b.id); put("itemId", b.itemId); put("batchNo", b.batchNo)
            b.expiryMs?.let { put("expiryMs", it) }
            put("qtyMilli", b.qtyMilli); put("mrpPaise", b.mrpPaise)
            put("purchasePricePaise", b.purchasePricePaise); put("salePricePaise", b.salePricePaise)
          }
        }
      ),
    )
    root.put(
      "auditLogs",
      JSONArray(
        auditLogs.filter { !it.deleted }.map { al ->
          JSONObject().apply {
            put("id", al.id)
            put("staffId", al.staffId)
            put("staffName", al.staffName)
            put("action", al.action)
            put("entityType", al.entityType)
            put("entityId", al.entityId)
            put("summary", al.summary)
            put("occurredAtMs", al.occurredAtMs)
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
      var extras = 0

      val bizObj = root.optJSONObject("business")
      if (bizObj != null) {
        val mergedStateCode = business.stateCode.ifBlank { bizObj.optString("stateCode", business.stateCode) }.ifBlank { "27" }
        dao.upsertBusiness(
          business.copy(
            legalName = business.legalName.ifBlank { bizObj.optString("legalName", business.legalName) },
            tradeName = bizObj.optString("tradeName", business.tradeName),
            phone = business.phone.ifBlank { bizObj.optString("phone", business.phone) },
            email = business.email.ifBlank { bizObj.optString("email", business.email) },
            gstin = business.gstin.ifBlank { bizObj.optString("gstin", business.gstin) },
            gstRegistered = business.gstRegistered || bizObj.optBoolean("gstRegistered", false),
            stateCode = mergedStateCode,
            stateName = business.stateName.ifBlank {
              bizObj.optString("stateName").ifBlank { IndianStates.findByCode(mergedStateCode)?.name ?: "Maharashtra" }
            },
            address = business.address.ifBlank { bizObj.optString("address", business.address) },
            invoicePrefix = business.invoicePrefix.ifBlank { bizObj.optString("invoicePrefix", "INV-") },
            upiId = business.upiId.ifBlank { bizObj.optString("upiId", business.upiId) },
            termsAndConditions = business.termsAndConditions.ifBlank { bizObj.optString("termsAndConditions", business.termsAndConditions) },
            fyStartMonth = bizObj.optInt("fyStartMonth", business.fyStartMonth),
            gstRegType = bizObj.optString("gstRegType", business.gstRegType),
            isGodownEnabled = bizObj.optBoolean("isGodownEnabled", business.isGodownEnabled),
            selectedThemeId = bizObj.optString("selectedThemeId", business.selectedThemeId),
            themeColorHex = bizObj.optString("themeColorHex", business.themeColorHex),
            loyaltyEnabled = bizObj.optBoolean("loyaltyEnabled", business.loyaltyEnabled),
            loyaltyPointsPer100Rs = bizObj.optInt("loyaltyPointsPer100Rs", business.loyaltyPointsPer100Rs),
            allowNegativeStock = bizObj.optBoolean("allowNegativeStock", business.allowNegativeStock),
            referredByCode = business.referredByCode.ifBlank { bizObj.optString("referredByCode", "") },
            customFieldsConfigJson = bizObj.optString("customFieldsConfigJson", business.customFieldsConfigJson),
            invoiceSettingsJson = bizObj.optString("invoiceSettingsJson", business.invoiceSettingsJson),
            nextInvoiceNumber = maxOf(business.nextInvoiceNumber, bizObj.optLong("nextInvoiceNumber", 1L)),
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }

      root.optJSONArray("categories")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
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
            extras++
          }
        }
      }

      root.optJSONArray("godowns")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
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
            extras++
          }
        }
      }

      root.optJSONArray("itemGodownStocks")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertItemGodownStock(
            ItemGodownStockEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              itemId = o.optString("itemId"),
              godownId = o.optString("godownId"),
              qtyMilli = o.optLong("qtyMilli"),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("bankAccounts")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val alias = o.optString("aliasName").trim()
          if (alias.isNotEmpty()) {
            dao.upsertBankAccount(
              BankAccountEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                accountType = o.optString("accountType", "BANK"),
                aliasName = alias,
                accountNoMasked = o.optString("accountNoMasked"),
                ifsc = o.optString("ifsc"),
                bankName = o.optString("bankName"),
                branchName = o.optString("branchName"),
                upiId = o.optString("upiId"),
                openingBalancePaise = o.optLong("openingBalancePaise"),
                currentBalancePaise = o.optLong("currentBalancePaise"),
                isDefault = o.optBoolean("isDefault", false),
                loanInterestRateBps = o.optInt("loanInterestRateBps", 0),
                loanTenureMonths = o.optInt("loanTenureMonths", 0),
                loanEmiDay = o.optInt("loanEmiDay", 5),
                loanStartMs = o.optLong("loanStartMs", 0L),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            extras++
          }
        }
      }

      root.optJSONArray("cashBankTxns")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertCashBankTxn(
            CashBankTxnEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              accountId = o.optString("accountId"),
              counterAccountId = o.optString("counterAccountId"),
              txnType = o.optString("txnType", "ADD"),
              amountPaise = o.optLong("amountPaise"),
              voucherId = o.optString("voucherId"),
              notes = o.optString("notes"),
              txnDateMs = o.optLong("txnDateMs", now),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      var partyCount = 0
      root.optJSONArray("parties")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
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
                shippingAddress = o.optString("shippingAddress"),
                openingBalancePaise = o.optLong("openingBalancePaise"),
                creditLimitPaise = o.optLong("creditLimitPaise"),
                creditPeriodDays = o.optInt("creditPeriodDays", 15),
                categoryId = o.optString("categoryId"),
                loyaltyPoints = o.optLong("loyaltyPoints", 0L),
                dobMs = if (o.has("dobMs")) o.optLong("dobMs") else null,
                notes = o.optString("notes"),
                contactPerson = o.optString("contactPerson"),
                customFieldsJson = o.optString("customFieldsJson"),
                lastRemindedAtMs = if (o.has("lastRemindedAtMs")) o.optLong("lastRemindedAtMs") else null,
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            partyCount++
          }
        }
      }

      var itemCount = 0
      root.optJSONArray("items")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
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
                wholesalePricePaise = o.optLong("wholesalePricePaise"),
                wholesaleMinQtyMilli = o.optLong("wholesaleMinQtyMilli"),
                taxRateBps = o.optInt("taxRateBps", 1800),
                cessRateBps = o.optInt("cessRateBps", 0),
                taxInclusive = o.optBoolean("taxInclusive", false),
                purchaseTaxInclusive = o.optBoolean("purchaseTaxInclusive", false),
                stockQtyMilli = o.optLong("stockQtyMilli"),
                lowStockAlertMilli = o.optLong("lowStockAlertMilli", 5000L),
                barcodeValue = o.optString("barcodeValue"),
                categoryId = o.optString("categoryId"),
                altUnit = o.optString("altUnit"),
                altUnitConversionMilli = o.optLong("altUnitConversionMilli", 1000L),
                batchNo = o.optString("batchNo"),
                expiryMs = if (o.has("expiryMs")) o.optLong("expiryMs") else null,
                serialTracking = o.optBoolean("serialTracking", false),
                imageUri = o.optString("imageUri"),
                customFieldsJson = o.optString("customFieldsJson"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            itemCount++
          }
        }
      }

      root.optJSONArray("itemSerials")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertItemSerial(
            ItemSerialEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              itemId = o.optString("itemId"),
              godownId = o.optString("godownId"),
              serialNo = o.optString("serialNo"),
              status = o.optString("status", "IN_STOCK"),
              purchaseVoucherId = o.optString("purchaseVoucherId"),
              saleVoucherId = o.optString("saleVoucherId"),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("partyItemPrices")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertPartyItemPrice(
            PartyItemPriceEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              partyId = o.optString("partyId"),
              itemId = o.optString("itemId"),
              customPricePaise = o.optLong("customPricePaise"),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      var invCount = 0
      root.optJSONArray("invoices")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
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
                dueDateMs = if (o.has("dueDateMs")) o.optLong("dueDateMs") else null,
                supplyType = o.optString("supplyType", SupplyType.INTRA_STATE.name),
                gstInvoice = o.optBoolean("gstInvoice", true),
                subtotalPaise = o.optLong("subtotalPaise"),
                discountPaise = o.optLong("discountPaise"),
                additionalChargesPaise = o.optLong("additionalChargesPaise"),
                cgstPaise = o.optLong("cgstPaise"),
                sgstPaise = o.optLong("sgstPaise"),
                igstPaise = o.optLong("igstPaise"),
                cessPaise = o.optLong("cessPaise"),
                tdsPaise = o.optLong("tdsPaise"),
                tcsPaise = o.optLong("tcsPaise"),
                taxSourceName = o.optString("taxSourceName"),
                roundOffPaise = o.optLong("roundOffPaise"),
                grandTotalPaise = o.optLong("grandTotalPaise"),
                paidPaise = o.optLong("paidPaise"),
                status = o.optString("status", "UNPAID"),
                notes = o.optString("notes"),
                voucherType = o.optString("voucherType", "SALES_INVOICE"),
                sourceVoucherId = o.optString("sourceVoucherId"),
                currencyCode = o.optString("currencyCode", "INR"),
                exchangeRateMicros = o.optLong("exchangeRateMicros", 1_000_000L),
                godownId = o.optString("godownId"),
                shippingAddress = o.optString("shippingAddress"),
                poNumber = o.optString("poNumber"),
                ewayBillNo = o.optString("ewayBillNo"),
                vehicleNo = o.optString("vehicleNo"),
                transporterName = o.optString("transporterName"),
                transportDistanceKm = o.optInt("transportDistanceKm", 0),
                createdByStaffId = o.optString("createdByStaffId"),
                createdByStaffName = o.optString("createdByStaffName"),
                extraChargesJson = o.optString("extraChargesJson"),
                customColumnsJson = o.optString("customColumnsJson"),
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
                    freeQtyMilli = lo.optLong("freeQtyMilli", 0L),
                    ratePaise = lo.optLong("ratePaise"),
                    discountPaise = lo.optLong("discountPaise"),
                    taxRateBps = lo.optInt("taxRateBps"),
                    taxablePaise = lo.optLong("taxablePaise"),
                    cgstPaise = lo.optLong("cgstPaise"),
                    sgstPaise = lo.optLong("sgstPaise"),
                    igstPaise = lo.optLong("igstPaise"),
                    cessPaise = lo.optLong("cessPaise"),
                    totalPaise = lo.optLong("totalPaise"),
                    batchNo = lo.optString("batchNo"),
                    serialNumbersJson = lo.optString("serialNumbersJson"),
                    godownId = lo.optString("godownId"),
                    variantId = lo.optString("variantId"),
                    customColumnsJson = lo.optString("customColumnsJson"),
                  )
              }
            }
            dao.upsertRemoteInvoice(inv, lines)
            invCount++
          }
        }
      }

      var payCount = 0
      root.optJSONArray("payments")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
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
                tdsPaise = o.optLong("tdsPaise"),
                accountId = o.optString("accountId"),
                allocationsJson = o.optString("allocationsJson"),
                chequeStatus = o.optString("chequeStatus", "CLEARED"),
                chequeDateMs = if (o.has("chequeDateMs")) o.optLong("chequeDateMs") else null,
                bankName = o.optString("bankName"),
                discountPaise = o.optLong("discountPaise", 0L),
                receiptNumber = o.optString("receiptNumber"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            payCount++
          }
        }
      }

      var expCount = 0
      root.optJSONArray("expenses")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val amt = o.optLong("amountPaise")
          if (amt > 0L) {
            dao.upsertExpense(
              ExpenseEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                expenseNumber = o.optString("expenseNumber", "EXP-${i + 1}"),
                categoryId = o.optString("categoryId"),
                categoryName = o.optString("categoryName", "General"),
                partyId = o.optString("partyId"),
                partyName = o.optString("partyName"),
                paymentMode = o.optString("paymentMode", "CASH"),
                accountId = o.optString("accountId"),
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

      root.optJSONArray("stockMovements")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertStockMovement(
            StockMovementEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              itemId = o.optString("itemId"),
              godownId = o.optString("godownId"),
              destGodownId = o.optString("destGodownId"),
              voucherId = o.optString("voucherId"),
              movementType = o.optString("movementType", "ADJUST_IN"),
              qtyDeltaMilli = o.optLong("qtyDeltaMilli"),
              unitCostPaise = o.optLong("unitCostPaise"),
              remarks = o.optString("remarks"),
              occurredAtMs = o.optLong("occurredAtMs", now),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("partyReminders")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertPartyReminder(
            PartyReminderEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              partyId = o.optString("partyId"),
              partyName = o.optString("partyName"),
              title = o.optString("title", "Follow-up"),
              notes = o.optString("notes"),
              remindAtMs = o.optLong("remindAtMs", now),
              completed = o.optBoolean("completed", false),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("voucherSequences")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertVoucherSequence(
            VoucherSequenceEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              voucherType = o.optString("voucherType"),
              fiscalYear = o.optString("fiscalYear"),
              prefix = o.optString("prefix"),
              nextSeq = o.optLong("nextSeq", 1L),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("recurringTemplates")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertRecurringTemplate(
            RecurringTemplateEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId,
              businessId = bizId,
              title = o.optString("title", "Recurring"),
              partyId = o.optString("partyId"),
              partyName = o.optString("partyName"),
              voucherType = o.optString("voucherType", "SALES_INVOICE"),
              frequency = o.optString("frequency", "MONTHLY"),
              intervalCount = o.optInt("intervalCount", 1),
              nextRunMs = o.optLong("nextRunMs", now),
              lastRunMs = if (o.has("lastRunMs")) o.optLong("lastRunMs") else null,
              active = o.optBoolean("active", true),
              linesJson = o.optString("linesJson", "[]"),
              notes = o.optString("notes"),
              autoSendReminder = o.optBoolean("autoSendReminder", false),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("staffMembers")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val name = o.optString("name").trim()
          if (name.isNotEmpty()) {
            dao.upsertStaffMember(
              StaffMemberEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                name = name,
                phone = o.optString("phone"),
                role = o.optString("role", "CASHIER"),
                pinHash = o.optString("pinHash"),
                active = o.optBoolean("active", true),
                dailyRatePaise = o.optLong("dailyRatePaise", 0L),
                salaryCycle = o.optString("salaryCycle", "MONTHLY"),
                email = o.optString("email"),
                linkedUid = o.optString("linkedUid"),
                inviteCode = o.optString("inviteCode"),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            extras++
          }
        }
      }

      root.optJSONArray("staffAttendance")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertStaffAttendance(
            StaffAttendanceEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId, businessId = bizId,
              staffId = o.optString("staffId"), staffName = o.optString("staffName"),
              dateKey = o.optString("dateKey"), status = o.optString("status", "PRESENT"),
              overtimeMinutes = o.optInt("overtimeMinutes", 0), overtimePayPaise = o.optLong("overtimePayPaise", 0L),
              notes = o.optString("notes"), syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("staffSalaryPayments")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertStaffSalaryPayment(
            StaffSalaryPaymentEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId, businessId = bizId,
              staffId = o.optString("staffId"), staffName = o.optString("staffName"),
              monthKey = o.optString("monthKey"), entryType = o.optString("entryType", "SALARY"),
              amountPaise = o.optLong("amountPaise", 0L), paymentMode = o.optString("paymentMode", "CASH"),
              accountId = o.optString("accountId"), paidAtMs = o.optLong("paidAtMs", now),
              notes = o.optString("notes"), syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("partyAddresses")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertPartyAddress(
            PartyAddressEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId, businessId = bizId,
              partyId = o.optString("partyId"), label = o.optString("label", "Branch"),
              addressLine = o.optString("addressLine"), city = o.optString("city"),
              stateCode = o.optString("stateCode", "27"), pincode = o.optString("pincode"),
              isDefault = o.optBoolean("isDefault", false), syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("itemVariants")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertItemVariant(
            ItemVariantEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId, businessId = bizId,
              itemId = o.optString("itemId"), variantName = o.optString("variantName"),
              sku = o.optString("sku"), barcodeValue = o.optString("barcodeValue"),
              salePricePaise = o.optLong("salePricePaise", 0L), purchasePricePaise = o.optLong("purchasePricePaise", 0L),
              stockQtyMilli = o.optLong("stockQtyMilli", 0L), syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("expenseLines")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          dao.upsertExpenseLine(
            ExpenseLineEntity(
              id = o.optString("id").ifBlank { LekhaDao.newId() },
              userId = userId, businessId = bizId,
              expenseId = o.optString("expenseId"), itemName = o.optString("itemName"),
              qtyMilli = o.optLong("qtyMilli", 1000L), ratePaise = o.optLong("ratePaise", 0L),
              taxRateBps = o.optInt("taxRateBps", 0), amountPaise = o.optLong("amountPaise", 0L),
              syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now,
            )
          )
          extras++
        }
      }

      root.optJSONArray("itemBatches")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val batchNo = o.optString("batchNo").trim()
          if (batchNo.isNotEmpty()) {
            dao.upsertItemBatch(
              ItemBatchEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId, businessId = bizId,
                itemId = o.optString("itemId"), batchNo = batchNo,
                expiryMs = if (o.has("expiryMs") && !o.isNull("expiryMs")) o.optLong("expiryMs") else null,
                qtyMilli = o.optLong("qtyMilli", 0L), mrpPaise = o.optLong("mrpPaise", 0L),
                purchasePricePaise = o.optLong("purchasePricePaise", 0L), salePricePaise = o.optLong("salePricePaise", 0L),
                syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now,
              )
            )
            extras++
          }
        }
      }

      root.optJSONArray("auditLogs")?.let { arr ->
        for (i in 0 until arr.length()) {
          val o = arr.getJSONObject(i)
          val action = o.optString("action").trim()
          if (action.isNotEmpty()) {
            dao.upsertAuditLog(
              AuditLogEntity(
                id = o.optString("id").ifBlank { LekhaDao.newId() },
                userId = userId,
                businessId = bizId,
                staffId = o.optString("staffId"),
                staffName = o.optString("staffName", "Owner").ifBlank { "Owner" },
                action = action,
                entityType = o.optString("entityType"),
                entityId = o.optString("entityId"),
                summary = o.optString("summary"),
                occurredAtMs = o.optLong("occurredAtMs", now),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            extras++
          }
        }
      }

      Result.success(RestoreSummary(partyCount, itemCount, invCount, payCount, expCount, extras))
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
          pan = IndianStates.extractPanFromGstin(gstin) ?: "",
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
