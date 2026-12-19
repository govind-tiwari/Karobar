package com.example.data.remote

import com.example.data.local.BankAccountEntity
import com.example.data.local.BusinessEntity
import com.example.data.local.CashBankTxnEntity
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
import com.example.data.local.StockMovementEntity
import com.example.data.local.SyncStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class SyncSummary(
  val pushedCount: Int,
  val pulledCount: Int,
  val syncedAtMs: Long,
)

class FirestoreSyncRepository(
  private val db: FirebaseFirestore,
  private val dao: LekhaDao,
) {
  private val auth = Firebase.auth

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before syncing.")
  }

  private fun nonEmptyOrNull(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }

  suspend fun ensureUserProfile(userId: String, activeBusinessId: String?): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Authenticated user mismatch." }
      val user = auth.currentUser
      val ref = db.collection("users").document(userId)
      val snap = ref.get().await()
      if (!snap.exists()) {
        val payload =
          mapOf(
            "userId" to userId,
            "email" to nonEmptyOrNull(user?.email),
            "displayName" to nonEmptyOrNull(user?.displayName),
            "activeBusinessId" to nonEmptyOrNull(activeBusinessId),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        ref.set(payload).await()
      } else {
        val update =
          mapOf(
            "email" to nonEmptyOrNull(user?.email),
            "displayName" to nonEmptyOrNull(user?.displayName),
            "activeBusinessId" to nonEmptyOrNull(activeBusinessId),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        ref.update(update).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun syncBidirectional(userId: String): Result<SyncSummary> {
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Authenticated user mismatch." }
      val pushed = pushPending(userId)
      val pulled = pullFromCloud(userId)
      Result.success(SyncSummary(pushed, pulled, System.currentTimeMillis()))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$userId")
      Result.failure(e)
    }
  }

  private suspend fun pushPending(userId: String): Int {
    var count = 0
    val userRef = db.collection("users").document(userId)

    val dirtyBusinesses = dao.getDirtyBusinesses(userId)
    for (biz in dirtyBusinesses) {
      pushBusiness(userId, biz)
      dao.markBusinessSyncStatus(biz.id, SyncStatus.SYNCED)
      count++
    }
    for (cat in dao.getDirtyCategories(userId)) {
      pushCategory(userId, cat)
      dao.markCategorySyncStatus(cat.id, SyncStatus.SYNCED)
      count++
    }
    for (godown in dao.getDirtyGodowns(userId)) {
      pushGodown(userId, godown)
      dao.markGodownSyncStatus(godown.id, SyncStatus.SYNCED)
      count++
    }
    for (acc in dao.getDirtyBankAccounts(userId)) {
      pushBankAccount(userId, acc)
      dao.markBankAccountSyncStatus(acc.id, SyncStatus.SYNCED)
      count++
    }
    for (party in dao.getDirtyParties(userId)) {
      pushParty(userId, party)
      dao.markPartySyncStatus(party.id, SyncStatus.SYNCED)
      count++
    }
    for (item in dao.getDirtyItems(userId)) {
      pushItem(userId, item)
      dao.markItemSyncStatus(item.id, SyncStatus.SYNCED)
      count++
    }
    for (inv in dao.getDirtyInvoices(userId)) {
      pushInvoice(userId, inv)
      dao.markInvoiceSyncStatus(inv.invoice.id, SyncStatus.SYNCED)
      count++
    }
    for (pay in dao.getDirtyPayments(userId)) {
      pushPayment(userId, pay)
      dao.markPaymentSyncStatus(pay.id, SyncStatus.SYNCED)
      count++
    }
    for (exp in dao.getDirtyExpenses(userId)) {
      pushExpense(userId, exp)
      dao.markExpenseSyncStatus(exp.id, SyncStatus.SYNCED)
      count++
    }
    for (txn in dao.getDirtyCashBankTxns(userId)) {
      pushCashBankTxn(userId, txn)
      dao.markCashBankTxnSyncStatus(txn.id, SyncStatus.SYNCED)
      count++
    }
    for (mov in dao.getDirtyStockMovements(userId)) {
      pushStockMovement(userId, mov)
      dao.markStockMovementSyncStatus(mov.id, SyncStatus.SYNCED)
      count++
    }

    val activeBizId = dirtyBusinesses.firstOrNull()?.id
    if (userRef.path.isNotBlank()) {
      ensureUserProfile(userId, activeBizId)
    }
    return count
  }

  private suspend fun pushBusiness(userId: String, biz: BusinessEntity) {
    val ref = db.collection("users").document(userId).collection("businesses").document(biz.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "legalName" to biz.legalName.take(120),
        "tradeName" to nonEmptyOrNull(biz.tradeName)?.take(120),
        "phone" to nonEmptyOrNull(biz.phone)?.take(20),
        "email" to nonEmptyOrNull(biz.email)?.take(120),
        "gstin" to nonEmptyOrNull(biz.gstin)?.take(15),
        "gstRegistered" to biz.gstRegistered,
        "stateCode" to biz.stateCode.take(2),
        "stateName" to biz.stateName.take(60),
        "address" to nonEmptyOrNull(biz.address)?.take(300),
        "invoicePrefix" to biz.invoicePrefix.ifBlank { "LB-" }.take(16),
        "nextInvoiceNumber" to biz.nextInvoiceNumber.coerceAtLeast(1L),
        "upiId" to nonEmptyOrNull(biz.upiId)?.take(100),
        "termsAndConditions" to nonEmptyOrNull(biz.termsAndConditions)?.take(500),
        "fyStartMonth" to biz.fyStartMonth.coerceIn(1, 12),
        "gstRegType" to biz.gstRegType.take(20),
        "isGodownEnabled" to biz.isGodownEnabled,
        "selectedThemeId" to biz.selectedThemeId.take(30),
        "themeColorHex" to biz.themeColorHex.take(16),
        "loyaltyEnabled" to biz.loyaltyEnabled,
        "loyaltyPointsPer100Rs" to biz.loyaltyPointsPer100Rs.coerceAtLeast(0),
        "deleted" to (biz.deleted || biz.syncStatus == SyncStatus.PENDING_DELETE),
        "clientUpdatedAtMs" to biz.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushParty(userId: String, party: PartyEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(party.businessId)
        .collection("parties").document(party.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "name" to party.name.take(120),
        "partyType" to party.partyType,
        "phone" to nonEmptyOrNull(party.phone)?.take(20),
        "email" to nonEmptyOrNull(party.email)?.take(120),
        "gstin" to nonEmptyOrNull(party.gstin)?.take(15),
        "stateCode" to party.stateCode.take(2),
        "stateName" to party.stateName.take(60),
        "billingAddress" to nonEmptyOrNull(party.billingAddress)?.take(300),
        "openingBalancePaise" to party.openingBalancePaise,
        "creditLimitPaise" to party.creditLimitPaise.coerceAtLeast(0L),
        "pan" to nonEmptyOrNull(party.pan)?.take(10),
        "creditPeriodDays" to party.creditPeriodDays.coerceAtLeast(0),
        "categoryId" to nonEmptyOrNull(party.categoryId)?.take(128),
        "shippingAddress" to nonEmptyOrNull(party.shippingAddress)?.take(300),
        "loyaltyPoints" to party.loyaltyPoints.coerceAtLeast(0L),
        "dobMs" to party.dobMs?.coerceAtLeast(0L),
        "notes" to nonEmptyOrNull(party.notes)?.take(500),
        "deleted" to (party.deleted || party.syncStatus == SyncStatus.PENDING_DELETE),
        "clientUpdatedAtMs" to party.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to party.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushItem(userId: String, item: ItemEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(item.businessId)
        .collection("items").document(item.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "name" to item.name.take(120),
        "itemType" to item.itemType,
        "sku" to nonEmptyOrNull(item.sku)?.take(40),
        "hsnSac" to nonEmptyOrNull(item.hsnSac)?.take(12),
        "unit" to item.unit.ifBlank { "PCS" }.take(20),
        "salePricePaise" to item.salePricePaise.coerceAtLeast(0L),
        "purchasePricePaise" to item.purchasePricePaise.coerceAtLeast(0L),
        "taxRateBps" to item.taxRateBps.coerceIn(0, 4000),
        "taxInclusive" to item.taxInclusive,
        "stockQtyMilli" to item.stockQtyMilli,
        "lowStockAlertMilli" to item.lowStockAlertMilli.coerceAtLeast(0L),
        "categoryId" to nonEmptyOrNull(item.categoryId)?.take(128),
        "mrpPaise" to item.mrpPaise.coerceAtLeast(0L),
        "wholesalePricePaise" to item.wholesalePricePaise.coerceAtLeast(0L),
        "wholesaleMinQtyMilli" to item.wholesaleMinQtyMilli.coerceAtLeast(0L),
        "cessRateBps" to item.cessRateBps.coerceIn(0, 10000),
        "barcodeValue" to nonEmptyOrNull(item.barcodeValue)?.take(64),
        "altUnit" to nonEmptyOrNull(item.altUnit)?.take(20),
        "altUnitConversionMilli" to item.altUnitConversionMilli.coerceAtLeast(0L),
        "batchNo" to nonEmptyOrNull(item.batchNo)?.take(64),
        "expiryMs" to item.expiryMs?.coerceAtLeast(0L),
        "serialTracking" to item.serialTracking,
        "deleted" to (item.deleted || item.syncStatus == SyncStatus.PENDING_DELETE),
        "clientUpdatedAtMs" to item.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to item.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushInvoice(userId: String, withLines: InvoiceWithLines) {
    val inv = withLines.invoice
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(inv.businessId)
        .collection("invoices").document(inv.id)
    val snap = ref.get().await()
    if (!snap.exists()) {
      val lineMaps =
        withLines.lines.take(100).map { line ->
          mapOf(
            "itemId" to line.itemId,
            "name" to line.name,
            "hsnSac" to line.hsnSac,
            "unit" to line.unit,
            "qtyMilli" to line.qtyMilli,
            "ratePaise" to line.ratePaise,
            "discountPaise" to line.discountPaise,
            "taxRateBps" to line.taxRateBps,
            "taxablePaise" to line.taxablePaise,
            "cgstPaise" to line.cgstPaise,
            "sgstPaise" to line.sgstPaise,
            "igstPaise" to line.igstPaise,
            "totalPaise" to line.totalPaise,
            "cessPaise" to line.cessPaise,
            "freeQtyMilli" to line.freeQtyMilli,
            "batchNo" to line.batchNo,
            "serialNumbersJson" to line.serialNumbersJson,
            "godownId" to line.godownId,
          )
        }
      val payload =
        mapOf(
          "userId" to userId,
          "businessId" to inv.businessId,
          "partyId" to inv.partyId,
          "partyName" to inv.partyName.take(120),
          "partyGstin" to nonEmptyOrNull(inv.partyGstin)?.take(15),
          "partyStateCode" to inv.partyStateCode.take(2),
          "invoiceNumber" to inv.invoiceNumber.take(32),
          "invoiceSeq" to inv.invoiceSeq.coerceAtLeast(1L),
          "invoiceDateMs" to inv.invoiceDateMs,
          "dueDateMs" to inv.dueDateMs,
          "supplyType" to inv.supplyType,
          "gstInvoice" to inv.gstInvoice,
          "subtotalPaise" to inv.subtotalPaise,
          "discountPaise" to inv.discountPaise,
          "additionalChargesPaise" to inv.additionalChargesPaise,
          "cgstPaise" to inv.cgstPaise,
          "sgstPaise" to inv.sgstPaise,
          "igstPaise" to inv.igstPaise,
          "roundOffPaise" to inv.roundOffPaise.coerceIn(-100L, 100L),
          "grandTotalPaise" to inv.grandTotalPaise,
          "paidPaise" to inv.paidPaise.coerceIn(0L, inv.grandTotalPaise),
          "status" to inv.status,
          "notes" to nonEmptyOrNull(inv.notes)?.take(500),
          "lineItems" to lineMaps,
          "voucherType" to inv.voucherType,
          "sourceVoucherId" to nonEmptyOrNull(inv.sourceVoucherId)?.take(128),
          "tdsPaise" to inv.tdsPaise.coerceAtLeast(0L),
          "tcsPaise" to inv.tcsPaise.coerceAtLeast(0L),
          "taxSourceName" to nonEmptyOrNull(inv.taxSourceName)?.take(64),
          "cessPaise" to inv.cessPaise.coerceAtLeast(0L),
          "currencyCode" to inv.currencyCode.take(8),
          "exchangeRateMicros" to inv.exchangeRateMicros.coerceAtLeast(1L),
          "godownId" to nonEmptyOrNull(inv.godownId)?.take(128),
          "deletedAtMs" to inv.deletedAtMs?.coerceAtLeast(0L),
          "deleted" to (inv.deleted || inv.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to inv.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      val remoteStatus = snap.getString("status")
      if (remoteStatus == "CANCELLED" && !inv.deleted && inv.status != "CANCELLED") {
        // Recover from recycle bin is handled locally; if already cancelled remotely and not recovering, skip unless deleted changed
      }
      val update =
        mapOf(
          "paidPaise" to inv.paidPaise.coerceIn(0L, inv.grandTotalPaise),
          "status" to inv.status,
          "notes" to nonEmptyOrNull(inv.notes)?.take(500),
          "deletedAtMs" to inv.deletedAtMs?.coerceAtLeast(0L),
          "deleted" to (inv.deleted || inv.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to inv.clientUpdatedAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.update(update).await()
    }
  }

  private suspend fun pushPayment(userId: String, pay: PaymentEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(pay.businessId)
        .collection("payments").document(pay.id)
    val snap = ref.get().await()
    if (!snap.exists()) {
      val payload =
        mapOf(
          "userId" to userId,
          "businessId" to pay.businessId,
          "partyId" to pay.partyId,
          "partyName" to pay.partyName.take(120),
          "invoiceId" to nonEmptyOrNull(pay.invoiceId)?.take(128),
          "direction" to pay.direction,
          "paymentMode" to pay.paymentMode,
          "amountPaise" to pay.amountPaise.coerceAtLeast(1L),
          "paymentDateMs" to pay.paymentDateMs,
          "referenceNo" to nonEmptyOrNull(pay.referenceNo)?.take(64),
          "notes" to nonEmptyOrNull(pay.notes)?.take(300),
          "tdsPaise" to pay.tdsPaise.coerceAtLeast(0L),
          "accountId" to nonEmptyOrNull(pay.accountId)?.take(128),
          "allocationsJson" to nonEmptyOrNull(pay.allocationsJson)?.take(4000),
          "deleted" to (pay.deleted || pay.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to pay.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      val update =
        mapOf(
          "paymentMode" to pay.paymentMode,
          "referenceNo" to nonEmptyOrNull(pay.referenceNo)?.take(64),
          "notes" to nonEmptyOrNull(pay.notes)?.take(300),
          "deleted" to (pay.deleted || pay.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to pay.clientUpdatedAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.update(update).await()
    }
  }

  private suspend fun pushCategory(userId: String, cat: CategoryEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(cat.businessId)
        .collection("categories").document(cat.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "name" to cat.name.take(80),
        "categoryType" to cat.categoryType,
        "deleted" to (cat.deleted || cat.syncStatus == SyncStatus.PENDING_DELETE),
        "clientUpdatedAtMs" to cat.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to cat.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushGodown(userId: String, g: GodownEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(g.businessId)
        .collection("godowns").document(g.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "name" to g.name.take(100),
        "address" to nonEmptyOrNull(g.address)?.take(300),
        "isDefault" to g.isDefault,
        "deleted" to (g.deleted || g.syncStatus == SyncStatus.PENDING_DELETE),
        "clientUpdatedAtMs" to g.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to g.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushBankAccount(userId: String, acc: BankAccountEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(acc.businessId)
        .collection("bankAccounts").document(acc.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "accountType" to acc.accountType,
        "aliasName" to acc.aliasName.take(80),
        "accountNoMasked" to nonEmptyOrNull(acc.accountNoMasked)?.take(32),
        "ifsc" to nonEmptyOrNull(acc.ifsc)?.take(16),
        "bankName" to nonEmptyOrNull(acc.bankName)?.take(120),
        "branchName" to nonEmptyOrNull(acc.branchName)?.take(120),
        "upiId" to nonEmptyOrNull(acc.upiId)?.take(100),
        "openingBalancePaise" to acc.openingBalancePaise,
        "currentBalancePaise" to acc.currentBalancePaise,
        "isDefault" to acc.isDefault,
        "deleted" to (acc.deleted || acc.syncStatus == SyncStatus.PENDING_DELETE),
        "clientUpdatedAtMs" to acc.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to acc.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushCashBankTxn(userId: String, txn: CashBankTxnEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(txn.businessId)
        .collection("cashBankTxns").document(txn.id)
    val snap = ref.get().await()
    if (!snap.exists()) {
      val payload =
        mapOf(
          "userId" to userId,
          "businessId" to txn.businessId,
          "accountId" to txn.accountId,
          "counterAccountId" to nonEmptyOrNull(txn.counterAccountId)?.take(128),
          "txnType" to txn.txnType,
          "amountPaise" to txn.amountPaise.coerceAtLeast(1L),
          "voucherId" to nonEmptyOrNull(txn.voucherId)?.take(128),
          "notes" to nonEmptyOrNull(txn.notes)?.take(300),
          "txnDateMs" to txn.txnDateMs,
          "deleted" to (txn.deleted || txn.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to txn.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      ref.update(
        mapOf(
          "notes" to nonEmptyOrNull(txn.notes)?.take(300),
          "deleted" to (txn.deleted || txn.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to txn.clientUpdatedAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ).await()
    }
  }

  private suspend fun pushExpense(userId: String, exp: ExpenseEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(exp.businessId)
        .collection("expenses").document(exp.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "expenseNumber" to exp.expenseNumber.take(32),
        "categoryId" to nonEmptyOrNull(exp.categoryId)?.take(128),
        "categoryName" to exp.categoryName.take(80),
        "partyId" to nonEmptyOrNull(exp.partyId)?.take(128),
        "partyName" to nonEmptyOrNull(exp.partyName)?.take(120),
        "paymentMode" to exp.paymentMode,
        "accountId" to nonEmptyOrNull(exp.accountId)?.take(128),
        "amountPaise" to exp.amountPaise.coerceAtLeast(1L),
        "gstPaise" to exp.gstPaise.coerceAtLeast(0L),
        "gstRateBps" to exp.gstRateBps.coerceIn(0, 2800),
        "notes" to nonEmptyOrNull(exp.notes)?.take(500),
        "expenseDateMs" to exp.expenseDateMs,
        "deleted" to (exp.deleted || exp.syncStatus == SyncStatus.PENDING_DELETE),
        "clientUpdatedAtMs" to exp.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to exp.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushStockMovement(userId: String, mov: StockMovementEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(mov.businessId)
        .collection("stockMovements").document(mov.id)
    val snap = ref.get().await()
    if (!snap.exists()) {
      val payload =
        mapOf(
          "userId" to userId,
          "businessId" to mov.businessId,
          "itemId" to mov.itemId,
          "godownId" to nonEmptyOrNull(mov.godownId)?.take(128),
          "destGodownId" to nonEmptyOrNull(mov.destGodownId)?.take(128),
          "voucherId" to nonEmptyOrNull(mov.voucherId)?.take(128),
          "movementType" to mov.movementType,
          "qtyDeltaMilli" to mov.qtyDeltaMilli,
          "unitCostPaise" to mov.unitCostPaise.coerceAtLeast(0L),
          "remarks" to nonEmptyOrNull(mov.remarks)?.take(300),
          "occurredAtMs" to mov.occurredAtMs,
          "deleted" to (mov.deleted || mov.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to mov.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    }
  }

  private suspend fun pullFromCloud(userId: String): Int {
    var pulled = 0
    val bizSnap =
      db.collection("users").document(userId).collection("businesses").get().await()

    for (bizDoc in bizSnap.documents) {
      val remoteBiz = docToBusiness(bizDoc, userId) ?: continue
      val localBiz = dao.getBusinessById(remoteBiz.id)
      if (localBiz == null || (localBiz.syncStatus == SyncStatus.SYNCED && remoteBiz.clientUpdatedAtMs > localBiz.clientUpdatedAtMs)) {
        dao.upsertBusiness(remoteBiz)
        pulled++
      }

      val bizRef = bizDoc.reference

      for (doc in bizRef.collection("categories").get().await().documents) {
        val remote = docToCategory(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getCategoryById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertCategory(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("godowns").get().await().documents) {
        val remote = docToGodown(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getGodownById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertGodown(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("bankAccounts").get().await().documents) {
        val remote = docToBankAccount(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getBankAccountById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertBankAccount(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("parties").get().await().documents) {
        val remote = docToParty(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getPartyById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertParty(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("items").get().await().documents) {
        val remote = docToItem(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getItemById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertItem(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("invoices").get().await().documents) {
        val remote = docToInvoice(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getInvoiceWithLines(remote.invoice.id)?.invoice
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.invoice.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertRemoteInvoice(remote.invoice, remote.lines)
          pulled++
        }
      }

      for (doc in bizRef.collection("payments").get().await().documents) {
        val remote = docToPayment(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getPaymentById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertPayment(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("expenses").get().await().documents) {
        val remote = docToExpense(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getExpenseById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertExpense(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("cashBankTxns").get().await().documents) {
        val remote = docToCashBankTxn(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getCashBankTxnById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertCashBankTxn(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("stockMovements").get().await().documents) {
        val remote = docToStockMovement(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getStockMovementById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertStockMovement(remote)
          pulled++
        }
      }
    }
    return pulled
  }

  private fun docToBusiness(doc: DocumentSnapshot, userId: String): BusinessEntity? {
    val legalName = doc.getString("legalName") ?: return null
    return BusinessEntity(
      id = doc.id,
      userId = userId,
      legalName = legalName,
      tradeName = doc.getString("tradeName") ?: "",
      phone = doc.getString("phone") ?: "",
      email = doc.getString("email") ?: "",
      gstin = doc.getString("gstin") ?: "",
      gstRegistered = doc.getBoolean("gstRegistered") ?: false,
      stateCode = doc.getString("stateCode") ?: "27",
      stateName = doc.getString("stateName") ?: "Maharashtra",
      address = doc.getString("address") ?: "",
      invoicePrefix = doc.getString("invoicePrefix") ?: "LB-",
      nextInvoiceNumber = doc.getLong("nextInvoiceNumber") ?: 1L,
      upiId = doc.getString("upiId") ?: "",
      termsAndConditions = doc.getString("termsAndConditions") ?: "",
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
      fyStartMonth = (doc.getLong("fyStartMonth") ?: 4L).toInt(),
      gstRegType = doc.getString("gstRegType") ?: "REGULAR",
      isGodownEnabled = doc.getBoolean("isGodownEnabled") ?: false,
      selectedThemeId = doc.getString("selectedThemeId") ?: "MODERN",
      themeColorHex = doc.getString("themeColorHex") ?: "#1E3A5F",
      loyaltyEnabled = doc.getBoolean("loyaltyEnabled") ?: false,
      loyaltyPointsPer100Rs = (doc.getLong("loyaltyPointsPer100Rs") ?: 1L).toInt(),
    )
  }

  private fun docToParty(doc: DocumentSnapshot, userId: String, businessId: String): PartyEntity? {
    val name = doc.getString("name") ?: return null
    return PartyEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      name = name,
      partyType = doc.getString("partyType") ?: "CUSTOMER",
      phone = doc.getString("phone") ?: "",
      email = doc.getString("email") ?: "",
      gstin = doc.getString("gstin") ?: "",
      stateCode = doc.getString("stateCode") ?: "27",
      stateName = doc.getString("stateName") ?: "Maharashtra",
      billingAddress = doc.getString("billingAddress") ?: "",
      openingBalancePaise = doc.getLong("openingBalancePaise") ?: 0L,
      creditLimitPaise = doc.getLong("creditLimitPaise") ?: 0L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
      pan = doc.getString("pan") ?: "",
      creditPeriodDays = (doc.getLong("creditPeriodDays") ?: 15L).toInt(),
      categoryId = doc.getString("categoryId") ?: "",
      shippingAddress = doc.getString("shippingAddress") ?: "",
      loyaltyPoints = doc.getLong("loyaltyPoints") ?: 0L,
      dobMs = doc.getLong("dobMs"),
      notes = doc.getString("notes") ?: "",
    )
  }

  private fun docToItem(doc: DocumentSnapshot, userId: String, businessId: String): ItemEntity? {
    val name = doc.getString("name") ?: return null
    return ItemEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      name = name,
      itemType = doc.getString("itemType") ?: "PRODUCT",
      sku = doc.getString("sku") ?: "",
      hsnSac = doc.getString("hsnSac") ?: "",
      unit = doc.getString("unit") ?: "PCS",
      salePricePaise = doc.getLong("salePricePaise") ?: 0L,
      purchasePricePaise = doc.getLong("purchasePricePaise") ?: 0L,
      taxRateBps = (doc.getLong("taxRateBps") ?: 0L).toInt(),
      taxInclusive = doc.getBoolean("taxInclusive") ?: false,
      stockQtyMilli = doc.getLong("stockQtyMilli") ?: 0L,
      lowStockAlertMilli = doc.getLong("lowStockAlertMilli") ?: 5000L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
      categoryId = doc.getString("categoryId") ?: "",
      mrpPaise = doc.getLong("mrpPaise") ?: 0L,
      wholesalePricePaise = doc.getLong("wholesalePricePaise") ?: 0L,
      wholesaleMinQtyMilli = doc.getLong("wholesaleMinQtyMilli") ?: 0L,
      cessRateBps = (doc.getLong("cessRateBps") ?: 0L).toInt(),
      barcodeValue = doc.getString("barcodeValue") ?: "",
      altUnit = doc.getString("altUnit") ?: "",
      altUnitConversionMilli = doc.getLong("altUnitConversionMilli") ?: 1000L,
      batchNo = doc.getString("batchNo") ?: "",
      expiryMs = doc.getLong("expiryMs"),
      serialTracking = doc.getBoolean("serialTracking") ?: false,
    )
  }

  private fun docToInvoice(doc: DocumentSnapshot, userId: String, businessId: String): InvoiceWithLines? {
    val partyId = doc.getString("partyId") ?: return null
    val partyName = doc.getString("partyName") ?: return null
    val invoiceNumber = doc.getString("invoiceNumber") ?: return null
    val invoice =
      InvoiceEntity(
        id = doc.id,
        userId = userId,
        businessId = businessId,
        partyId = partyId,
        partyName = partyName,
        partyGstin = doc.getString("partyGstin") ?: "",
        partyStateCode = doc.getString("partyStateCode") ?: "27",
        invoiceNumber = invoiceNumber,
        invoiceSeq = doc.getLong("invoiceSeq") ?: 1L,
        invoiceDateMs = doc.getLong("invoiceDateMs") ?: 0L,
        dueDateMs = doc.getLong("dueDateMs"),
        supplyType = doc.getString("supplyType") ?: "INTRA_STATE",
        gstInvoice = doc.getBoolean("gstInvoice") ?: true,
        subtotalPaise = doc.getLong("subtotalPaise") ?: 0L,
        discountPaise = doc.getLong("discountPaise") ?: 0L,
        additionalChargesPaise = doc.getLong("additionalChargesPaise") ?: 0L,
        cgstPaise = doc.getLong("cgstPaise") ?: 0L,
        sgstPaise = doc.getLong("sgstPaise") ?: 0L,
        igstPaise = doc.getLong("igstPaise") ?: 0L,
        roundOffPaise = doc.getLong("roundOffPaise") ?: 0L,
        grandTotalPaise = doc.getLong("grandTotalPaise") ?: 0L,
        paidPaise = doc.getLong("paidPaise") ?: 0L,
        status = doc.getString("status") ?: "UNPAID",
        notes = doc.getString("notes") ?: "",
        deleted = doc.getBoolean("deleted") ?: false,
        syncStatus = SyncStatus.SYNCED,
        clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
        voucherType = doc.getString("voucherType") ?: "SALES_INVOICE",
        sourceVoucherId = doc.getString("sourceVoucherId") ?: "",
        tdsPaise = doc.getLong("tdsPaise") ?: 0L,
        tcsPaise = doc.getLong("tcsPaise") ?: 0L,
        taxSourceName = doc.getString("taxSourceName") ?: "",
        cessPaise = doc.getLong("cessPaise") ?: 0L,
        currencyCode = doc.getString("currencyCode") ?: "INR",
        exchangeRateMicros = doc.getLong("exchangeRateMicros") ?: 1_000_000L,
        godownId = doc.getString("godownId") ?: "",
        deletedAtMs = doc.getLong("deletedAtMs"),
      )

    @Suppress("UNCHECKED_CAST")
    val rawLines = (doc.get("lineItems") as? List<Map<String, Any?>>).orEmpty()
    val lines =
      rawLines.map { m ->
        InvoiceLineEntity(
          id = UUID.randomUUID().toString(),
          invoiceId = doc.id,
          itemId = m["itemId"] as? String ?: "",
          name = m["name"] as? String ?: "",
          hsnSac = m["hsnSac"] as? String ?: "",
          unit = m["unit"] as? String ?: "PCS",
          qtyMilli = (m["qtyMilli"] as? Number)?.toLong() ?: 1000L,
          ratePaise = (m["ratePaise"] as? Number)?.toLong() ?: 0L,
          discountPaise = (m["discountPaise"] as? Number)?.toLong() ?: 0L,
          taxRateBps = (m["taxRateBps"] as? Number)?.toInt() ?: 0,
          taxablePaise = (m["taxablePaise"] as? Number)?.toLong() ?: 0L,
          cgstPaise = (m["cgstPaise"] as? Number)?.toLong() ?: 0L,
          sgstPaise = (m["sgstPaise"] as? Number)?.toLong() ?: 0L,
          igstPaise = (m["igstPaise"] as? Number)?.toLong() ?: 0L,
          totalPaise = (m["totalPaise"] as? Number)?.toLong() ?: 0L,
          cessPaise = (m["cessPaise"] as? Number)?.toLong() ?: 0L,
          freeQtyMilli = (m["freeQtyMilli"] as? Number)?.toLong() ?: 0L,
          batchNo = m["batchNo"] as? String ?: "",
          serialNumbersJson = m["serialNumbersJson"] as? String ?: "",
          godownId = m["godownId"] as? String ?: "",
        )
      }
    return InvoiceWithLines(invoice, lines)
  }

  private fun docToPayment(doc: DocumentSnapshot, userId: String, businessId: String): PaymentEntity? {
    val partyId = doc.getString("partyId") ?: return null
    val partyName = doc.getString("partyName") ?: return null
    return PaymentEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      partyId = partyId,
      partyName = partyName,
      invoiceId = doc.getString("invoiceId"),
      direction = doc.getString("direction") ?: "IN",
      paymentMode = doc.getString("paymentMode") ?: "CASH",
      amountPaise = doc.getLong("amountPaise") ?: 0L,
      paymentDateMs = doc.getLong("paymentDateMs") ?: 0L,
      referenceNo = doc.getString("referenceNo") ?: "",
      notes = doc.getString("notes") ?: "",
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
      tdsPaise = doc.getLong("tdsPaise") ?: 0L,
      accountId = doc.getString("accountId") ?: "",
      allocationsJson = doc.getString("allocationsJson") ?: "",
    )
  }

  private fun docToCategory(doc: DocumentSnapshot, userId: String, businessId: String): CategoryEntity? {
    val name = doc.getString("name") ?: return null
    return CategoryEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      name = name,
      categoryType = doc.getString("categoryType") ?: "ITEM",
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToGodown(doc: DocumentSnapshot, userId: String, businessId: String): GodownEntity? {
    val name = doc.getString("name") ?: return null
    return GodownEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      name = name,
      address = doc.getString("address") ?: "",
      isDefault = doc.getBoolean("isDefault") ?: false,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToBankAccount(doc: DocumentSnapshot, userId: String, businessId: String): BankAccountEntity? {
    val alias = doc.getString("aliasName") ?: return null
    return BankAccountEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      accountType = doc.getString("accountType") ?: "CASH",
      aliasName = alias,
      accountNoMasked = doc.getString("accountNoMasked") ?: "",
      ifsc = doc.getString("ifsc") ?: "",
      bankName = doc.getString("bankName") ?: "",
      branchName = doc.getString("branchName") ?: "",
      upiId = doc.getString("upiId") ?: "",
      openingBalancePaise = doc.getLong("openingBalancePaise") ?: 0L,
      currentBalancePaise = doc.getLong("currentBalancePaise") ?: 0L,
      isDefault = doc.getBoolean("isDefault") ?: false,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToCashBankTxn(doc: DocumentSnapshot, userId: String, businessId: String): CashBankTxnEntity? {
    val accountId = doc.getString("accountId") ?: return null
    return CashBankTxnEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      accountId = accountId,
      counterAccountId = doc.getString("counterAccountId") ?: "",
      txnType = doc.getString("txnType") ?: "ADD",
      amountPaise = doc.getLong("amountPaise") ?: 0L,
      voucherId = doc.getString("voucherId") ?: "",
      notes = doc.getString("notes") ?: "",
      txnDateMs = doc.getLong("txnDateMs") ?: 0L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToExpense(doc: DocumentSnapshot, userId: String, businessId: String): ExpenseEntity? {
    val number = doc.getString("expenseNumber") ?: return null
    return ExpenseEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      expenseNumber = number,
      categoryId = doc.getString("categoryId") ?: "",
      categoryName = doc.getString("categoryName") ?: "General",
      partyId = doc.getString("partyId") ?: "",
      partyName = doc.getString("partyName") ?: "",
      paymentMode = doc.getString("paymentMode") ?: "CASH",
      accountId = doc.getString("accountId") ?: "",
      amountPaise = doc.getLong("amountPaise") ?: 0L,
      gstPaise = doc.getLong("gstPaise") ?: 0L,
      gstRateBps = (doc.getLong("gstRateBps") ?: 0L).toInt(),
      notes = doc.getString("notes") ?: "",
      expenseDateMs = doc.getLong("expenseDateMs") ?: 0L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToStockMovement(doc: DocumentSnapshot, userId: String, businessId: String): StockMovementEntity? {
    val itemId = doc.getString("itemId") ?: return null
    return StockMovementEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      itemId = itemId,
      godownId = doc.getString("godownId") ?: "",
      destGodownId = doc.getString("destGodownId") ?: "",
      voucherId = doc.getString("voucherId") ?: "",
      movementType = doc.getString("movementType") ?: "ADJUST_IN",
      qtyDeltaMilli = doc.getLong("qtyDeltaMilli") ?: 0L,
      unitCostPaise = doc.getLong("unitCostPaise") ?: 0L,
      remarks = doc.getString("remarks") ?: "",
      occurredAtMs = doc.getLong("occurredAtMs") ?: 0L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }
}
