package com.example.data.remote

import com.example.data.local.BusinessEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.InvoiceWithLines
import com.example.data.local.ItemEntity
import com.example.data.local.LekhaDao
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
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

    // 1. Push businesses first so parent existence checks pass for child documents
    val dirtyBusinesses = dao.getDirtyBusinesses(userId)
    for (biz in dirtyBusinesses) {
      pushBusiness(userId, biz)
      dao.markBusinessSyncStatus(biz.id, SyncStatus.SYNCED)
      count++
    }

    // 2. Push parties
    for (party in dao.getDirtyParties(userId)) {
      pushParty(userId, party)
      dao.markPartySyncStatus(party.id, SyncStatus.SYNCED)
      count++
    }

    // 3. Push items
    for (item in dao.getDirtyItems(userId)) {
      pushItem(userId, item)
      dao.markItemSyncStatus(item.id, SyncStatus.SYNCED)
      count++
    }

    // 4. Push invoices
    for (inv in dao.getDirtyInvoices(userId)) {
      pushInvoice(userId, inv)
      dao.markInvoiceSyncStatus(inv.invoice.id, SyncStatus.SYNCED)
      count++
    }

    // 5. Push payments
    for (pay in dao.getDirtyPayments(userId)) {
      pushPayment(userId, pay)
      dao.markPaymentSyncStatus(pay.id, SyncStatus.SYNCED)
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
    if (!snap.exists()) {
      val payload =
        mapOf(
          "userId" to userId,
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
          "deleted" to (biz.deleted || biz.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to biz.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      val update =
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
          "deleted" to (biz.deleted || biz.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to biz.clientUpdatedAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.update(update).await()
    }
  }

  private suspend fun pushParty(userId: String, party: PartyEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(party.businessId)
        .collection("parties").document(party.id)
    val snap = ref.get().await()
    if (!snap.exists()) {
      val payload =
        mapOf(
          "userId" to userId,
          "businessId" to party.businessId,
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
          "deleted" to (party.deleted || party.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to party.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      val update =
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
          "deleted" to (party.deleted || party.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to party.clientUpdatedAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.update(update).await()
    }
  }

  private suspend fun pushItem(userId: String, item: ItemEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(item.businessId)
        .collection("items").document(item.id)
    val snap = ref.get().await()
    if (!snap.exists()) {
      val payload =
        mapOf(
          "userId" to userId,
          "businessId" to item.businessId,
          "name" to item.name.take(120),
          "itemType" to item.itemType,
          "sku" to nonEmptyOrNull(item.sku)?.take(40),
          "hsnSac" to nonEmptyOrNull(item.hsnSac)?.take(12),
          "unit" to item.unit.ifBlank { "PCS" }.take(20),
          "salePricePaise" to item.salePricePaise.coerceAtLeast(0L),
          "purchasePricePaise" to item.purchasePricePaise.coerceAtLeast(0L),
          "taxRateBps" to item.taxRateBps.coerceIn(0, 2800),
          "taxInclusive" to item.taxInclusive,
          "stockQtyMilli" to item.stockQtyMilli,
          "lowStockAlertMilli" to item.lowStockAlertMilli.coerceAtLeast(0L),
          "deleted" to (item.deleted || item.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to item.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      val update =
        mapOf(
          "name" to item.name.take(120),
          "itemType" to item.itemType,
          "sku" to nonEmptyOrNull(item.sku)?.take(40),
          "hsnSac" to nonEmptyOrNull(item.hsnSac)?.take(12),
          "unit" to item.unit.ifBlank { "PCS" }.take(20),
          "salePricePaise" to item.salePricePaise.coerceAtLeast(0L),
          "purchasePricePaise" to item.purchasePricePaise.coerceAtLeast(0L),
          "taxRateBps" to item.taxRateBps.coerceIn(0, 2800),
          "taxInclusive" to item.taxInclusive,
          "stockQtyMilli" to item.stockQtyMilli,
          "lowStockAlertMilli" to item.lowStockAlertMilli.coerceAtLeast(0L),
          "deleted" to (item.deleted || item.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to item.clientUpdatedAtMs,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.update(update).await()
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
          "deleted" to (inv.deleted || inv.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to inv.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      val remoteStatus = snap.getString("status")
      if (remoteStatus == "CANCELLED") return
      val update =
        mapOf(
          "paidPaise" to inv.paidPaise.coerceIn(0L, inv.grandTotalPaise),
          "status" to inv.status,
          "notes" to nonEmptyOrNull(inv.notes)?.take(500),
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

      val partySnap = bizRef.collection("parties").get().await()
      for (doc in partySnap.documents) {
        val remote = docToParty(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getPartyById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertParty(remote)
          pulled++
        }
      }

      val itemSnap = bizRef.collection("items").get().await()
      for (doc in itemSnap.documents) {
        val remote = docToItem(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getItemById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertItem(remote)
          pulled++
        }
      }

      val invSnap = bizRef.collection("invoices").get().await()
      for (doc in invSnap.documents) {
        val remote = docToInvoice(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getInvoiceWithLines(remote.invoice.id)?.invoice
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.invoice.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertRemoteInvoice(remote.invoice, remote.lines)
          pulled++
        }
      }

      val paySnap = bizRef.collection("payments").get().await()
      for (doc in paySnap.documents) {
        val remote = docToPayment(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getPaymentById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertPayment(remote)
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
    )
  }

  private fun docToInvoice(
    doc: DocumentSnapshot,
    userId: String,
    businessId: String,
  ): InvoiceWithLines? {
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
        )
      }
    return InvoiceWithLines(invoice, lines)
  }

  private fun docToPayment(
    doc: DocumentSnapshot,
    userId: String,
    businessId: String,
  ): PaymentEntity? {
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
    )
  }
}
