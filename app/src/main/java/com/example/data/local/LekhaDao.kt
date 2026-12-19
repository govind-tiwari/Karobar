package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.domain.VoucherType
import java.util.UUID
import kotlinx.coroutines.flow.Flow

data class PaymentAllocationInput(
  val invoiceId: String,
  val allocatedPaise: Long,
)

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
  @Query("SELECT * FROM invoices WHERE userId = :userId AND businessId = :businessId AND deleted = 1 ORDER BY deletedAtMs DESC")
  fun observeDeletedInvoices(userId: String, businessId: String): Flow<List<InvoiceWithLines>>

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

  @Query("DELETE FROM invoices WHERE id = :invoiceId")
  suspend fun hardDeleteInvoice(invoiceId: String)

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

  // Categories
  @Query("SELECT * FROM categories WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY name ASC")
  fun observeCategories(userId: String, businessId: String): Flow<List<CategoryEntity>>

  @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
  suspend fun getCategoryById(id: String): CategoryEntity?

  @Query("SELECT * FROM categories WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyCategories(userId: String): List<CategoryEntity>

  @Upsert
  suspend fun upsertCategory(category: CategoryEntity)

  @Query("UPDATE categories SET syncStatus = :status WHERE id = :id")
  suspend fun markCategorySyncStatus(id: String, status: String)

  // Godowns
  @Query("SELECT * FROM godowns WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY isDefault DESC, name ASC")
  fun observeGodowns(userId: String, businessId: String): Flow<List<GodownEntity>>

  @Query("SELECT * FROM godowns WHERE id = :id LIMIT 1")
  suspend fun getGodownById(id: String): GodownEntity?

  @Query("SELECT * FROM godowns WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyGodowns(userId: String): List<GodownEntity>

  @Upsert
  suspend fun upsertGodown(godown: GodownEntity)

  @Query("UPDATE godowns SET syncStatus = :status WHERE id = :id")
  suspend fun markGodownSyncStatus(id: String, status: String)

  @Query("SELECT * FROM item_godown_stock WHERE userId = :userId AND businessId = :businessId")
  fun observeItemGodownStocks(userId: String, businessId: String): Flow<List<ItemGodownStockEntity>>

  @Query("SELECT * FROM item_godown_stock WHERE itemId = :itemId AND godownId = :godownId LIMIT 1")
  suspend fun getItemGodownStock(itemId: String, godownId: String): ItemGodownStockEntity?

  @Upsert
  suspend fun upsertItemGodownStock(stock: ItemGodownStockEntity)

  // Stock Movements
  @Query("SELECT * FROM stock_movements WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY occurredAtMs DESC")
  fun observeStockMovements(userId: String, businessId: String): Flow<List<StockMovementEntity>>

  @Query("SELECT * FROM stock_movements WHERE id = :id LIMIT 1")
  suspend fun getStockMovementById(id: String): StockMovementEntity?

  @Query("SELECT * FROM stock_movements WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStockMovements(userId: String): List<StockMovementEntity>

  @Upsert
  suspend fun upsertStockMovement(movement: StockMovementEntity)

  @Query("UPDATE stock_movements SET syncStatus = :status WHERE id = :id")
  suspend fun markStockMovementSyncStatus(id: String, status: String)

  // Item Serial Numbers
  @Query("SELECT * FROM item_serials WHERE userId = :userId AND businessId = :businessId ORDER BY serialNo ASC")
  fun observeItemSerials(userId: String, businessId: String): Flow<List<ItemSerialEntity>>

  @Query("SELECT * FROM item_serials WHERE itemId = :itemId AND serialNo = :serialNo LIMIT 1")
  suspend fun getSerialByCode(itemId: String, serialNo: String): ItemSerialEntity?

  @Upsert
  suspend fun upsertItemSerial(serial: ItemSerialEntity)

  // Party-Wise Item Prices
  @Query("SELECT * FROM party_item_prices WHERE userId = :userId AND businessId = :businessId")
  fun observePartyItemPrices(userId: String, businessId: String): Flow<List<PartyItemPriceEntity>>

  @Query("SELECT * FROM party_item_prices WHERE partyId = :partyId AND itemId = :itemId LIMIT 1")
  suspend fun getPartyItemPrice(partyId: String, itemId: String): PartyItemPriceEntity?

  @Upsert
  suspend fun upsertPartyItemPrice(price: PartyItemPriceEntity)

  // Cash & Bank Accounts
  @Query("SELECT * FROM bank_accounts WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY isDefault DESC, aliasName ASC")
  fun observeBankAccounts(userId: String, businessId: String): Flow<List<BankAccountEntity>>

  @Query("SELECT * FROM bank_accounts WHERE id = :id LIMIT 1")
  suspend fun getBankAccountById(id: String): BankAccountEntity?

  @Query("SELECT * FROM bank_accounts WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyBankAccounts(userId: String): List<BankAccountEntity>

  @Upsert
  suspend fun upsertBankAccount(account: BankAccountEntity)

  @Query("UPDATE bank_accounts SET syncStatus = :status WHERE id = :id")
  suspend fun markBankAccountSyncStatus(id: String, status: String)

  @Query("SELECT * FROM cash_bank_txns WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY txnDateMs DESC")
  fun observeCashBankTxns(userId: String, businessId: String): Flow<List<CashBankTxnEntity>>

  @Query("SELECT * FROM cash_bank_txns WHERE id = :id LIMIT 1")
  suspend fun getCashBankTxnById(id: String): CashBankTxnEntity?

  @Query("SELECT * FROM cash_bank_txns WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyCashBankTxns(userId: String): List<CashBankTxnEntity>

  @Upsert
  suspend fun upsertCashBankTxn(txn: CashBankTxnEntity)

  @Query("UPDATE cash_bank_txns SET syncStatus = :status WHERE id = :id")
  suspend fun markCashBankTxnSyncStatus(id: String, status: String)

  // Expenses
  @Query("SELECT * FROM expenses WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY expenseDateMs DESC")
  fun observeExpenses(userId: String, businessId: String): Flow<List<ExpenseEntity>>

  @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
  suspend fun getExpenseById(id: String): ExpenseEntity?

  @Query("SELECT * FROM expenses WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyExpenses(userId: String): List<ExpenseEntity>

  @Upsert
  suspend fun upsertExpense(expense: ExpenseEntity)

  @Query("UPDATE expenses SET syncStatus = :status WHERE id = :id")
  suspend fun markExpenseSyncStatus(id: String, status: String)

  // Party Reminders
  @Query("SELECT * FROM party_reminders WHERE userId = :userId AND businessId = :businessId ORDER BY remindAtMs ASC")
  fun observePartyReminders(userId: String, businessId: String): Flow<List<PartyReminderEntity>>

  @Upsert
  suspend fun upsertPartyReminder(reminder: PartyReminderEntity)

  @Query("DELETE FROM party_reminders WHERE id = :id")
  suspend fun deletePartyReminder(id: String)

  // Voucher Sequences
  @Query("SELECT * FROM voucher_sequences WHERE userId = :userId AND businessId = :businessId")
  fun observeVoucherSequences(userId: String, businessId: String): Flow<List<VoucherSequenceEntity>>

  @Query("SELECT * FROM voucher_sequences WHERE id = :id LIMIT 1")
  suspend fun getVoucherSequence(id: String): VoucherSequenceEntity?

  @Upsert
  suspend fun upsertVoucherSequence(seq: VoucherSequenceEntity)

  @Transaction
  suspend fun createInvoiceAtomically(
    invoice: InvoiceEntity,
    lines: List<InvoiceLineEntity>,
    upfrontPayment: PaymentEntity?,
  ) {
    val now = System.currentTimeMillis()
    val vType = VoucherType.fromCode(invoice.voucherType)
    upsertInvoice(invoice)
    deleteLinesForInvoice(invoice.id)
    insertInvoiceLines(lines)

    val business = getBusinessById(invoice.businessId)
    if (business != null && vType == VoucherType.SALES_INVOICE) {
      val nextSeq = maxOf(business.nextInvoiceNumber, invoice.invoiceSeq + 1L)
      upsertBusiness(
        business.copy(
          nextInvoiceNumber = nextSeq,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
    }

    if (vType.stockImpact != 0) {
      val targetGodownId = invoice.godownId
      for (line in lines) {
        if (line.itemId.isNotBlank()) {
          val item = getItemById(line.itemId)
          if (item != null && item.itemType == "PRODUCT") {
            val totalLineQty = line.qtyMilli + line.freeQtyMilli
            val delta = vType.stockImpact.toLong() * totalLineQty
            val newQty = (item.stockQtyMilli + delta).coerceAtLeast(0L)
            upsertItem(
              item.copy(
                stockQtyMilli = newQty,
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            val lineGodown = line.godownId.ifBlank { targetGodownId }
            if (lineGodown.isNotBlank()) {
              val gStock = getItemGodownStock(item.id, lineGodown)
              val nextGQty = ((gStock?.qtyMilli ?: 0L) + delta).coerceAtLeast(0L)
              upsertItemGodownStock(
                ItemGodownStockEntity(
                  id = gStock?.id ?: newId(),
                  userId = invoice.userId,
                  businessId = invoice.businessId,
                  itemId = item.id,
                  godownId = lineGodown,
                  qtyMilli = nextGQty,
                )
              )
            }
            upsertStockMovement(
              StockMovementEntity(
                id = newId(),
                userId = invoice.userId,
                businessId = invoice.businessId,
                itemId = item.id,
                godownId = lineGodown,
                voucherId = invoice.id,
                movementType = if (vType.stockImpact < 0) "SALE" else "PURCHASE",
                qtyDeltaMilli = delta,
                unitCostPaise = line.ratePaise,
                remarks = "${vType.shortLabel} ${invoice.invoiceNumber}",
                occurredAtMs = invoice.invoiceDateMs,
              )
            )
            if (line.serialNumbersJson.isNotBlank()) {
              val serialList =
                line.serialNumbersJson
                  .split(",")
                  .map { it.trim() }
                  .filter { it.isNotEmpty() }
              for (sn in serialList) {
                val existingSn = getSerialByCode(item.id, sn)
                if (vType.stockImpact < 0 && existingSn != null) {
                  upsertItemSerial(
                    existingSn.copy(status = "SOLD", saleVoucherId = invoice.id)
                  )
                } else if (vType.stockImpact > 0) {
                  upsertItemSerial(
                    ItemSerialEntity(
                      id = existingSn?.id ?: newId(),
                      userId = invoice.userId,
                      businessId = invoice.businessId,
                      itemId = item.id,
                      godownId = lineGodown,
                      serialNo = sn,
                      status = "IN_STOCK",
                      purchaseVoucherId = invoice.id,
                    )
                  )
                }
              }
            }
          }
        }
      }
    }

    if (business != null && business.loyaltyEnabled && vType == VoucherType.SALES_INVOICE && business.loyaltyPointsPer100Rs > 0) {
      val party = getPartyById(invoice.partyId)
      if (party != null) {
        val earned = (invoice.grandTotalPaise / 10_000L) * business.loyaltyPointsPer100Rs
        if (earned > 0L) {
          upsertParty(
            party.copy(
              loyaltyPoints = party.loyaltyPoints + earned,
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
        }
      }
    }

    if (upfrontPayment != null && upfrontPayment.amountPaise > 0L) {
      upsertPayment(upfrontPayment)
      applyPaymentToAccount(upfrontPayment)
    }
  }

  private suspend fun applyPaymentToAccount(payment: PaymentEntity) {
    if (payment.accountId.isBlank()) return
    val acc = getBankAccountById(payment.accountId) ?: return
    val delta = if (payment.direction == "IN") payment.amountPaise else -payment.amountPaise
    val now = System.currentTimeMillis()
    upsertBankAccount(
      acc.copy(
        currentBalancePaise = acc.currentBalancePaise + delta,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    upsertCashBankTxn(
      CashBankTxnEntity(
        id = newId(),
        userId = payment.userId,
        businessId = payment.businessId,
        accountId = acc.id,
        txnType = if (payment.direction == "IN") "PAYMENT_IN" else "PAYMENT_OUT",
        amountPaise = payment.amountPaise,
        voucherId = payment.invoiceId ?: payment.id,
        notes = payment.notes.ifBlank { "${payment.direction} ${payment.partyName}" },
        txnDateMs = payment.paymentDateMs,
      )
    )
  }

  @Transaction
  suspend fun recordPaymentAtomically(payment: PaymentEntity) {
    upsertPayment(payment)
    applyPaymentToAccount(payment)
    val invId = payment.invoiceId
    if (!invId.isNullOrBlank()) {
      val existingInv = getInvoiceWithLines(invId)?.invoice
      if (existingInv != null && existingInv.status != "CANCELLED") {
        val matchesDirection =
          (payment.direction == "IN" && existingInv.voucherType in listOf("SALES_INVOICE", "DEBIT_NOTE")) ||
            (payment.direction == "OUT" && existingInv.voucherType in listOf("PURCHASE", "CREDIT_NOTE"))
        if (matchesDirection) {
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
  }

  @Transaction
  suspend fun recordMultiInvoicePaymentAtomically(
    payment: PaymentEntity,
    allocations: List<PaymentAllocationInput>,
  ) {
    upsertPayment(payment)
    applyPaymentToAccount(payment)
    val now = System.currentTimeMillis()
    for (alloc in allocations) {
      if (alloc.allocatedPaise <= 0L) continue
      val existingInv = getInvoiceWithLines(alloc.invoiceId)?.invoice ?: continue
      if (existingInv.status == "CANCELLED") continue
      val newPaid = (existingInv.paidPaise + alloc.allocatedPaise).coerceAtMost(existingInv.grandTotalPaise)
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
          clientUpdatedAtMs = now,
        )
      )
    }
  }

  @Transaction
  suspend fun cancelInvoiceAtomically(invoiceId: String) {
    val withLines = getInvoiceWithLines(invoiceId) ?: return
    val inv = withLines.invoice
    if (inv.status == "CANCELLED") return
    val now = System.currentTimeMillis()
    val vType = VoucherType.fromCode(inv.voucherType)
    upsertInvoice(
      inv.copy(
        status = "CANCELLED",
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    if (vType.stockImpact != 0) {
      for (line in withLines.lines) {
        if (line.itemId.isNotBlank()) {
          val item = getItemById(line.itemId)
          if (item != null && item.itemType == "PRODUCT") {
            val restoreDelta = -vType.stockImpact.toLong() * (line.qtyMilli + line.freeQtyMilli)
            upsertItem(
              item.copy(
                stockQtyMilli = (item.stockQtyMilli + restoreDelta).coerceAtLeast(0L),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            upsertStockMovement(
              StockMovementEntity(
                id = newId(),
                userId = inv.userId,
                businessId = inv.businessId,
                itemId = item.id,
                godownId = line.godownId.ifBlank { inv.godownId },
                voucherId = inv.id,
                movementType = "CANCEL_RESTORE",
                qtyDeltaMilli = restoreDelta,
                unitCostPaise = line.ratePaise,
                remarks = "Cancelled ${inv.invoiceNumber}",
                occurredAtMs = now,
              )
            )
          }
        }
      }
    }
  }

  @Transaction
  suspend fun moveInvoiceToRecycleBinAtomically(invoiceId: String) {
    val withLines = getInvoiceWithLines(invoiceId) ?: return
    val inv = withLines.invoice
    if (inv.deleted) return
    val now = System.currentTimeMillis()
    if (inv.status != "CANCELLED") {
      cancelInvoiceAtomically(invoiceId)
    }
    val updated = getInvoiceWithLines(invoiceId)?.invoice ?: return
    upsertInvoice(
      updated.copy(
        deleted = true,
        deletedAtMs = now,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
  }

  @Transaction
  suspend fun recoverInvoiceFromRecycleBinAtomically(invoiceId: String) {
    val withLines = getInvoiceWithLines(invoiceId) ?: return
    val inv = withLines.invoice
    if (!inv.deleted) return
    val now = System.currentTimeMillis()
    val restoredStatus =
      when {
        inv.grandTotalPaise == 0L || inv.paidPaise >= inv.grandTotalPaise -> "PAID"
        inv.paidPaise > 0L -> "PARTIAL"
        else -> "UNPAID"
      }
    upsertInvoice(
      inv.copy(
        deleted = false,
        deletedAtMs = null,
        status = restoredStatus,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    val vType = VoucherType.fromCode(inv.voucherType)
    if (vType.stockImpact != 0) {
      for (line in withLines.lines) {
        if (line.itemId.isNotBlank()) {
          val item = getItemById(line.itemId)
          if (item != null && item.itemType == "PRODUCT") {
            val delta = vType.stockImpact.toLong() * (line.qtyMilli + line.freeQtyMilli)
            upsertItem(
              item.copy(
                stockQtyMilli = (item.stockQtyMilli + delta).coerceAtLeast(0L),
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            upsertStockMovement(
              StockMovementEntity(
                id = newId(),
                userId = inv.userId,
                businessId = inv.businessId,
                itemId = item.id,
                godownId = line.godownId.ifBlank { inv.godownId },
                voucherId = inv.id,
                movementType = "RECOVER",
                qtyDeltaMilli = delta,
                unitCostPaise = line.ratePaise,
                remarks = "Recovered ${inv.invoiceNumber}",
                occurredAtMs = now,
              )
            )
          }
        }
      }
    }
  }

  @Transaction
  suspend fun transferGodownStockAtomically(
    userId: String,
    businessId: String,
    itemId: String,
    fromGodownId: String,
    toGodownId: String,
    qtyMilli: Long,
    remarks: String,
  ) {
    if (qtyMilli <= 0L || fromGodownId == toGodownId) return
    val now = System.currentTimeMillis()
    val fromStock = getItemGodownStock(itemId, fromGodownId)
    val toStock = getItemGodownStock(itemId, toGodownId)
    upsertItemGodownStock(
      ItemGodownStockEntity(
        id = fromStock?.id ?: newId(),
        userId = userId,
        businessId = businessId,
        itemId = itemId,
        godownId = fromGodownId,
        qtyMilli = ((fromStock?.qtyMilli ?: 0L) - qtyMilli).coerceAtLeast(0L),
      )
    )
    upsertItemGodownStock(
      ItemGodownStockEntity(
        id = toStock?.id ?: newId(),
        userId = userId,
        businessId = businessId,
        itemId = itemId,
        godownId = toGodownId,
        qtyMilli = (toStock?.qtyMilli ?: 0L) + qtyMilli,
      )
    )
    upsertStockMovement(
      StockMovementEntity(
        id = newId(),
        userId = userId,
        businessId = businessId,
        itemId = itemId,
        godownId = fromGodownId,
        destGodownId = toGodownId,
        movementType = "TRANSFER",
        qtyDeltaMilli = qtyMilli,
        remarks = remarks.ifBlank { "Godown transfer" },
        occurredAtMs = now,
      )
    )
  }

  @Transaction
  suspend fun recordCashBankTxnAtomically(
    txn: CashBankTxnEntity,
  ) {
    val now = System.currentTimeMillis()
    upsertCashBankTxn(txn)
    val acc = getBankAccountById(txn.accountId)
    if (acc != null) {
      val delta =
        when (txn.txnType) {
          "ADD", "PAYMENT_IN" -> txn.amountPaise
          "REDUCE", "PAYMENT_OUT", "EXPENSE", "TRANSFER" -> -txn.amountPaise
          else -> 0L
        }
      upsertBankAccount(
        acc.copy(
          currentBalancePaise = acc.currentBalancePaise + delta,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
    }
    if (txn.txnType == "TRANSFER" && txn.counterAccountId.isNotBlank()) {
      val dest = getBankAccountById(txn.counterAccountId)
      if (dest != null) {
        upsertBankAccount(
          dest.copy(
            currentBalancePaise = dest.currentBalancePaise + txn.amountPaise,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
    }
  }

  @Transaction
  suspend fun recordExpenseAtomically(expense: ExpenseEntity) {
    upsertExpense(expense)
    if (expense.accountId.isNotBlank()) {
      val acc = getBankAccountById(expense.accountId)
      if (acc != null) {
        val now = System.currentTimeMillis()
        upsertBankAccount(
          acc.copy(
            currentBalancePaise = acc.currentBalancePaise - expense.amountPaise,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
        upsertCashBankTxn(
          CashBankTxnEntity(
            id = newId(),
            userId = expense.userId,
            businessId = expense.businessId,
            accountId = acc.id,
            txnType = "EXPENSE",
            amountPaise = expense.amountPaise,
            voucherId = expense.id,
            notes = "${expense.categoryName}: ${expense.notes}".take(200),
            txnDateMs = expense.expenseDateMs,
          )
        )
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
