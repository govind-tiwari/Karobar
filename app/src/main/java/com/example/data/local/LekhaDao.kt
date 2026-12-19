package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface LekhaDao {

  @Query("SELECT * FROM businesses WHERE userId = :userId AND deleted = 0 ORDER BY legalName ASC")
  fun observeBusinesses(userId: String): Flow<List<BusinessEntity>>

  @Query("SELECT * FROM businesses WHERE id = :businessId LIMIT 1")
  suspend fun getBusinessById(businessId: String): BusinessEntity?

  @Query("SELECT * FROM businesses WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyBusinesses(userId: String): List<BusinessEntity>

  @Upsert
  suspend fun upsertBusiness(business: BusinessEntity)

  @Query("UPDATE businesses SET syncStatus = :status WHERE id = :id")
  suspend fun markBusinessSyncStatus(id: String, status: String)

  @Query("SELECT * FROM parties WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY name ASC")
  fun observeParties(userId: String, businessId: String): Flow<List<PartyEntity>>

  @Query("SELECT * FROM parties WHERE id = :partyId LIMIT 1")
  suspend fun getPartyById(partyId: String): PartyEntity?

  @Query("SELECT * FROM parties WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyParties(userId: String): List<PartyEntity>

  @Upsert
  suspend fun upsertParty(party: PartyEntity)

  @Query("UPDATE parties SET syncStatus = :status WHERE id = :id")
  suspend fun markPartySyncStatus(id: String, status: String)

  @Query("SELECT * FROM items WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY name ASC")
  fun observeItems(userId: String, businessId: String): Flow<List<ItemEntity>>

  @Query("SELECT * FROM items WHERE id = :itemId LIMIT 1")
  suspend fun getItemById(itemId: String): ItemEntity?

  @Query("SELECT * FROM items WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItems(userId: String): List<ItemEntity>

  @Upsert
  suspend fun upsertItem(item: ItemEntity)

  @Query("UPDATE items SET syncStatus = :status WHERE id = :id")
  suspend fun markItemSyncStatus(id: String, status: String)

  @Transaction
  @Query("SELECT * FROM invoices WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY invoiceDateMs DESC, invoiceSeq DESC")
  fun observeInvoices(userId: String, businessId: String): Flow<List<InvoiceWithLines>>

  @Transaction
  @Query("SELECT * FROM invoices WHERE id = :invoiceId LIMIT 1")
  suspend fun getInvoiceWithLines(invoiceId: String): InvoiceWithLines?

  @Transaction
  @Query("SELECT * FROM invoices WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyInvoices(userId: String): List<InvoiceWithLines>

  @Upsert
  suspend fun upsertInvoice(invoice: InvoiceEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInvoiceLines(lines: List<InvoiceLineEntity>)

  @Query("DELETE FROM invoice_lines WHERE invoiceId = :invoiceId")
  suspend fun deleteLinesForInvoice(invoiceId: String)

  @Query("UPDATE invoices SET syncStatus = :status WHERE id = :id")
  suspend fun markInvoiceSyncStatus(id: String, status: String)

  @Query("SELECT * FROM payments WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY paymentDateMs DESC")
  fun observePayments(userId: String, businessId: String): Flow<List<PaymentEntity>>

  @Query("SELECT * FROM payments WHERE id = :paymentId LIMIT 1")
  suspend fun getPaymentById(paymentId: String): PaymentEntity?

  @Query("SELECT * FROM payments WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPayments(userId: String): List<PaymentEntity>

  @Upsert
  suspend fun upsertPayment(payment: PaymentEntity)

  @Query("UPDATE payments SET syncStatus = :status WHERE id = :id")
  suspend fun markPaymentSyncStatus(id: String, status: String)

  @Transaction
  suspend fun createInvoiceAtomically(
    invoice: InvoiceEntity,
    lines: List<InvoiceLineEntity>,
    upfrontPayment: PaymentEntity?,
  ) {
    val now = System.currentTimeMillis()
    upsertInvoice(invoice)
    deleteLinesForInvoice(invoice.id)
    insertInvoiceLines(lines)

    val business = getBusinessById(invoice.businessId)
    if (business != null) {
      val nextSeq = maxOf(business.nextInvoiceNumber, invoice.invoiceSeq + 1L)
      upsertBusiness(
        business.copy(
          nextInvoiceNumber = nextSeq,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
    }

    for (line in lines) {
      if (line.itemId.isNotBlank()) {
        val item = getItemById(line.itemId)
        if (item != null && item.itemType == "PRODUCT") {
          upsertItem(
            item.copy(
              stockQtyMilli = (item.stockQtyMilli - line.qtyMilli).coerceAtLeast(0L),
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
        }
      }
    }

    if (upfrontPayment != null && upfrontPayment.amountPaise > 0L) {
      upsertPayment(upfrontPayment)
    }
  }

  @Transaction
  suspend fun recordPaymentAtomically(payment: PaymentEntity) {
    upsertPayment(payment)
    val invId = payment.invoiceId
    if (!invId.isNullOrBlank() && payment.direction == "IN") {
      val existingInv = getInvoiceWithLines(invId)?.invoice
      if (existingInv != null && existingInv.status != "CANCELLED") {
        val newPaid = (existingInv.paidPaise + payment.amountPaise).coerceAtMost(existingInv.grandTotalPaise)
        val newStatus =
          when {
            newPaid >= existingInv.grandTotalPaise -> "PAID"
            newPaid > 0L -> "PARTIAL"
            else -> "UNPAID"
          }
        upsertInvoice(
          existingInv.copy(
            paidPaise = newPaid,
            status = newStatus,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = System.currentTimeMillis(),
          )
        )
      }
    }
  }

  @Transaction
  suspend fun cancelInvoiceAtomically(invoiceId: String) {
    val withLines = getInvoiceWithLines(invoiceId) ?: return
    val inv = withLines.invoice
    if (inv.status == "CANCELLED") return
    val now = System.currentTimeMillis()
    upsertInvoice(
      inv.copy(
        status = "CANCELLED",
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    for (line in withLines.lines) {
      if (line.itemId.isNotBlank()) {
        val item = getItemById(line.itemId)
        if (item != null && item.itemType == "PRODUCT") {
          upsertItem(
            item.copy(
              stockQtyMilli = item.stockQtyMilli + line.qtyMilli,
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
        }
      }
    }
  }

  @Transaction
  suspend fun upsertRemoteInvoice(invoice: InvoiceEntity, lines: List<InvoiceLineEntity>) {
    upsertInvoice(invoice)
    deleteLinesForInvoice(invoice.id)
    insertInvoiceLines(lines)
  }

  companion object {
    fun newId(): String = UUID.randomUUID().toString()
  }
}
