package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object SyncStatus {
  const val SYNCED = "SYNCED"
  const val PENDING_UPSERT = "PENDING_UPSERT"
  const val PENDING_DELETE = "PENDING_DELETE"
}

@Entity(tableName = "businesses")
data class BusinessEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val legalName: String,
  val tradeName: String = "",
  val phone: String = "",
  val email: String = "",
  val gstin: String = "",
  val gstRegistered: Boolean = false,
  val stateCode: String = "27",
  val stateName: String = "Maharashtra",
  val address: String = "",
  val invoicePrefix: String = "LB-",
  val nextInvoiceNumber: Long = 1L,
  val upiId: String = "",
  val termsAndConditions: String = "Goods once sold will not be taken back. Subject to local jurisdiction.",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "parties",
  indices = [Index("businessId"), Index("userId")],
)
data class PartyEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val name: String,
  val partyType: String = "CUSTOMER",
  val phone: String = "",
  val email: String = "",
  val gstin: String = "",
  val stateCode: String = "27",
  val stateName: String = "Maharashtra",
  val billingAddress: String = "",
  val openingBalancePaise: Long = 0L,
  val creditLimitPaise: Long = 0L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "items",
  indices = [Index("businessId"), Index("userId")],
)
data class ItemEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val name: String,
  val itemType: String = "PRODUCT",
  val sku: String = "",
  val hsnSac: String = "",
  val unit: String = "PCS",
  val salePricePaise: Long = 0L,
  val purchasePricePaise: Long = 0L,
  val taxRateBps: Int = 1800,
  val taxInclusive: Boolean = false,
  val stockQtyMilli: Long = 0L,
  val lowStockAlertMilli: Long = 5000L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "invoices",
  indices = [Index("businessId"), Index("partyId"), Index("userId")],
)
data class InvoiceEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val partyId: String,
  val partyName: String,
  val partyGstin: String = "",
  val partyStateCode: String,
  val invoiceNumber: String,
  val invoiceSeq: Long,
  val invoiceDateMs: Long,
  val dueDateMs: Long? = null,
  val supplyType: String,
  val gstInvoice: Boolean,
  val subtotalPaise: Long,
  val discountPaise: Long,
  val additionalChargesPaise: Long,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val roundOffPaise: Long,
  val grandTotalPaise: Long,
  val paidPaise: Long,
  val status: String,
  val notes: String = "",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "invoice_lines",
  foreignKeys = [
    ForeignKey(
      entity = InvoiceEntity::class,
      parentColumns = ["id"],
      childColumns = ["invoiceId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index("invoiceId")],
)
data class InvoiceLineEntity(
  @PrimaryKey val id: String,
  val invoiceId: String,
  val itemId: String,
  val name: String,
  val hsnSac: String,
  val unit: String,
  val qtyMilli: Long,
  val ratePaise: Long,
  val discountPaise: Long,
  val taxRateBps: Int,
  val taxablePaise: Long,
  val cgstPaise: Long,
  val sgstPaise: Long,
  val igstPaise: Long,
  val totalPaise: Long,
)

data class InvoiceWithLines(
  @Embedded val invoice: InvoiceEntity,
  @Relation(parentColumn = "id", entityColumn = "invoiceId")
  val lines: List<InvoiceLineEntity>,
)

@Entity(
  tableName = "payments",
  indices = [Index("businessId"), Index("partyId"), Index("invoiceId")],
)
data class PaymentEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val partyId: String,
  val partyName: String,
  val invoiceId: String? = null,
  val direction: String, // "IN" or "OUT"
  val paymentMode: String, // "CASH", "UPI", "BANK", "CHEQUE", "CARD"
  val amountPaise: Long,
  val paymentDateMs: Long,
  val referenceNo: String = "",
  val notes: String = "",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)
