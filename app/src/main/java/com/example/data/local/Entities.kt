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
  val invoicePrefix: String = "INV-",
  val nextInvoiceNumber: Long = 1L,
  val upiId: String = "",
  val termsAndConditions: String = "Goods once sold will not be taken back. Subject to local jurisdiction.",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
  val logoPath: String = "",
  val signaturePath: String = "",
  val fyStartMonth: Int = 4,
  val gstRegType: String = "REGULAR",
  val isGodownEnabled: Boolean = false,
  val selectedThemeId: String = "MODERN",
  val themeColorHex: String = "#1E3A5F",
  val loyaltyEnabled: Boolean = false,
  val loyaltyPointsPer100Rs: Int = 1,
  val allowNegativeStock: Boolean = false,
  val pinHash: String = "",
  val referralCode: String = "",
  val referredByCode: String = "",
  val lastResetAtMs: Long? = null,
  val customFieldsConfigJson: String = "",
  val invoiceSettingsJson: String = "",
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
  val pan: String = "",
  val creditPeriodDays: Int = 15,
  val categoryId: String = "",
  val shippingAddress: String = "",
  val loyaltyPoints: Long = 0L,
  val dobMs: Long? = null,
  val notes: String = "",
  val contactPerson: String = "",
  val customFieldsJson: String = "",
  val lastRemindedAtMs: Long? = null,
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
  val categoryId: String = "",
  val mrpPaise: Long = 0L,
  val wholesalePricePaise: Long = 0L,
  val wholesaleMinQtyMilli: Long = 0L,
  val cessRateBps: Int = 0,
  val barcodeValue: String = "",
  val altUnit: String = "",
  val altUnitConversionMilli: Long = 1000L,
  val batchNo: String = "",
  val expiryMs: Long? = null,
  val serialTracking: Boolean = false,
  val imageUri: String = "",
  val purchaseTaxInclusive: Boolean = false,
  val customFieldsJson: String = "",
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
  val voucherType: String = "SALES_INVOICE",
  val sourceVoucherId: String = "",
  val tdsPaise: Long = 0L,
  val tcsPaise: Long = 0L,
  val taxSourceName: String = "",
  val cessPaise: Long = 0L,
  val currencyCode: String = "INR",
  val exchangeRateMicros: Long = 1_000_000L,
  val godownId: String = "",
  val deletedAtMs: Long? = null,
  val shippingAddress: String = "",
  val poNumber: String = "",
  val ewayBillNo: String = "",
  val vehicleNo: String = "",
  val transporterName: String = "",
  val transportDistanceKm: Int = 0,
  val createdByStaffId: String = "",
  val createdByStaffName: String = "",
  val extraChargesJson: String = "",
  val customColumnsJson: String = "",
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
  val cessPaise: Long = 0L,
  val freeQtyMilli: Long = 0L,
  val batchNo: String = "",
  val serialNumbersJson: String = "",
  val godownId: String = "",
  val variantId: String = "",
  val customColumnsJson: String = "",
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
  val tdsPaise: Long = 0L,
  val accountId: String = "",
  val allocationsJson: String = "",
  val chequeStatus: String = "CLEARED", // PENDING, CLEARED, BOUNCED
  val chequeDateMs: Long? = null,
  val bankName: String = "",
  val discountPaise: Long = 0L,
  val receiptNumber: String = "",
)

@Entity(
  tableName = "categories",
  indices = [Index("businessId"), Index("userId")],
)
data class CategoryEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val name: String,
  val categoryType: String, // "ITEM", "PARTY", "EXPENSE"
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "godowns",
  indices = [Index("businessId"), Index("userId")],
)
data class GodownEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val name: String,
  val address: String = "",
  val isDefault: Boolean = false,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "item_godown_stock",
  indices = [Index("businessId"), Index("itemId"), Index("godownId")],
)
data class ItemGodownStockEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val itemId: String,
  val godownId: String,
  val qtyMilli: Long = 0L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "stock_movements",
  indices = [Index("businessId"), Index("itemId"), Index("userId")],
)
data class StockMovementEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val itemId: String,
  val godownId: String = "",
  val destGodownId: String = "",
  val voucherId: String = "",
  val movementType: String, // OPENING, SALE, PURCHASE, ADJUST_IN, ADJUST_OUT, TRANSFER, RETURN, CANCEL_RESTORE
  val qtyDeltaMilli: Long,
  val unitCostPaise: Long = 0L,
  val remarks: String = "",
  val occurredAtMs: Long = System.currentTimeMillis(),
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "item_serials",
  indices = [Index("businessId"), Index("itemId")],
)
data class ItemSerialEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val itemId: String,
  val godownId: String = "",
  val serialNo: String,
  val status: String = "IN_STOCK", // IN_STOCK, SOLD, RETURNED
  val purchaseVoucherId: String = "",
  val saleVoucherId: String = "",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "party_item_prices",
  indices = [Index("businessId"), Index("partyId"), Index("itemId")],
)
data class PartyItemPriceEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val partyId: String,
  val itemId: String,
  val customPricePaise: Long,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "bank_accounts",
  indices = [Index("businessId"), Index("userId")],
)
data class BankAccountEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val accountType: String, // "CASH", "BANK", "UPI", "LOAN"
  val aliasName: String,
  val accountNoMasked: String = "",
  val ifsc: String = "",
  val bankName: String = "",
  val branchName: String = "",
  val upiId: String = "",
  val openingBalancePaise: Long = 0L,
  val currentBalancePaise: Long = 0L,
  val isDefault: Boolean = false,
  val loanInterestRateBps: Int = 0,
  val loanTenureMonths: Int = 0,
  val loanEmiDay: Int = 5,
  val loanStartMs: Long = 0L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "cash_bank_txns",
  indices = [Index("businessId"), Index("accountId"), Index("userId")],
)
data class CashBankTxnEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val accountId: String,
  val counterAccountId: String = "",
  val txnType: String, // ADD, REDUCE, TRANSFER, PAYMENT_IN, PAYMENT_OUT, EXPENSE
  val amountPaise: Long,
  val voucherId: String = "",
  val notes: String = "",
  val txnDateMs: Long = System.currentTimeMillis(),
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "expenses",
  indices = [Index("businessId"), Index("userId")],
)
data class ExpenseEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val expenseNumber: String,
  val categoryId: String = "",
  val categoryName: String,
  val partyId: String = "",
  val partyName: String = "",
  val paymentMode: String = "CASH",
  val accountId: String = "",
  val amountPaise: Long,
  val gstPaise: Long = 0L,
  val gstRateBps: Int = 0,
  val notes: String = "",
  val expenseDateMs: Long = System.currentTimeMillis(),
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "party_reminders",
  indices = [Index("businessId"), Index("partyId")],
)
data class PartyReminderEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val partyId: String,
  val partyName: String,
  val title: String,
  val notes: String = "",
  val remindAtMs: Long,
  val completed: Boolean = false,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "voucher_sequences",
  indices = [Index("businessId")],
)
data class VoucherSequenceEntity(
  @PrimaryKey val id: String, // "$businessId:$voucherType:$fiscalYear"
  val userId: String,
  val businessId: String,
  val voucherType: String,
  val fiscalYear: String,
  val prefix: String,
  val nextSeq: Long = 1L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "recurring_templates",
  indices = [Index("businessId"), Index("userId")],
)
data class RecurringTemplateEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val title: String,
  val partyId: String,
  val partyName: String,
  val voucherType: String = "SALES_INVOICE",
  val frequency: String = "MONTHLY", // DAILY, WEEKLY, MONTHLY, QUARTERLY, YEARLY
  val intervalCount: Int = 1,
  val nextRunMs: Long,
  val lastRunMs: Long? = null,
  val active: Boolean = true,
  val linesJson: String,
  val notes: String = "",
  val autoSendReminder: Boolean = false,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "staff_members",
  indices = [Index("businessId"), Index("userId")],
)
data class StaffMemberEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val name: String,
  val phone: String = "",
  val role: String = "CASHIER", // ADMIN, MANAGER, CASHIER, ACCOUNTANT
  val pinHash: String = "",
  val active: Boolean = true,
  val dailyRatePaise: Long = 0L,
  val salaryCycle: String = "MONTHLY",
  val email: String = "",
  val linkedUid: String = "",
  val inviteCode: String = "",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)



@Entity(
  tableName = "audit_logs",
  indices = [Index("businessId"), Index("userId")],
)
data class AuditLogEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val staffId: String = "",
  val staffName: String = "Owner",
  val action: String,
  val entityType: String,
  val entityId: String = "",
  val summary: String,
  val occurredAtMs: Long = System.currentTimeMillis(),
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)


/** Daily staff attendance mark (`PRESENT`, `ABSENT`, `HALF_DAY`, `PAID_LEAVE`, `WEEKLY_OFF`). */
@Entity(
  tableName = "staff_attendance",
  indices = [Index("businessId"), Index("staffId"), Index("userId")],
)
data class StaffAttendanceEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val staffId: String,
  val staffName: String,
  val dateKey: String,
  val status: String = "PRESENT",
  val overtimeMinutes: Int = 0,
  val overtimePayPaise: Long = 0L,
  val notes: String = "",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

/** Staff payroll disbursement, advance, bonus, or deduction ledger entry. */
@Entity(
  tableName = "staff_salary_payments",
  indices = [Index("businessId"), Index("staffId"), Index("userId")],
)
data class StaffSalaryPaymentEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val staffId: String,
  val staffName: String,
  val monthKey: String,
  val entryType: String = "SALARY", // SALARY, ADVANCE, BONUS, DEDUCTION
  val amountPaise: Long,
  val paymentMode: String = "CASH",
  val accountId: String = "",
  val paidAtMs: Long = System.currentTimeMillis(),
  val notes: String = "",
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

/** Multiple named delivery/billing addresses per party. */
@Entity(
  tableName = "party_addresses",
  indices = [Index("businessId"), Index("partyId"), Index("userId")],
)
data class PartyAddressEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val partyId: String,
  val label: String,
  val addressLine: String,
  val city: String = "",
  val stateCode: String = "27",
  val pincode: String = "",
  val isDefault: Boolean = false,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

/** Sub-item / size / color variants linked to a parent inventory item. */
@Entity(
  tableName = "item_variants",
  indices = [Index("businessId"), Index("itemId"), Index("userId")],
)
data class ItemVariantEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val itemId: String,
  val variantName: String,
  val sku: String = "",
  val barcodeValue: String = "",
  val salePricePaise: Long = 0L,
  val purchasePricePaise: Long = 0L,
  val stockQtyMilli: Long = 0L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

/** Itemized line items attached to a business expense entry. */
@Entity(
  tableName = "expense_lines",
  indices = [Index("businessId"), Index("expenseId"), Index("userId")],
)
data class ExpenseLineEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val expenseId: String,
  val itemName: String,
  val qtyMilli: Long = 1000L,
  val ratePaise: Long = 0L,
  val taxRateBps: Int = 0,
  val amountPaise: Long = 0L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)

/** Remote businesses joined by this authenticated user via a staff invite code. */
@Entity(
  tableName = "joined_businesses",
  indices = [Index("staffUid"), Index("businessId")],
)
data class JoinedBusinessEntity(
  @PrimaryKey val id: String, // "$staffUid:$businessId"
  val staffUid: String,
  val ownerUid: String,
  val businessId: String,
  val businessName: String = "",
  val staffId: String = "",
  val staffName: String = "",
  val role: String = "CASHIER",
  val inviteCode: String = "",
  val active: Boolean = true,
  val joinedAtMs: Long = System.currentTimeMillis(),
)

/** Multi-batch inventory tracking with independent stock, pricing, and expiry (FEFO). */
@Entity(
  tableName = "item_batches",
  indices = [Index("businessId"), Index("itemId"), Index("userId")],
)
data class ItemBatchEntity(
  @PrimaryKey val id: String,
  val userId: String,
  val businessId: String,
  val itemId: String,
  val batchNo: String,
  val expiryMs: Long? = null,
  val qtyMilli: Long = 0L,
  val mrpPaise: Long = 0L,
  val purchasePricePaise: Long = 0L,
  val salePricePaise: Long = 0L,
  val deleted: Boolean = false,
  val syncStatus: String = SyncStatus.PENDING_UPSERT,
  val clientUpdatedAtMs: Long = System.currentTimeMillis(),
)