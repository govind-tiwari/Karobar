package com.example.data.remote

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
import com.example.data.local.JoinedBusinessEntity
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
import com.example.domain.StaffRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class SyncSummary(
  val pushedCount: Int,
  val pulledCount: Int,
  val syncedAtMs: Long,
  val conflictCount: Int = 0,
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

  private fun snapshotToEntitlement(snap: DocumentSnapshot): com.example.domain.EntitlementState =
    com.example.domain.EntitlementState(
      planTier = com.example.domain.PlanTier.fromCode(snap.getString("planTier")),
      billingCycle = com.example.domain.BillingCycle.fromId(snap.getString("billingCycle")),
      expiresAtMs = snap.getLong("expiresAtMs") ?: 0L,
      trialUsed = snap.getBoolean("trialUsed") ?: false,
      trialEndsAtMs = snap.getLong("trialEndsAtMs") ?: 0L,
      founderUsed = snap.getBoolean("founderUsed") ?: false,
      referralBonusDays = (snap.getLong("referralBonusDays") ?: 0L).toInt(),
      referralCount = (snap.getLong("referralCount") ?: 0L).toInt(),
      lastPaymentUtr = snap.getString("lastPaymentUtr").orEmpty(),
      billingEnforcementEnabled = snap.getBoolean("billingEnforcementEnabled")
        ?: com.example.domain.KarobarBillingConfig.DEFAULT_ENFORCEMENT_ENABLED,
    )

  /**
   * Reads the server/admin-managed subscription entitlement document at `entitlements/{userId}`.
   * This document is strictly read-only to clients in `firestore.rules`.
   */
  suspend fun fetchEntitlement(userId: String): Result<com.example.domain.EntitlementState?> {
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Authenticated user mismatch." }
      val snap = db.collection("entitlements").document(userId).get().await()
      if (!snap.exists()) return Result.success(null)
      Result.success(snapshotToEntitlement(snap))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  /**
   * Real-time listener on `entitlements/{userId}` so Cashfree webhook updates unlock plans immediately.
   */
  fun observeEntitlement(userId: String): Flow<com.example.domain.EntitlementState?> = callbackFlow {
    val authUid = runCatching { requireUserId() }.getOrNull()
    if (authUid == null || authUid != userId) {
      close()
      return@callbackFlow
    }
    val registration = db.collection("entitlements").document(userId)
      .addSnapshotListener { snap, err ->
        if (err != null) return@addSnapshotListener
        if (snap != null && snap.exists()) {
          trySend(snapshotToEntitlement(snap))
        }
      }
    awaitClose { registration.remove() }
  }

  /**
   * Read-only listener for a business's public-to-staff plan tier badge
   * at `users/{ownerUid}/businesses/{businessId}/meta/planBadge`.
   * Exposes ONLY `planTier` (FREE/PLUS/BUSINESS) — zero billing, order, or expiry details.
   */
  fun observeBusinessPlanBadge(ownerUid: String, businessId: String): Flow<com.example.domain.PlanTier?> =
    callbackFlow {
      if (ownerUid.isBlank() || businessId.isBlank()) {
        trySend(null)
        close()
        return@callbackFlow
      }
      val registration = db.collection("users")
        .document(ownerUid)
        .collection("businesses")
        .document(businessId)
        .collection("meta")
        .document("planBadge")
        .addSnapshotListener { snap, err ->
          if (err != null) {
            trySend(null)
            return@addSnapshotListener
          }
          val tierStr = snap?.getString("planTier")
          trySend(tierStr?.let { com.example.domain.PlanTier.fromCode(it) })
        }
      awaitClose { registration.remove() }
    }

  data class InboxNotification(
    val id: String,
    val title: String,
    val body: String,
    val route: String = "dashboard",
    val type: String = "SYSTEM",
    val read: Boolean = false,
    val createdAtMs: Long = 0L,
  )

  fun observeInboxNotifications(userId: String): Flow<List<InboxNotification>> = callbackFlow {
    val authUid = runCatching { requireUserId() }.getOrNull()
    if (authUid == null || authUid != userId) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val registration = db.collection("users")
      .document(userId)
      .collection("notifications")
      .orderBy("createdAtMs", com.google.firebase.firestore.Query.Direction.DESCENDING)
      .limit(50)
      .addSnapshotListener { snap, err ->
        if (err != null) return@addSnapshotListener
        val list = snap?.documents.orEmpty().map { doc ->
          InboxNotification(
            id = doc.id,
            title = doc.getString("title").orEmpty(),
            body = doc.getString("body").orEmpty(),
            route = doc.getString("route").orEmpty().ifBlank { "dashboard" },
            type = doc.getString("type").orEmpty().ifBlank { "SYSTEM" },
            read = doc.getBoolean("read") ?: false,
            createdAtMs = doc.getLong("createdAtMs") ?: 0L,
          )
        }
        trySend(list)
      }
    awaitClose { registration.remove() }
  }

  suspend fun markNotificationRead(userId: String, notifId: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    check(uid == userId) { "Authenticated user mismatch." }
    db.collection("users")
      .document(userId)
      .collection("notifications")
      .document(notifId)
      .update("read", true)
      .await()
    Unit
  }

  suspend fun deleteInboxNotification(userId: String, notifId: String): Result<Unit> = runCatching {
    val uid = requireUserId()
    check(uid == userId) { "Authenticated user mismatch." }
    db.collection("users")
      .document(userId)
      .collection("notifications")
      .document(notifId)
      .delete()
      .await()
    Unit
  }

  suspend fun deleteRemoteInvoice(userId: String, businessId: String, invoiceId: String): Result<Unit> {
    val path = "users/$userId/businesses/$businessId/invoices/$invoiceId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Authenticated user mismatch." }
      db.collection("users")
        .document(userId)
        .collection("businesses")
        .document(businessId)
        .collection("invoices")
        .document(invoiceId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun syncBidirectional(userId: String): Result<SyncSummary> {
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Authenticated user mismatch." }
      var pushed = pushPending(userId)
      var (pulled, conflicts) = pullFromCloud(userId)

      // Pull staff user's directory of joined remote businesses & sync each active grant
      pullJoinedBusinessesDirectory(userId)
      val joinedList = dao.getJoinedBusinesses(userId)
      for (jb in joinedList) {
        val grantSnap =
          db.collection("users").document(jb.ownerUid)
            .collection("businesses").document(jb.businessId)
            .collection("staffGrants").document(userId)
            .get()
            .await()
        val grantActive = grantSnap.exists() && (grantSnap.getBoolean("active") == true)
        if (!grantActive) {
          dao.deactivateJoinedBusiness(userId, jb.businessId)
          runCatching {
            db.collection("users").document(userId)
              .collection("joinedBusinesses").document(jb.businessId)
              .update(mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp()))
              .await()
          }
          continue
        }
        val remoteRole = StaffRole.fromCode(grantSnap.getString("role") ?: jb.role)
        val remoteStaffName = grantSnap.getString("staffName") ?: jb.staffName
        if (remoteRole.code != jb.role || remoteStaffName != jb.staffName) {
          dao.upsertJoinedBusiness(jb.copy(role = remoteRole.code, staffName = remoteStaffName))
          runCatching {
            db.collection("users").document(userId)
              .collection("joinedBusinesses").document(jb.businessId)
              .update(
                mapOf(
                  "role" to remoteRole.code,
                  "staffName" to remoteStaffName,
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              )
              .await()
          }
        }
        pushed += pushPendingForJoinedBusiness(jb.ownerUid, jb.businessId, remoteRole)
        val (jPulled, jConflicts) = pullSingleBusiness(jb.ownerUid, jb.businessId)
        pulled += jPulled
        conflicts += jConflicts
      }

      Result.success(SyncSummary(pushed, pulled, System.currentTimeMillis(), conflicts))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$userId")
      Result.failure(e)
    }
  }

  private fun generateInviteCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val suffix = (1..6).map { alphabet.random() }.joinToString("")
    return "LK-$suffix"
  }

  suspend fun createStaffInvite(
    business: BusinessEntity,
    staff: StaffMemberEntity,
    targetEmail: String,
  ): Result<String> {
    val path = "businessInvites"
    return try {
      val uid = requireUserId()
      check(uid == business.userId) { "Only the business owner can invite staff phones." }
      // Ensure remote business document exists first because invite rule verifies exists(...)
      pushBusiness(uid, business)
      dao.markBusinessSyncStatus(business.id, SyncStatus.SYNCED)
      // Deactivate any previous active invite code for this staff member
      if (staff.inviteCode.isNotBlank()) {
        runCatching {
          db.collection("businessInvites").document(staff.inviteCode)
            .update(mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        }
      }
      val code = generateInviteCode()
      val cleanEmail = targetEmail.trim().take(200)
      val payload =
        mapOf(
          "ownerUid" to uid,
          "businessId" to business.id,
          "businessName" to business.legalName.take(120),
          "staffId" to staff.id,
          "staffName" to staff.name.take(80),
          "role" to StaffRole.fromCode(staff.role).code,
          "targetEmail" to cleanEmail,
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("businessInvites").document(code).set(payload).await()
      val updatedStaff =
        staff.copy(
          email = cleanEmail,
          inviteCode = code,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      dao.upsertStaffMember(updatedStaff)
      pushStaffMember(uid, updatedStaff)
      dao.markStaffMemberSyncStatus(updatedStaff.id, SyncStatus.SYNCED)
      Result.success(code)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun revokeStaffRemoteAccess(
    business: BusinessEntity,
    staff: StaffMemberEntity,
  ): Result<Unit> {
    val path = "users/${business.userId}/businesses/${business.id}/staffGrants/${staff.linkedUid}"
    return try {
      val uid = requireUserId()
      check(uid == business.userId) { "Only the business owner can revoke staff access." }
      if (staff.inviteCode.isNotBlank()) {
        runCatching {
          db.collection("businessInvites").document(staff.inviteCode)
            .update(mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        }
      }
      if (staff.linkedUid.isNotBlank()) {
        runCatching {
          db.collection("users").document(uid)
            .collection("businesses").document(business.id)
            .collection("staffGrants").document(staff.linkedUid)
            .update(mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        }
      }
      val updatedStaff =
        staff.copy(
          linkedUid = "",
          inviteCode = "",
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = System.currentTimeMillis(),
        )
      dao.upsertStaffMember(updatedStaff)
      pushStaffMember(uid, updatedStaff)
      dao.markStaffMemberSyncStatus(updatedStaff.id, SyncStatus.SYNCED)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun joinBusinessByInviteCode(rawCode: String): Result<JoinedBusinessEntity> {
    val code = rawCode.trim().uppercase()
    val path = "businessInvites/$code"
    return try {
      val staffUid = requireUserId()
      val myEmail = auth.currentUser?.email.orEmpty()
      require(code.isNotBlank()) { "Invite code cannot be empty." }
      val inviteRef = db.collection("businessInvites").document(code)
      val snap = inviteRef.get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalArgumentException("Invite code '$code' was not found."))
      }
      val active = snap.getBoolean("active") == true
      if (!active) {
        return Result.failure(IllegalStateException("Invite code '$code' has already been used or revoked."))
      }
      val ownerUid = snap.getString("ownerUid").orEmpty()
      val businessId = snap.getString("businessId").orEmpty()
      val businessName = snap.getString("businessName").orEmpty().ifBlank { "Joined Business" }
      val staffId = snap.getString("staffId").orEmpty()
      val staffName = snap.getString("staffName").orEmpty().ifBlank { auth.currentUser?.displayName ?: "Staff" }
      val role = StaffRole.fromCode(snap.getString("role")).code
      val targetEmail = snap.getString("targetEmail").orEmpty()
      if (ownerUid == staffUid) {
        return Result.failure(IllegalStateException("You are already the owner of this business."))
      }
      if (targetEmail.isNotBlank() && !targetEmail.equals(myEmail, ignoreCase = true)) {
        return Result.failure(IllegalStateException("This invite is locked to $targetEmail. Sign in with that Google account."))
      }

      // 1. Create authoritative grant first (matches Firestore rules requirement)
      val grantRef =
        db.collection("users").document(ownerUid)
          .collection("businesses").document(businessId)
          .collection("staffGrants").document(staffUid)
      val grantPayload =
        mapOf(
          "ownerUid" to ownerUid,
          "businessId" to businessId,
          "staffUid" to staffUid,
          "staffId" to staffId,
          "staffName" to staffName,
          "role" to role,
          "inviteCode" to code,
          "email" to nonEmptyOrNull(myEmail),
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      grantRef.set(grantPayload).await()

      // 2. Mark single-use invite redeemed second
      inviteRef.update(
        mapOf(
          "active" to false,
          "redeemedByUid" to staffUid,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      // 3. Persist joined pointer in staff user's own tree + Room, then pull data
      val now = System.currentTimeMillis()
      val joinedEntry =
        JoinedBusinessEntity(
          id = "$staffUid:$businessId",
          staffUid = staffUid,
          ownerUid = ownerUid,
          businessId = businessId,
          businessName = businessName,
          staffId = staffId,
          staffName = staffName,
          role = role,
          inviteCode = code,
          active = true,
          joinedAtMs = now,
        )
      val joinedPayload =
        mapOf(
          "staffUid" to staffUid,
          "ownerUid" to ownerUid,
          "businessId" to businessId,
          "businessName" to businessName,
          "staffId" to staffId,
          "staffName" to staffName,
          "role" to role,
          "inviteCode" to code,
          "active" to true,
          "joinedAtMs" to now,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("users").document(staffUid)
        .collection("joinedBusinesses").document(businessId)
        .set(joinedPayload)
        .await()

      dao.upsertJoinedBusiness(joinedEntry)
      pullSingleBusiness(ownerUid, businessId)
      Result.success(joinedEntry)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun pullJoinedBusinessesDirectory(staffUid: String) {
    val snap =
      db.collection("users").document(staffUid)
        .collection("joinedBusinesses")
        .get()
        .await()
    for (doc in snap.documents) {
      val ownerUid = doc.getString("ownerUid") ?: continue
      val bizId = doc.getString("businessId") ?: doc.id
      val active = doc.getBoolean("active") ?: true
      if (!active) {
        dao.deactivateJoinedBusiness(staffUid, bizId)
        continue
      }
      dao.upsertJoinedBusiness(
        JoinedBusinessEntity(
          id = "$staffUid:$bizId",
          staffUid = staffUid,
          ownerUid = ownerUid,
          businessId = bizId,
          businessName = doc.getString("businessName") ?: "",
          staffId = doc.getString("staffId") ?: "",
          staffName = doc.getString("staffName") ?: "",
          role = doc.getString("role") ?: "CASHIER",
          inviteCode = doc.getString("inviteCode") ?: "",
          active = true,
          joinedAtMs = doc.getLong("joinedAtMs") ?: System.currentTimeMillis(),
        )
      )
    }
  }

  private suspend fun pushPendingForJoinedBusiness(
    ownerUid: String,
    businessId: String,
    role: StaffRole,
  ): Int {
    var count = 0
    if (role == StaffRole.ADMIN) {
      val biz = dao.getBusinessById(businessId)
      if (biz != null && biz.syncStatus != SyncStatus.SYNCED) {
        pushBusiness(ownerUid, biz)
        dao.markBusinessSyncStatus(biz.id, SyncStatus.SYNCED)
        count++
      }
      for (staff in dao.getDirtyStaffMembersForBusiness(businessId)) {
        pushStaffMember(ownerUid, staff)
        dao.markStaffMemberSyncStatus(staff.id, SyncStatus.SYNCED)
        count++
      }
    } else if (role.canCreateOrEditVouchers) {
      // Push incremented invoice number if local voucher creation bumped it
      val biz = dao.getBusinessById(businessId)
      if (biz != null && biz.syncStatus != SyncStatus.SYNCED) {
        val ref = db.collection("users").document(ownerUid).collection("businesses").document(businessId)
        val snap = ref.get().await()
        if (snap.exists()) {
          val remoteNext = snap.getLong("nextInvoiceNumber") ?: 1L
          val mergedNext = maxOf(biz.nextInvoiceNumber, remoteNext).coerceAtLeast(1L)
          if (mergedNext > remoteNext) {
            ref.update(
              mapOf(
                "nextInvoiceNumber" to mergedNext,
                "clientUpdatedAtMs" to biz.clientUpdatedAtMs,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            ).await()
          }
        }
        dao.markBusinessSyncStatus(biz.id, SyncStatus.SYNCED)
      }
    }

    if (role == StaffRole.ADMIN || role == StaffRole.MANAGER) {
      for (cat in dao.getDirtyCategoriesForBusiness(businessId)) {
        pushCategory(ownerUid, cat)
        dao.markCategorySyncStatus(cat.id, SyncStatus.SYNCED)
        count++
      }
      for (godown in dao.getDirtyGodownsForBusiness(businessId)) {
        pushGodown(ownerUid, godown)
        dao.markGodownSyncStatus(godown.id, SyncStatus.SYNCED)
        count++
      }
      for (pip in dao.getDirtyPartyItemPricesForBusiness(businessId)) {
        pushPartyItemPrice(ownerUid, pip)
        dao.markPartyItemPriceSyncStatus(pip.id, SyncStatus.SYNCED)
        count++
      }
      for (rec in dao.getDirtyRecurringTemplatesForBusiness(businessId)) {
        pushRecurringTemplate(ownerUid, rec)
        dao.markRecurringTemplateSyncStatus(rec.id, SyncStatus.SYNCED)
        count++
      }
      for (att in dao.getDirtyStaffAttendanceForBusiness(businessId)) {
        pushStaffAttendance(ownerUid, att)
        dao.markStaffAttendanceSyncStatus(att.id, SyncStatus.SYNCED)
        count++
      }
      for (sal in dao.getDirtyStaffSalaryPaymentsForBusiness(businessId)) {
        pushStaffSalaryPayment(ownerUid, sal)
        dao.markStaffSalaryPaymentSyncStatus(sal.id, SyncStatus.SYNCED)
        count++
      }
    }

    if (role.canEditItemsAndParties) {
      for (gs in dao.getDirtyItemGodownStocksForBusiness(businessId)) {
        pushItemGodownStock(ownerUid, gs)
        dao.markItemGodownStockSyncStatus(gs.id, SyncStatus.SYNCED)
        count++
      }
      for (party in dao.getDirtyPartiesForBusiness(businessId)) {
        pushParty(ownerUid, party)
        dao.markPartySyncStatus(party.id, SyncStatus.SYNCED)
        count++
      }
      for (item in dao.getDirtyItemsForBusiness(businessId)) {
        pushItem(ownerUid, item)
        dao.markItemSyncStatus(item.id, SyncStatus.SYNCED)
        count++
      }
      for (sn in dao.getDirtyItemSerialsForBusiness(businessId)) {
        pushItemSerial(ownerUid, sn)
        dao.markItemSerialSyncStatus(sn.id, SyncStatus.SYNCED)
        count++
      }
      for (inv in dao.getDirtyInvoicesForBusiness(businessId)) {
        pushInvoice(ownerUid, inv)
        dao.markInvoiceSyncStatus(inv.invoice.id, SyncStatus.SYNCED)
        count++
      }
      for (mov in dao.getDirtyStockMovementsForBusiness(businessId)) {
        pushStockMovement(ownerUid, mov)
        dao.markStockMovementSyncStatus(mov.id, SyncStatus.SYNCED)
        count++
      }
      for (seq in dao.getDirtyVoucherSequencesForBusiness(businessId)) {
        pushVoucherSequence(ownerUid, seq)
        dao.markVoucherSequenceSyncStatus(seq.id, SyncStatus.SYNCED)
        count++
      }
      for (addr in dao.getDirtyPartyAddressesForBusiness(businessId)) {
        pushPartyAddress(ownerUid, addr)
        dao.markPartyAddressSyncStatus(addr.id, SyncStatus.SYNCED)
        count++
      }
      for (variant in dao.getDirtyItemVariantsForBusiness(businessId)) {
        pushItemVariant(ownerUid, variant)
        dao.markItemVariantSyncStatus(variant.id, SyncStatus.SYNCED)
        count++
      }
      for (batch in dao.getDirtyItemBatchesForBusiness(businessId)) {
        pushItemBatch(ownerUid, batch)
        dao.markItemBatchSyncStatus(batch.id, SyncStatus.SYNCED)
        count++
      }
    }

    if (role.canRecordPaymentsAndExpenses) {
      for (acc in dao.getDirtyBankAccountsForBusiness(businessId)) {
        pushBankAccount(ownerUid, acc)
        dao.markBankAccountSyncStatus(acc.id, SyncStatus.SYNCED)
        count++
      }
      for (pay in dao.getDirtyPaymentsForBusiness(businessId)) {
        pushPayment(ownerUid, pay)
        dao.markPaymentSyncStatus(pay.id, SyncStatus.SYNCED)
        count++
      }
      for (exp in dao.getDirtyExpensesForBusiness(businessId)) {
        pushExpense(ownerUid, exp)
        dao.markExpenseSyncStatus(exp.id, SyncStatus.SYNCED)
        count++
      }
      for (txn in dao.getDirtyCashBankTxnsForBusiness(businessId)) {
        pushCashBankTxn(ownerUid, txn)
        dao.markCashBankTxnSyncStatus(txn.id, SyncStatus.SYNCED)
        count++
      }
      for (rem in dao.getDirtyPartyRemindersForBusiness(businessId)) {
        pushPartyReminder(ownerUid, rem)
        dao.markPartyReminderSyncStatus(rem.id, SyncStatus.SYNCED)
        count++
      }
      for (expLine in dao.getDirtyExpenseLinesForBusiness(businessId)) {
        pushExpenseLine(ownerUid, expLine)
        dao.markExpenseLineSyncStatus(expLine.id, SyncStatus.SYNCED)
        count++
      }
    }

    for (log in dao.getDirtyAuditLogsForBusiness(businessId)) {
      pushAuditLog(ownerUid, log)
      dao.markAuditLogSyncStatus(log.id, SyncStatus.SYNCED)
      count++
    }
    return count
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
    for (gs in dao.getDirtyItemGodownStocks(userId)) {
      pushItemGodownStock(userId, gs)
      dao.markItemGodownStockSyncStatus(gs.id, SyncStatus.SYNCED)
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
    for (sn in dao.getDirtyItemSerials(userId)) {
      pushItemSerial(userId, sn)
      dao.markItemSerialSyncStatus(sn.id, SyncStatus.SYNCED)
      count++
    }
    for (pip in dao.getDirtyPartyItemPrices(userId)) {
      pushPartyItemPrice(userId, pip)
      dao.markPartyItemPriceSyncStatus(pip.id, SyncStatus.SYNCED)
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
    for (rem in dao.getDirtyPartyReminders(userId)) {
      pushPartyReminder(userId, rem)
      dao.markPartyReminderSyncStatus(rem.id, SyncStatus.SYNCED)
      count++
    }
    for (seq in dao.getDirtyVoucherSequences(userId)) {
      pushVoucherSequence(userId, seq)
      dao.markVoucherSequenceSyncStatus(seq.id, SyncStatus.SYNCED)
      count++
    }
    for (rec in dao.getDirtyRecurringTemplates(userId)) {
      pushRecurringTemplate(userId, rec)
      dao.markRecurringTemplateSyncStatus(rec.id, SyncStatus.SYNCED)
      count++
    }
    for (staff in dao.getDirtyStaffMembers(userId)) {
      pushStaffMember(userId, staff)
      dao.markStaffMemberSyncStatus(staff.id, SyncStatus.SYNCED)
      count++
    }
    for (log in dao.getDirtyAuditLogs(userId)) {
      pushAuditLog(userId, log)
      dao.markAuditLogSyncStatus(log.id, SyncStatus.SYNCED)
      count++
    }
    for (att in dao.getDirtyStaffAttendance(userId)) {
      pushStaffAttendance(userId, att)
      dao.markStaffAttendanceSyncStatus(att.id, SyncStatus.SYNCED)
      count++
    }
    for (sal in dao.getDirtyStaffSalaryPayments(userId)) {
      pushStaffSalaryPayment(userId, sal)
      dao.markStaffSalaryPaymentSyncStatus(sal.id, SyncStatus.SYNCED)
      count++
    }
    for (addr in dao.getDirtyPartyAddresses(userId)) {
      pushPartyAddress(userId, addr)
      dao.markPartyAddressSyncStatus(addr.id, SyncStatus.SYNCED)
      count++
    }
    for (variant in dao.getDirtyItemVariants(userId)) {
      pushItemVariant(userId, variant)
      dao.markItemVariantSyncStatus(variant.id, SyncStatus.SYNCED)
      count++
    }
    for (batch in dao.getDirtyItemBatches(userId)) {
      pushItemBatch(userId, batch)
      dao.markItemBatchSyncStatus(batch.id, SyncStatus.SYNCED)
      count++
    }
    for (expLine in dao.getDirtyExpenseLines(userId)) {
      pushExpenseLine(userId, expLine)
      dao.markExpenseLineSyncStatus(expLine.id, SyncStatus.SYNCED)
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
    val remoteNext = snap.getLong("nextInvoiceNumber") ?: 1L
    val mergedNextSeq = maxOf(biz.nextInvoiceNumber, remoteNext).coerceAtLeast(1L)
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
        "invoicePrefix" to biz.invoicePrefix.ifBlank { "INV-" }.take(16),
        "nextInvoiceNumber" to mergedNextSeq,
        "upiId" to nonEmptyOrNull(biz.upiId)?.take(100),
        "termsAndConditions" to nonEmptyOrNull(biz.termsAndConditions)?.take(500),
        "fyStartMonth" to biz.fyStartMonth.coerceIn(1, 12),
        "gstRegType" to biz.gstRegType.take(20),
        "isGodownEnabled" to biz.isGodownEnabled,
        "selectedThemeId" to biz.selectedThemeId.take(30),
        "themeColorHex" to biz.themeColorHex.take(16),
        "loyaltyEnabled" to biz.loyaltyEnabled,
        "loyaltyPointsPer100Rs" to biz.loyaltyPointsPer100Rs.coerceAtLeast(0),
        "allowNegativeStock" to biz.allowNegativeStock,
        "pinHash" to nonEmptyOrNull(biz.pinHash)?.take(128),
        "referralCode" to nonEmptyOrNull(biz.referralCode)?.take(32),
        "referredByCode" to nonEmptyOrNull(biz.referredByCode)?.take(32),
        "customFieldsConfigJson" to nonEmptyOrNull(biz.customFieldsConfigJson)?.take(4000),
        "invoiceSettingsJson" to nonEmptyOrNull(biz.invoiceSettingsJson)?.take(4000),
        "lastResetAtMs" to biz.lastResetAtMs?.coerceAtLeast(0L),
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
        "contactPerson" to nonEmptyOrNull(party.contactPerson)?.take(120),
        "customFieldsJson" to nonEmptyOrNull(party.customFieldsJson)?.take(2000),
        "lastRemindedAtMs" to party.lastRemindedAtMs?.coerceAtLeast(0L),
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
        "imageUri" to nonEmptyOrNull(item.imageUri)?.take(500),
        "purchaseTaxInclusive" to item.purchaseTaxInclusive,
        "customFieldsJson" to nonEmptyOrNull(item.customFieldsJson)?.take(4000),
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
          "variantId" to line.variantId,
          "customColumnsJson" to line.customColumnsJson,
        )
      }
    if (!snap.exists()) {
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
          "shippingAddress" to nonEmptyOrNull(inv.shippingAddress)?.take(300),
          "poNumber" to nonEmptyOrNull(inv.poNumber)?.take(64),
          "ewayBillNo" to nonEmptyOrNull(inv.ewayBillNo)?.take(64),
          "vehicleNo" to nonEmptyOrNull(inv.vehicleNo)?.take(32),
          "transporterName" to nonEmptyOrNull(inv.transporterName)?.take(120),
          "transportDistanceKm" to inv.transportDistanceKm.coerceAtLeast(0),
          "createdByStaffId" to nonEmptyOrNull(inv.createdByStaffId)?.take(128),
          "createdByStaffName" to nonEmptyOrNull(inv.createdByStaffName)?.take(100),
          "extraChargesJson" to nonEmptyOrNull(inv.extraChargesJson)?.take(4000),
          "customColumnsJson" to nonEmptyOrNull(inv.customColumnsJson)?.take(4000),
          "deleted" to (inv.deleted || inv.syncStatus == SyncStatus.PENDING_DELETE),
          "clientUpdatedAtMs" to inv.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      ref.set(payload).await()
    } else {
      val update =
        mapOf(
          "partyId" to inv.partyId,
          "partyName" to inv.partyName.take(120),
          "partyGstin" to nonEmptyOrNull(inv.partyGstin)?.take(15),
          "partyStateCode" to inv.partyStateCode.take(2),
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
          "tdsPaise" to inv.tdsPaise.coerceAtLeast(0L),
          "tcsPaise" to inv.tcsPaise.coerceAtLeast(0L),
          "taxSourceName" to nonEmptyOrNull(inv.taxSourceName)?.take(64),
          "cessPaise" to inv.cessPaise.coerceAtLeast(0L),
          "currencyCode" to inv.currencyCode.take(8),
          "exchangeRateMicros" to inv.exchangeRateMicros.coerceAtLeast(1L),
          "godownId" to nonEmptyOrNull(inv.godownId)?.take(128),
          "shippingAddress" to nonEmptyOrNull(inv.shippingAddress)?.take(300),
          "poNumber" to nonEmptyOrNull(inv.poNumber)?.take(64),
          "ewayBillNo" to nonEmptyOrNull(inv.ewayBillNo)?.take(64),
          "vehicleNo" to nonEmptyOrNull(inv.vehicleNo)?.take(32),
          "transporterName" to nonEmptyOrNull(inv.transporterName)?.take(120),
          "transportDistanceKm" to inv.transportDistanceKm.coerceAtLeast(0),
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
          "chequeStatus" to pay.chequeStatus.take(16),
          "chequeDateMs" to pay.chequeDateMs?.coerceAtLeast(0L),
          "bankName" to nonEmptyOrNull(pay.bankName)?.take(120),
          "discountPaise" to pay.discountPaise.coerceAtLeast(0L),
          "receiptNumber" to nonEmptyOrNull(pay.receiptNumber)?.take(64),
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
          "chequeStatus" to pay.chequeStatus.take(16),
          "chequeDateMs" to pay.chequeDateMs?.coerceAtLeast(0L),
          "bankName" to nonEmptyOrNull(pay.bankName)?.take(120),
          "discountPaise" to pay.discountPaise.coerceAtLeast(0L),
          "receiptNumber" to nonEmptyOrNull(pay.receiptNumber)?.take(64),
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

  private suspend fun pushItemGodownStock(userId: String, gs: ItemGodownStockEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(gs.businessId)
        .collection("itemGodownStock").document(gs.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "itemId" to gs.itemId,
        "godownId" to gs.godownId,
        "qtyMilli" to gs.qtyMilli,
        "deleted" to gs.deleted,
        "clientUpdatedAtMs" to gs.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to gs.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushItemSerial(userId: String, sn: ItemSerialEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(sn.businessId)
        .collection("itemSerials").document(sn.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "itemId" to sn.itemId,
        "godownId" to sn.godownId,
        "serialNo" to sn.serialNo,
        "status" to sn.status,
        "purchaseVoucherId" to sn.purchaseVoucherId,
        "saleVoucherId" to sn.saleVoucherId,
        "deleted" to sn.deleted,
        "clientUpdatedAtMs" to sn.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to sn.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushPartyItemPrice(userId: String, pip: PartyItemPriceEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(pip.businessId)
        .collection("partyItemPrices").document(pip.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "partyId" to pip.partyId,
        "itemId" to pip.itemId,
        "customPricePaise" to pip.customPricePaise.coerceAtLeast(0L),
        "deleted" to pip.deleted,
        "clientUpdatedAtMs" to pip.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to pip.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushPartyReminder(userId: String, rem: PartyReminderEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(rem.businessId)
        .collection("partyReminders").document(rem.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "partyId" to rem.partyId,
        "partyName" to rem.partyName,
        "title" to rem.title,
        "notes" to rem.notes,
        "remindAtMs" to rem.remindAtMs,
        "completed" to rem.completed,
        "deleted" to rem.deleted,
        "clientUpdatedAtMs" to rem.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to rem.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushVoucherSequence(userId: String, seq: VoucherSequenceEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(seq.businessId)
        .collection("voucherSequences").document(seq.id)
    val snap = ref.get().await()
    val remoteNext = snap.getLong("nextSeq") ?: 1L
    val common =
      mapOf(
        "voucherType" to seq.voucherType,
        "fiscalYear" to seq.fiscalYear,
        "prefix" to seq.prefix,
        "nextSeq" to maxOf(seq.nextSeq, remoteNext).coerceAtLeast(1L),
        "deleted" to seq.deleted,
        "clientUpdatedAtMs" to seq.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to seq.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushRecurringTemplate(userId: String, rec: RecurringTemplateEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(rec.businessId)
        .collection("recurringTemplates").document(rec.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "title" to rec.title,
        "partyId" to rec.partyId,
        "partyName" to rec.partyName,
        "voucherType" to rec.voucherType,
        "frequency" to rec.frequency,
        "intervalCount" to rec.intervalCount,
        "nextRunMs" to rec.nextRunMs,
        "lastRunMs" to rec.lastRunMs,
        "active" to rec.active,
        "linesJson" to rec.linesJson,
        "notes" to rec.notes,
        "autoSendReminder" to rec.autoSendReminder,
        "deleted" to rec.deleted,
        "clientUpdatedAtMs" to rec.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to rec.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushStaffMember(userId: String, staff: StaffMemberEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(staff.businessId)
        .collection("staffMembers").document(staff.id)
    val snap = ref.get().await()
    val common =
      mapOf(
        "name" to staff.name.take(80),
        "phone" to staff.phone,
        "role" to staff.role,
        "pinHash" to staff.pinHash,
        "active" to staff.active,
        "dailyRatePaise" to staff.dailyRatePaise,
        "salaryCycle" to staff.salaryCycle,
        "email" to nonEmptyOrNull(staff.email)?.take(200),
        "linkedUid" to nonEmptyOrNull(staff.linkedUid)?.take(128),
        "inviteCode" to nonEmptyOrNull(staff.inviteCode)?.take(32),
        "deleted" to staff.deleted,
        "clientUpdatedAtMs" to staff.clientUpdatedAtMs,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
    if (!snap.exists()) {
      ref.set(common + mapOf("userId" to userId, "businessId" to staff.businessId, "createdAt" to FieldValue.serverTimestamp())).await()
    } else {
      ref.update(common).await()
    }
  }

  private suspend fun pushAuditLog(userId: String, log: AuditLogEntity) {
    val ref =
      db.collection("users").document(userId)
        .collection("businesses").document(log.businessId)
        .collection("auditLogs").document(log.id)
    val snap = ref.get().await()
    if (!snap.exists()) {
      ref.set(
        mapOf(
          "userId" to userId,
          "businessId" to log.businessId,
          "staffId" to log.staffId,
          "staffName" to log.staffName,
          "action" to log.action,
          "entityType" to log.entityType,
          "entityId" to log.entityId,
          "summary" to log.summary,
          "occurredAtMs" to log.occurredAtMs,
          "deleted" to log.deleted,
          "clientUpdatedAtMs" to log.clientUpdatedAtMs,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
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
        "loanInterestRateBps" to acc.loanInterestRateBps,
        "loanTenureMonths" to acc.loanTenureMonths,
        "loanEmiDay" to acc.loanEmiDay,
        "loanStartMs" to acc.loanStartMs,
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
        "gstRateBps" to exp.gstRateBps.coerceIn(0, 4000),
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

  private suspend fun pullFromCloud(userId: String): Pair<Int, Int> {
    var pulled = 0
    var conflicts = 0
    val bizSnap =
      db.collection("users").document(userId).collection("businesses").get().await()

    for (bizDoc in bizSnap.documents) {
      val (bPulled, bConflicts) = pullBusinessDocument(userId, bizDoc, includeGrants = true)
      pulled += bPulled
      conflicts += bConflicts
    }
    return pulled to conflicts
  }

  private suspend fun pullSingleBusiness(ownerUid: String, businessId: String): Pair<Int, Int> {
    val bizDoc =
      db.collection("users").document(ownerUid)
        .collection("businesses").document(businessId)
        .get()
        .await()
    if (!bizDoc.exists()) return 0 to 0
    return pullBusinessDocument(ownerUid, bizDoc, includeGrants = false)
  }

  private suspend fun pullBusinessDocument(
    userId: String,
    bizDoc: DocumentSnapshot,
    includeGrants: Boolean,
  ): Pair<Int, Int> {
    var pulled = 0
    var conflicts = 0
    val remoteBiz = docToBusiness(bizDoc, userId) ?: return 0 to 0
    val localBiz = dao.getBusinessById(remoteBiz.id)
    if (localBiz == null || (localBiz.syncStatus == SyncStatus.SYNCED && remoteBiz.clientUpdatedAtMs > localBiz.clientUpdatedAtMs)) {
      dao.upsertBusiness(
        if (localBiz != null) {
          remoteBiz.copy(nextInvoiceNumber = maxOf(remoteBiz.nextInvoiceNumber, localBiz.nextInvoiceNumber))
        } else remoteBiz
      )
      pulled++
    } else if (localBiz.syncStatus != SyncStatus.SYNCED && remoteBiz.clientUpdatedAtMs > localBiz.clientUpdatedAtMs) {
      conflicts++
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

      for (doc in bizRef.collection("itemGodownStock").get().await().documents) {
        val remote = docToItemGodownStock(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getItemGodownStockById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertItemGodownStock(remote)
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

      for (doc in bizRef.collection("itemSerials").get().await().documents) {
        val remote = docToItemSerial(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getItemSerialById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertItemSerial(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("partyItemPrices").get().await().documents) {
        val remote = docToPartyItemPrice(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getPartyItemPriceById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertPartyItemPrice(remote)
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

      for (doc in bizRef.collection("partyReminders").get().await().documents) {
        val remote = docToPartyReminder(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getPartyReminderById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertPartyReminder(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("voucherSequences").get().await().documents) {
        val remote = docToVoucherSequence(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getVoucherSequence(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertVoucherSequence(
            if (local != null) remote.copy(nextSeq = maxOf(remote.nextSeq, local.nextSeq)) else remote
          )
          pulled++
        }
      }

      for (doc in bizRef.collection("recurringTemplates").get().await().documents) {
        val remote = docToRecurringTemplate(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getRecurringTemplateById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertRecurringTemplate(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("staffMembers").get().await().documents) {
        val remote = docToStaffMember(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getStaffMemberById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertStaffMember(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("auditLogs").get().await().documents) {
        val remote = docToAuditLog(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getAuditLogById(remote.id)
        if (local == null) {
          dao.upsertAuditLog(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("staffAttendance").get().await().documents) {
        val remote = docToStaffAttendance(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getStaffAttendanceById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertStaffAttendance(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("staffSalaryPayments").get().await().documents) {
        val remote = docToStaffSalaryPayment(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getStaffSalaryPaymentById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertStaffSalaryPayment(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("partyAddresses").get().await().documents) {
        val remote = docToPartyAddress(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getPartyAddressById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertPartyAddress(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("itemVariants").get().await().documents) {
        val remote = docToItemVariant(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getItemVariantById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertItemVariant(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("itemBatches").get().await().documents) {
        val remote = docToItemBatch(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getItemBatchById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertItemBatch(remote)
          pulled++
        }
      }

      for (doc in bizRef.collection("expenseLines").get().await().documents) {
        val remote = docToExpenseLine(doc, userId, remoteBiz.id) ?: continue
        val local = dao.getExpenseLineById(remote.id)
        if (local == null || (local.syncStatus == SyncStatus.SYNCED && remote.clientUpdatedAtMs > local.clientUpdatedAtMs)) {
          dao.upsertExpenseLine(remote)
          pulled++
        }
      }

      // Owner syncs staffGrants so local staffMembers reflect linked remote Google UIDs
      if (includeGrants) {
        val grants = bizRef.collection("staffGrants").get().await().documents
        for (grantDoc in grants) {
          val gStaffId = grantDoc.getString("staffId") ?: continue
          val gActive = grantDoc.getBoolean("active") == true
          val gEmail = grantDoc.getString("email").orEmpty()
          val gUid = if (gActive) grantDoc.id else ""
          val localStaff = dao.getStaffMemberById(gStaffId)
          if (localStaff != null && (localStaff.linkedUid != gUid || (gEmail.isNotBlank() && localStaff.email.isBlank()))) {
            dao.upsertStaffMember(
              localStaff.copy(
                linkedUid = gUid,
                email = localStaff.email.ifBlank { gEmail },
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = System.currentTimeMillis(),
              )
            )
          }
        }
      }
    return pulled to conflicts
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
      invoicePrefix = doc.getString("invoicePrefix") ?: "INV-",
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
      allowNegativeStock = doc.getBoolean("allowNegativeStock") ?: false,
      pinHash = doc.getString("pinHash") ?: "",
      referralCode = doc.getString("referralCode") ?: "",
      referredByCode = doc.getString("referredByCode") ?: "",
      customFieldsConfigJson = doc.getString("customFieldsConfigJson") ?: "",
      invoiceSettingsJson = doc.getString("invoiceSettingsJson") ?: "",
      lastResetAtMs = doc.getLong("lastResetAtMs"),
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
      contactPerson = doc.getString("contactPerson") ?: "",
      customFieldsJson = doc.getString("customFieldsJson") ?: "",
      lastRemindedAtMs = doc.getLong("lastRemindedAtMs"),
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
      imageUri = doc.getString("imageUri") ?: "",
      purchaseTaxInclusive = doc.getBoolean("purchaseTaxInclusive") ?: false,
      customFieldsJson = doc.getString("customFieldsJson") ?: "",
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
        shippingAddress = doc.getString("shippingAddress") ?: "",
        poNumber = doc.getString("poNumber") ?: "",
        ewayBillNo = doc.getString("ewayBillNo") ?: "",
        vehicleNo = doc.getString("vehicleNo") ?: "",
        transporterName = doc.getString("transporterName") ?: "",
        transportDistanceKm = (doc.getLong("transportDistanceKm") ?: 0L).toInt(),
        createdByStaffId = doc.getString("createdByStaffId") ?: "",
        createdByStaffName = doc.getString("createdByStaffName") ?: "",
        extraChargesJson = doc.getString("extraChargesJson") ?: "",
        customColumnsJson = doc.getString("customColumnsJson") ?: "",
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
          variantId = m["variantId"] as? String ?: "",
          customColumnsJson = m["customColumnsJson"] as? String ?: "",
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
      chequeStatus = doc.getString("chequeStatus") ?: "CLEARED",
      chequeDateMs = doc.getLong("chequeDateMs"),
      bankName = doc.getString("bankName") ?: "",
      discountPaise = doc.getLong("discountPaise") ?: 0L,
      receiptNumber = doc.getString("receiptNumber") ?: "",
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

  private fun docToItemGodownStock(doc: DocumentSnapshot, userId: String, businessId: String): ItemGodownStockEntity? {
    val itemId = doc.getString("itemId") ?: return null
    val godownId = doc.getString("godownId") ?: return null
    return ItemGodownStockEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      itemId = itemId,
      godownId = godownId,
      qtyMilli = doc.getLong("qtyMilli") ?: 0L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToItemSerial(doc: DocumentSnapshot, userId: String, businessId: String): ItemSerialEntity? {
    val itemId = doc.getString("itemId") ?: return null
    val serialNo = doc.getString("serialNo") ?: return null
    return ItemSerialEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      itemId = itemId,
      godownId = doc.getString("godownId") ?: "",
      serialNo = serialNo,
      status = doc.getString("status") ?: "IN_STOCK",
      purchaseVoucherId = doc.getString("purchaseVoucherId") ?: "",
      saleVoucherId = doc.getString("saleVoucherId") ?: "",
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToPartyItemPrice(doc: DocumentSnapshot, userId: String, businessId: String): PartyItemPriceEntity? {
    val partyId = doc.getString("partyId") ?: return null
    val itemId = doc.getString("itemId") ?: return null
    return PartyItemPriceEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      partyId = partyId,
      itemId = itemId,
      customPricePaise = doc.getLong("customPricePaise") ?: 0L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToPartyReminder(doc: DocumentSnapshot, userId: String, businessId: String): PartyReminderEntity? {
    val partyId = doc.getString("partyId") ?: return null
    val title = doc.getString("title") ?: return null
    return PartyReminderEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      partyId = partyId,
      partyName = doc.getString("partyName") ?: "",
      title = title,
      notes = doc.getString("notes") ?: "",
      remindAtMs = doc.getLong("remindAtMs") ?: 0L,
      completed = doc.getBoolean("completed") ?: false,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToVoucherSequence(doc: DocumentSnapshot, userId: String, businessId: String): VoucherSequenceEntity? {
    val vType = doc.getString("voucherType") ?: return null
    val fy = doc.getString("fiscalYear") ?: return null
    return VoucherSequenceEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      voucherType = vType,
      fiscalYear = fy,
      prefix = doc.getString("prefix") ?: "",
      nextSeq = doc.getLong("nextSeq") ?: 1L,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToRecurringTemplate(doc: DocumentSnapshot, userId: String, businessId: String): RecurringTemplateEntity? {
    val title = doc.getString("title") ?: return null
    val partyId = doc.getString("partyId") ?: return null
    return RecurringTemplateEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      title = title,
      partyId = partyId,
      partyName = doc.getString("partyName") ?: "",
      voucherType = doc.getString("voucherType") ?: "SALES_INVOICE",
      frequency = doc.getString("frequency") ?: "MONTHLY",
      intervalCount = (doc.getLong("intervalCount") ?: 1L).toInt(),
      nextRunMs = doc.getLong("nextRunMs") ?: System.currentTimeMillis(),
      lastRunMs = doc.getLong("lastRunMs"),
      active = doc.getBoolean("active") ?: true,
      linesJson = doc.getString("linesJson") ?: "[]",
      notes = doc.getString("notes") ?: "",
      autoSendReminder = doc.getBoolean("autoSendReminder") ?: false,
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToStaffMember(doc: DocumentSnapshot, userId: String, businessId: String): StaffMemberEntity? {
    val name = doc.getString("name") ?: return null
    return StaffMemberEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      name = name,
      phone = doc.getString("phone") ?: "",
      role = doc.getString("role") ?: "CASHIER",
      pinHash = doc.getString("pinHash") ?: "",
      active = doc.getBoolean("active") ?: true,
      dailyRatePaise = doc.getLong("dailyRatePaise") ?: 0L,
      salaryCycle = doc.getString("salaryCycle") ?: "MONTHLY",
      email = doc.getString("email") ?: "",
      linkedUid = doc.getString("linkedUid") ?: "",
      inviteCode = doc.getString("inviteCode") ?: "",
      deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private fun docToAuditLog(doc: DocumentSnapshot, userId: String, businessId: String): AuditLogEntity? {
    val action = doc.getString("action") ?: return null
    return AuditLogEntity(
      id = doc.id,
      userId = userId,
      businessId = businessId,
      staffId = doc.getString("staffId") ?: "",
      staffName = doc.getString("staffName") ?: "Owner",
      action = action,
      entityType = doc.getString("entityType") ?: "",
      entityId = doc.getString("entityId") ?: "",
      summary = doc.getString("summary") ?: "",
      occurredAtMs = doc.getLong("occurredAtMs") ?: 0L,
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
      loanInterestRateBps = (doc.getLong("loanInterestRateBps") ?: 0L).toInt(),
      loanTenureMonths = (doc.getLong("loanTenureMonths") ?: 0L).toInt(),
      loanEmiDay = (doc.getLong("loanEmiDay") ?: 5L).toInt(),
      loanStartMs = doc.getLong("loanStartMs") ?: 0L,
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

  private suspend fun pushStaffAttendance(userId: String, att: StaffAttendanceEntity) {
    val ref = db.collection("users").document(userId).collection("businesses").document(att.businessId).collection("staffAttendance").document(att.id)
    val payload = mapOf(
      "userId" to userId, "businessId" to att.businessId, "staffId" to att.staffId, "staffName" to att.staffName,
      "dateKey" to att.dateKey, "status" to att.status, "overtimeMinutes" to att.overtimeMinutes,
      "overtimePayPaise" to att.overtimePayPaise, "notes" to att.notes, "deleted" to att.deleted,
      "clientUpdatedAtMs" to att.clientUpdatedAtMs, "updatedAt" to FieldValue.serverTimestamp(),
    )
    ref.set(payload).await()
  }

  private fun docToStaffAttendance(doc: DocumentSnapshot, userId: String, businessId: String): StaffAttendanceEntity? {
    val staffId = doc.getString("staffId") ?: return null
    val dateKey = doc.getString("dateKey") ?: return null
    return StaffAttendanceEntity(
      id = doc.id, userId = userId, businessId = businessId, staffId = staffId,
      staffName = doc.getString("staffName") ?: "", dateKey = dateKey,
      status = doc.getString("status") ?: "PRESENT",
      overtimeMinutes = (doc.getLong("overtimeMinutes") ?: 0L).toInt(),
      overtimePayPaise = doc.getLong("overtimePayPaise") ?: 0L,
      notes = doc.getString("notes") ?: "", deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED, clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private suspend fun pushStaffSalaryPayment(userId: String, sal: StaffSalaryPaymentEntity) {
    val ref = db.collection("users").document(userId).collection("businesses").document(sal.businessId).collection("staffSalaryPayments").document(sal.id)
    val payload = mapOf(
      "userId" to userId, "businessId" to sal.businessId, "staffId" to sal.staffId, "staffName" to sal.staffName,
      "monthKey" to sal.monthKey, "entryType" to sal.entryType, "amountPaise" to sal.amountPaise,
      "paymentMode" to sal.paymentMode, "accountId" to sal.accountId, "paidAtMs" to sal.paidAtMs,
      "notes" to sal.notes, "deleted" to sal.deleted, "clientUpdatedAtMs" to sal.clientUpdatedAtMs,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    ref.set(payload).await()
  }

  private fun docToStaffSalaryPayment(doc: DocumentSnapshot, userId: String, businessId: String): StaffSalaryPaymentEntity? {
    val staffId = doc.getString("staffId") ?: return null
    return StaffSalaryPaymentEntity(
      id = doc.id, userId = userId, businessId = businessId, staffId = staffId,
      staffName = doc.getString("staffName") ?: "", monthKey = doc.getString("monthKey") ?: "",
      entryType = doc.getString("entryType") ?: "SALARY", amountPaise = doc.getLong("amountPaise") ?: 0L,
      paymentMode = doc.getString("paymentMode") ?: "CASH", accountId = doc.getString("accountId") ?: "",
      paidAtMs = doc.getLong("paidAtMs") ?: 0L, notes = doc.getString("notes") ?: "",
      deleted = doc.getBoolean("deleted") ?: false, syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private suspend fun pushPartyAddress(userId: String, addr: PartyAddressEntity) {
    val ref = db.collection("users").document(userId).collection("businesses").document(addr.businessId).collection("partyAddresses").document(addr.id)
    val payload = mapOf(
      "userId" to userId, "businessId" to addr.businessId, "partyId" to addr.partyId, "label" to addr.label,
      "addressLine" to addr.addressLine, "city" to addr.city, "stateCode" to addr.stateCode,
      "pincode" to addr.pincode, "isDefault" to addr.isDefault, "deleted" to addr.deleted,
      "clientUpdatedAtMs" to addr.clientUpdatedAtMs, "updatedAt" to FieldValue.serverTimestamp(),
    )
    ref.set(payload).await()
  }

  private fun docToPartyAddress(doc: DocumentSnapshot, userId: String, businessId: String): PartyAddressEntity? {
    val partyId = doc.getString("partyId") ?: return null
    return PartyAddressEntity(
      id = doc.id, userId = userId, businessId = businessId, partyId = partyId,
      label = doc.getString("label") ?: "Branch", addressLine = doc.getString("addressLine") ?: "",
      city = doc.getString("city") ?: "", stateCode = doc.getString("stateCode") ?: "27",
      pincode = doc.getString("pincode") ?: "", isDefault = doc.getBoolean("isDefault") ?: false,
      deleted = doc.getBoolean("deleted") ?: false, syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private suspend fun pushItemVariant(userId: String, variant: ItemVariantEntity) {
    val ref = db.collection("users").document(userId).collection("businesses").document(variant.businessId).collection("itemVariants").document(variant.id)
    val payload = mapOf(
      "userId" to userId, "businessId" to variant.businessId, "itemId" to variant.itemId, "variantName" to variant.variantName,
      "sku" to variant.sku, "barcodeValue" to variant.barcodeValue, "salePricePaise" to variant.salePricePaise,
      "purchasePricePaise" to variant.purchasePricePaise, "stockQtyMilli" to variant.stockQtyMilli,
      "deleted" to variant.deleted, "clientUpdatedAtMs" to variant.clientUpdatedAtMs, "updatedAt" to FieldValue.serverTimestamp(),
    )
    ref.set(payload).await()
  }

  private fun docToItemVariant(doc: DocumentSnapshot, userId: String, businessId: String): ItemVariantEntity? {
    val itemId = doc.getString("itemId") ?: return null
    return ItemVariantEntity(
      id = doc.id, userId = userId, businessId = businessId, itemId = itemId,
      variantName = doc.getString("variantName") ?: "", sku = doc.getString("sku") ?: "",
      barcodeValue = doc.getString("barcodeValue") ?: "", salePricePaise = doc.getLong("salePricePaise") ?: 0L,
      purchasePricePaise = doc.getLong("purchasePricePaise") ?: 0L, stockQtyMilli = doc.getLong("stockQtyMilli") ?: 0L,
      deleted = doc.getBoolean("deleted") ?: false, syncStatus = SyncStatus.SYNCED,
      clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private suspend fun pushExpenseLine(userId: String, line: ExpenseLineEntity) {
    val ref = db.collection("users").document(userId).collection("businesses").document(line.businessId).collection("expenseLines").document(line.id)
    val payload = mapOf(
      "userId" to userId, "businessId" to line.businessId, "expenseId" to line.expenseId, "itemName" to line.itemName,
      "qtyMilli" to line.qtyMilli, "ratePaise" to line.ratePaise, "taxRateBps" to line.taxRateBps,
      "amountPaise" to line.amountPaise, "deleted" to line.deleted, "clientUpdatedAtMs" to line.clientUpdatedAtMs,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    ref.set(payload).await()
  }

  private fun docToExpenseLine(doc: DocumentSnapshot, userId: String, businessId: String): ExpenseLineEntity? {
    val expenseId = doc.getString("expenseId") ?: return null
    return ExpenseLineEntity(
      id = doc.id, userId = userId, businessId = businessId, expenseId = expenseId,
      itemName = doc.getString("itemName") ?: "", qtyMilli = doc.getLong("qtyMilli") ?: 1000L,
      ratePaise = doc.getLong("ratePaise") ?: 0L, taxRateBps = (doc.getLong("taxRateBps") ?: 0L).toInt(),
      amountPaise = doc.getLong("amountPaise") ?: 0L, deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED, clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  private suspend fun pushItemBatch(userId: String, batch: ItemBatchEntity) {
    val ref = db.collection("users").document(userId).collection("businesses").document(batch.businessId).collection("itemBatches").document(batch.id)
    val payload = mapOf(
      "userId" to userId, "businessId" to batch.businessId, "itemId" to batch.itemId, "batchNo" to batch.batchNo,
      "expiryMs" to batch.expiryMs, "qtyMilli" to batch.qtyMilli, "mrpPaise" to batch.mrpPaise,
      "purchasePricePaise" to batch.purchasePricePaise, "salePricePaise" to batch.salePricePaise,
      "deleted" to batch.deleted, "clientUpdatedAtMs" to batch.clientUpdatedAtMs, "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }
    ref.set(payload).await()
  }

  private fun docToItemBatch(doc: DocumentSnapshot, userId: String, businessId: String): ItemBatchEntity? {
    val itemId = doc.getString("itemId") ?: return null
    val batchNo = doc.getString("batchNo") ?: return null
    return ItemBatchEntity(
      id = doc.id, userId = userId, businessId = businessId, itemId = itemId, batchNo = batchNo,
      expiryMs = doc.getLong("expiryMs"), qtyMilli = doc.getLong("qtyMilli") ?: 0L,
      mrpPaise = doc.getLong("mrpPaise") ?: 0L, purchasePricePaise = doc.getLong("purchasePricePaise") ?: 0L,
      salePricePaise = doc.getLong("salePricePaise") ?: 0L, deleted = doc.getBoolean("deleted") ?: false,
      syncStatus = SyncStatus.SYNCED, clientUpdatedAtMs = doc.getLong("clientUpdatedAtMs") ?: 0L,
    )
  }

  /**
   * Permanently deletes a business owned by [ownerUid] and all its subcollections in Firestore.
   * Enforces owner check client-side; `firestore.rules` enforces `isOwner(userId)` server-side.
   */
  suspend fun deleteBusinessPermanently(ownerUid: String, businessId: String): Result<Unit> {
    return try {
      val uid = requireUserId()
      check(uid == ownerUid) { "Only the business owner can permanently delete this business." }
      val bizRef = db.collection("users").document(ownerUid).collection("businesses").document(businessId)
      val subCollections = listOf(
        "parties", "items", "invoices", "payments", "categories", "godowns",
        "bankAccounts", "cashBankTxns", "expenses", "expenseLines",
        "stockMovements", "itemGodownStock", "itemSerials", "itemVariants", "itemBatches",
        "partyItemPrices", "partyAddresses", "partyReminders",
        "voucherSequences", "recurringTemplates",
        "staffMembers", "staffAttendance", "staffSalaryPayments", "staffGrants", "auditLogs",
      )
      for (col in subCollections) {
        while (true) {
          val snap = bizRef.collection(col).limit(400).get().await()
          if (snap.isEmpty) break
          val batch = db.batch()
          for (doc in snap.documents) batch.delete(doc.reference)
          batch.commit().await()
          if (snap.size() < 400) break
        }
      }
      bizRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "users/$ownerUid/businesses/$businessId")
      Result.failure(e)
    }
  }

  /**
   * Deletes all cloud data owned by the signed-in user that client rules allow:
   * owned businesses (with subcollections), invites created by the user,
   * joined-business memberships, notifications, FCM tokens and the user profile.
   * Server-only records (entitlement, payment orders, plan badges) are deleted
   * by the backend /delete-account endpoint, called separately by the caller.
   * Stops at the first failure and reports it; already-deleted data stays deleted,
   * and the caller must surface the error instead of claiming full deletion.
   */
  suspend fun deleteAccountCloudData(userId: String): Result<Unit> {
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Authenticated user mismatch." }
      val userRef = db.collection("users").document(userId)

      // Owned businesses first (reuses the thorough per-business delete).
      val ownedSnap = userRef.collection("businesses").get().await()
      for (bizDoc in ownedSnap.documents) {
        deleteBusinessPermanently(userId, bizDoc.id).getOrThrow()
      }

      // Invites created by this user.
      val invitesSnap = db.collection("businessInvites")
        .whereEqualTo("ownerUid", userId).get().await()
      for (doc in invitesSnap.documents) doc.reference.delete().await()

      // Joined-business memberships: remove own staff grant where rules allow,
      // then the local membership record. A grant delete that rules deny must
      // not block deleting the rest of the account; the backend safety net
      // and the business owner can revoke a leftover grant.
      val joinedSnap = userRef.collection("joinedBusinesses").get().await()
      for (doc in joinedSnap.documents) {
        val ownerUid = doc.getString("ownerUid").orEmpty()
        if (ownerUid.isNotBlank() && ownerUid != userId) {
          runCatching {
            db.collection("users").document(ownerUid)
              .collection("businesses").document(doc.id)
              .collection("staffGrants").document(userId)
              .delete().await()
          }
        }
        doc.reference.delete().await()
      }

      // Notifications and FCM tokens.
      for (col in listOf("notifications", "fcmTokens")) {
        while (true) {
          val snap = userRef.collection(col).limit(400).get().await()
          if (snap.isEmpty) break
          val batch = db.batch()
          for (doc in snap.documents) batch.delete(doc.reference)
          batch.commit().await()
          if (snap.size() < 400) break
        }
      }

      userRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "users/$userId")
      Result.failure(e)
    }
  }
}
