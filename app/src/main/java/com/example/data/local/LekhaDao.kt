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

  @Query(
    """
    SELECT * FROM businesses
    WHERE deleted = 0 AND (
      userId = :userId OR
      id IN (SELECT businessId FROM joined_businesses WHERE staffUid = :userId AND active = 1)
    )
    ORDER BY legalName ASC
    """
  )
  fun observeAccessibleBusinesses(userId: String): Flow<List<BusinessEntity>>

  @Query("SELECT * FROM joined_businesses WHERE staffUid = :staffUid AND active = 1 ORDER BY joinedAtMs DESC")
  fun observeJoinedBusinesses(staffUid: String): Flow<List<JoinedBusinessEntity>>

  @Query("SELECT * FROM joined_businesses WHERE staffUid = :staffUid AND active = 1")
  suspend fun getJoinedBusinesses(staffUid: String): List<JoinedBusinessEntity>

  @Query("SELECT * FROM joined_businesses WHERE staffUid = :staffUid AND businessId = :businessId LIMIT 1")
  suspend fun getJoinedBusiness(staffUid: String, businessId: String): JoinedBusinessEntity?

  @Upsert
  suspend fun upsertJoinedBusiness(entry: JoinedBusinessEntity)

  @Query("UPDATE joined_businesses SET active = 0 WHERE staffUid = :staffUid AND businessId = :businessId")
  suspend fun deactivateJoinedBusiness(staffUid: String, businessId: String)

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

  @Query("UPDATE parties SET lastRemindedAtMs = :remindedAtMs, syncStatus = :syncStatus, clientUpdatedAtMs = :updatedAtMs WHERE id = :partyId")
  suspend fun markPartyReminded(partyId: String, remindedAtMs: Long, syncStatus: String, updatedAtMs: Long)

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

  @Query("SELECT * FROM invoices WHERE deleted = 0 AND status IN ('UNPAID', 'PARTIAL') AND dueDateMs IS NOT NULL AND dueDateMs < :nowMs")
  suspend fun getOverdueInvoices(nowMs: Long): List<InvoiceEntity>

  @Query("SELECT * FROM payments WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY paymentDateMs DESC")
  fun observePayments(userId: String, businessId: String): Flow<List<PaymentEntity>>

  @Query("SELECT * FROM payments WHERE id = :paymentId LIMIT 1")
  suspend fun getPaymentById(paymentId: String): PaymentEntity?

  @Query("SELECT * FROM payments WHERE invoiceId = :invoiceId")
  suspend fun getPaymentsForInvoice(invoiceId: String): List<PaymentEntity>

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

  @Query("SELECT * FROM item_godown_stock WHERE userId = :userId AND businessId = :businessId AND deleted = 0")
  fun observeItemGodownStocks(userId: String, businessId: String): Flow<List<ItemGodownStockEntity>>

  @Query("SELECT * FROM item_godown_stock WHERE itemId = :itemId AND godownId = :godownId AND deleted = 0 LIMIT 1")
  suspend fun getItemGodownStock(itemId: String, godownId: String): ItemGodownStockEntity?

  @Query("SELECT * FROM item_godown_stock WHERE id = :id LIMIT 1")
  suspend fun getItemGodownStockById(id: String): ItemGodownStockEntity?

  @Query("SELECT * FROM item_godown_stock WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemGodownStocks(userId: String): List<ItemGodownStockEntity>

  @Upsert
  suspend fun upsertItemGodownStock(stock: ItemGodownStockEntity)

  @Query("UPDATE item_godown_stock SET syncStatus = :status WHERE id = :id")
  suspend fun markItemGodownStockSyncStatus(id: String, status: String)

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
  @Query("SELECT * FROM item_serials WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY serialNo ASC")
  fun observeItemSerials(userId: String, businessId: String): Flow<List<ItemSerialEntity>>

  @Query("SELECT * FROM item_serials WHERE id = :id LIMIT 1")
  suspend fun getItemSerialById(id: String): ItemSerialEntity?

  @Query("SELECT * FROM item_serials WHERE itemId = :itemId AND serialNo = :serialNo AND deleted = 0 LIMIT 1")
  suspend fun getSerialByCode(itemId: String, serialNo: String): ItemSerialEntity?

  @Query("SELECT * FROM item_serials WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemSerials(userId: String): List<ItemSerialEntity>

  @Upsert
  suspend fun upsertItemSerial(serial: ItemSerialEntity)

  @Query("UPDATE item_serials SET syncStatus = :status WHERE id = :id")
  suspend fun markItemSerialSyncStatus(id: String, status: String)

  // Party-Wise Item Prices
  @Query("SELECT * FROM party_item_prices WHERE userId = :userId AND businessId = :businessId AND deleted = 0")
  fun observePartyItemPrices(userId: String, businessId: String): Flow<List<PartyItemPriceEntity>>

  @Query("SELECT * FROM party_item_prices WHERE id = :id LIMIT 1")
  suspend fun getPartyItemPriceById(id: String): PartyItemPriceEntity?

  @Query("SELECT * FROM party_item_prices WHERE partyId = :partyId AND itemId = :itemId AND deleted = 0 LIMIT 1")
  suspend fun getPartyItemPrice(partyId: String, itemId: String): PartyItemPriceEntity?

  @Query("SELECT * FROM party_item_prices WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPartyItemPrices(userId: String): List<PartyItemPriceEntity>

  @Upsert
  suspend fun upsertPartyItemPrice(price: PartyItemPriceEntity)

  @Query("UPDATE party_item_prices SET syncStatus = :status WHERE id = :id")
  suspend fun markPartyItemPriceSyncStatus(id: String, status: String)

  @Query("UPDATE party_item_prices SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE id = :id")
  suspend fun deletePartyItemPrice(id: String, nowMs: Long = System.currentTimeMillis())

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
  @Query("SELECT * FROM party_reminders WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY remindAtMs ASC")
  fun observePartyReminders(userId: String, businessId: String): Flow<List<PartyReminderEntity>>

  @Query("SELECT * FROM party_reminders WHERE id = :id LIMIT 1")
  suspend fun getPartyReminderById(id: String): PartyReminderEntity?

  @Query("SELECT * FROM party_reminders WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPartyReminders(userId: String): List<PartyReminderEntity>

  @Upsert
  suspend fun upsertPartyReminder(reminder: PartyReminderEntity)

  @Query("UPDATE party_reminders SET syncStatus = :status WHERE id = :id")
  suspend fun markPartyReminderSyncStatus(id: String, status: String)

  @Query("UPDATE party_reminders SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE id = :id")
  suspend fun deletePartyReminder(id: String, nowMs: Long = System.currentTimeMillis())

  @Query("SELECT * FROM party_reminders WHERE deleted = 0 AND completed = 0 AND remindAtMs <= :nowMs ORDER BY remindAtMs ASC")
  suspend fun getDueReminders(nowMs: Long): List<PartyReminderEntity>

  @Query("SELECT * FROM items WHERE deleted = 0 AND itemType = 'PRODUCT' AND stockQtyMilli <= lowStockAlertMilli")
  suspend fun getLowStockItems(): List<ItemEntity>

  @Query("SELECT * FROM items WHERE deleted = 0 AND itemType = 'PRODUCT' AND expiryMs IS NOT NULL AND expiryMs <= :thresholdMs")
  suspend fun getExpiringItems(thresholdMs: Long): List<ItemEntity>

  // Voucher Sequences
  @Query("SELECT * FROM voucher_sequences WHERE userId = :userId AND businessId = :businessId AND deleted = 0")
  fun observeVoucherSequences(userId: String, businessId: String): Flow<List<VoucherSequenceEntity>>

  @Query("SELECT * FROM voucher_sequences WHERE id = :id LIMIT 1")
  suspend fun getVoucherSequence(id: String): VoucherSequenceEntity?

  @Query("SELECT * FROM voucher_sequences WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyVoucherSequences(userId: String): List<VoucherSequenceEntity>

  @Upsert
  suspend fun upsertVoucherSequence(seq: VoucherSequenceEntity)

  @Query("UPDATE voucher_sequences SET syncStatus = :status WHERE id = :id")
  suspend fun markVoucherSequenceSyncStatus(id: String, status: String)

  // Recurring Templates
  @Query("SELECT * FROM recurring_templates WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY nextRunMs ASC")
  fun observeRecurringTemplates(userId: String, businessId: String): Flow<List<RecurringTemplateEntity>>

  @Query("SELECT * FROM recurring_templates WHERE id = :id LIMIT 1")
  suspend fun getRecurringTemplateById(id: String): RecurringTemplateEntity?

  @Query("SELECT * FROM recurring_templates WHERE deleted = 0 AND active = 1 AND nextRunMs <= :nowMs")
  suspend fun getDueRecurringTemplates(nowMs: Long): List<RecurringTemplateEntity>

  @Query("SELECT * FROM recurring_templates WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyRecurringTemplates(userId: String): List<RecurringTemplateEntity>

  @Upsert
  suspend fun upsertRecurringTemplate(template: RecurringTemplateEntity)

  @Query("UPDATE recurring_templates SET syncStatus = :status WHERE id = :id")
  suspend fun markRecurringTemplateSyncStatus(id: String, status: String)

  // Staff Members
  @Query("SELECT * FROM staff_members WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY name ASC")
  fun observeStaffMembers(userId: String, businessId: String): Flow<List<StaffMemberEntity>>

  @Query("SELECT * FROM staff_members WHERE id = :id LIMIT 1")
  suspend fun getStaffMemberById(id: String): StaffMemberEntity?

  @Query("SELECT * FROM staff_members WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStaffMembers(userId: String): List<StaffMemberEntity>

  @Upsert
  suspend fun upsertStaffMember(staff: StaffMemberEntity)

  @Query("UPDATE staff_members SET syncStatus = :status WHERE id = :id")
  suspend fun markStaffMemberSyncStatus(id: String, status: String)

  // Audit Logs
  @Query("SELECT * FROM audit_logs WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY occurredAtMs DESC LIMIT 200")
  fun observeAuditLogs(userId: String, businessId: String): Flow<List<AuditLogEntity>>

  @Query("SELECT * FROM audit_logs WHERE id = :id LIMIT 1")
  suspend fun getAuditLogById(id: String): AuditLogEntity?

  @Query("SELECT * FROM audit_logs WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyAuditLogs(userId: String): List<AuditLogEntity>

  @Upsert
  suspend fun upsertAuditLog(log: AuditLogEntity)

  @Query("UPDATE audit_logs SET syncStatus = :status WHERE id = :id")
  suspend fun markAuditLogSyncStatus(id: String, status: String)

  // Staff Attendance & Payroll
  @Query("SELECT * FROM staff_attendance WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY dateKey DESC")
  fun observeStaffAttendance(userId: String, businessId: String): Flow<List<StaffAttendanceEntity>>

  @Query("SELECT * FROM staff_attendance WHERE staffId = :staffId AND dateKey = :dateKey AND deleted = 0 LIMIT 1")
  suspend fun getStaffAttendanceForDay(staffId: String, dateKey: String): StaffAttendanceEntity?

  @Upsert
  suspend fun upsertStaffAttendance(attendance: StaffAttendanceEntity)

  @Query("SELECT * FROM staff_attendance WHERE id = :id LIMIT 1")
  suspend fun getStaffAttendanceById(id: String): StaffAttendanceEntity?

  @Query("SELECT * FROM staff_attendance WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStaffAttendance(userId: String): List<StaffAttendanceEntity>

  @Query("UPDATE staff_attendance SET syncStatus = :status WHERE id = :id")
  suspend fun markStaffAttendanceSyncStatus(id: String, status: String)

  @Query("SELECT * FROM staff_salary_payments WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY paidAtMs DESC")
  fun observeStaffSalaryPayments(userId: String, businessId: String): Flow<List<StaffSalaryPaymentEntity>>

  @Upsert
  suspend fun upsertStaffSalaryPayment(entry: StaffSalaryPaymentEntity)

  @Query("SELECT * FROM staff_salary_payments WHERE id = :id LIMIT 1")
  suspend fun getStaffSalaryPaymentById(id: String): StaffSalaryPaymentEntity?

  @Query("SELECT * FROM staff_salary_payments WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStaffSalaryPayments(userId: String): List<StaffSalaryPaymentEntity>

  @Query("UPDATE staff_salary_payments SET syncStatus = :status WHERE id = :id")
  suspend fun markStaffSalaryPaymentSyncStatus(id: String, status: String)

  // Multiple Party Addresses
  @Query("SELECT * FROM party_addresses WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY isDefault DESC, label ASC")
  fun observePartyAddresses(userId: String, businessId: String): Flow<List<PartyAddressEntity>>

  @Query("SELECT * FROM party_addresses WHERE id = :id LIMIT 1")
  suspend fun getPartyAddressById(id: String): PartyAddressEntity?

  @Query("SELECT * FROM party_addresses WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPartyAddresses(userId: String): List<PartyAddressEntity>

  @Upsert
  suspend fun upsertPartyAddress(address: PartyAddressEntity)

  @Query("UPDATE party_addresses SET syncStatus = :status WHERE id = :id")
  suspend fun markPartyAddressSyncStatus(id: String, status: String)

  // Item Variants / Sub-items
  @Query("SELECT * FROM item_variants WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY variantName ASC")
  fun observeItemVariants(userId: String, businessId: String): Flow<List<ItemVariantEntity>>

  @Query("SELECT * FROM item_variants WHERE id = :id LIMIT 1")
  suspend fun getItemVariantById(id: String): ItemVariantEntity?

  @Query("SELECT * FROM item_variants WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemVariants(userId: String): List<ItemVariantEntity>

  @Upsert
  suspend fun upsertItemVariant(variant: ItemVariantEntity)

  @Query("UPDATE item_variants SET syncStatus = :status WHERE id = :id")
  suspend fun markItemVariantSyncStatus(id: String, status: String)

  // Multi-Batch Inventory (FEFO)
  @Query("SELECT * FROM item_batches WHERE userId = :userId AND businessId = :businessId AND deleted = 0 ORDER BY CASE WHEN expiryMs IS NULL THEN 1 ELSE 0 END ASC, expiryMs ASC, batchNo ASC")
  fun observeItemBatches(userId: String, businessId: String): Flow<List<ItemBatchEntity>>

  @Query("SELECT * FROM item_batches WHERE itemId = :itemId AND deleted = 0 ORDER BY CASE WHEN expiryMs IS NULL THEN 1 ELSE 0 END ASC, expiryMs ASC, batchNo ASC")
  suspend fun getItemBatchesFeFo(itemId: String): List<ItemBatchEntity>

  @Query("SELECT * FROM item_batches WHERE id = :id LIMIT 1")
  suspend fun getItemBatchById(id: String): ItemBatchEntity?

  @Query("SELECT * FROM item_batches WHERE itemId = :itemId AND batchNo = :batchNo AND deleted = 0 LIMIT 1")
  suspend fun getItemBatchByCode(itemId: String, batchNo: String): ItemBatchEntity?

  @Query("SELECT * FROM item_batches WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemBatches(userId: String): List<ItemBatchEntity>

  @Query("SELECT * FROM item_batches WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemBatchesForBusiness(businessId: String): List<ItemBatchEntity>

  @Query("SELECT * FROM item_batches WHERE businessId = :businessId AND deleted = 0 ORDER BY CASE WHEN expiryMs IS NULL THEN 1 ELSE 0 END ASC, expiryMs ASC, batchNo ASC")
  suspend fun getActiveBatchesForBusiness(businessId: String): List<ItemBatchEntity>

  @Upsert
  suspend fun upsertItemBatch(batch: ItemBatchEntity)

  @Query("UPDATE item_batches SET syncStatus = :status WHERE id = :id")
  suspend fun markItemBatchSyncStatus(id: String, status: String)

  @Query("UPDATE items SET categoryId = '', syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE categoryId = :categoryId AND deleted = 0")
  suspend fun clearCategoryFromItems(categoryId: String, nowMs: Long)

  @Query("UPDATE parties SET categoryId = '', syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE categoryId = :categoryId AND deleted = 0")
  suspend fun clearCategoryFromParties(categoryId: String, nowMs: Long)

  @Transaction
  suspend fun deleteCategoryAndClearRefsAtomically(category: CategoryEntity) {
    val now = System.currentTimeMillis()
    upsertCategory(
      category.copy(
        deleted = true,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    clearCategoryFromItems(category.id, now)
    clearCategoryFromParties(category.id, now)
  }

  @Query("UPDATE invoices SET status = 'CONVERTED', syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE id = :invoiceId AND deleted = 0 AND status != 'CANCELLED'")
  suspend fun markInvoiceConverted(invoiceId: String, nowMs: Long = System.currentTimeMillis())

  // Itemized Expense Lines
  @Query("SELECT * FROM expense_lines WHERE userId = :userId AND businessId = :businessId AND deleted = 0")
  fun observeExpenseLines(userId: String, businessId: String): Flow<List<ExpenseLineEntity>>

  @Query("SELECT * FROM expense_lines WHERE id = :id LIMIT 1")
  suspend fun getExpenseLineById(id: String): ExpenseLineEntity?

  @Query("SELECT * FROM expense_lines WHERE userId = :userId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyExpenseLines(userId: String): List<ExpenseLineEntity>

  @Upsert
  suspend fun upsertExpenseLine(line: ExpenseLineEntity)

  @Query("UPDATE expense_lines SET syncStatus = :status WHERE id = :id")
  suspend fun markExpenseLineSyncStatus(id: String, status: String)

  // Per-business dirty queries for multi-phone joined business sync
  @Query("SELECT * FROM categories WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyCategoriesForBusiness(businessId: String): List<CategoryEntity>

  @Query("SELECT * FROM godowns WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyGodownsForBusiness(businessId: String): List<GodownEntity>

  @Query("SELECT * FROM item_godown_stock WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemGodownStocksForBusiness(businessId: String): List<ItemGodownStockEntity>

  @Query("SELECT * FROM bank_accounts WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyBankAccountsForBusiness(businessId: String): List<BankAccountEntity>

  @Query("SELECT * FROM parties WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPartiesForBusiness(businessId: String): List<PartyEntity>

  @Query("SELECT * FROM items WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemsForBusiness(businessId: String): List<ItemEntity>

  @Query("SELECT * FROM item_serials WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemSerialsForBusiness(businessId: String): List<ItemSerialEntity>

  @Query("SELECT * FROM party_item_prices WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPartyItemPricesForBusiness(businessId: String): List<PartyItemPriceEntity>

  @Transaction
  @Query("SELECT * FROM invoices WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyInvoicesForBusiness(businessId: String): List<InvoiceWithLines>

  @Query("SELECT * FROM payments WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPaymentsForBusiness(businessId: String): List<PaymentEntity>

  @Query("SELECT * FROM expenses WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyExpensesForBusiness(businessId: String): List<ExpenseEntity>

  @Query("SELECT * FROM cash_bank_txns WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyCashBankTxnsForBusiness(businessId: String): List<CashBankTxnEntity>

  @Query("SELECT * FROM stock_movements WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStockMovementsForBusiness(businessId: String): List<StockMovementEntity>

  @Query("SELECT * FROM party_reminders WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPartyRemindersForBusiness(businessId: String): List<PartyReminderEntity>

  @Query("SELECT * FROM voucher_sequences WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyVoucherSequencesForBusiness(businessId: String): List<VoucherSequenceEntity>

  @Query("SELECT * FROM recurring_templates WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyRecurringTemplatesForBusiness(businessId: String): List<RecurringTemplateEntity>

  @Query("SELECT * FROM staff_members WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStaffMembersForBusiness(businessId: String): List<StaffMemberEntity>

  @Query("SELECT * FROM audit_logs WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyAuditLogsForBusiness(businessId: String): List<AuditLogEntity>

  @Query("SELECT * FROM staff_attendance WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStaffAttendanceForBusiness(businessId: String): List<StaffAttendanceEntity>

  @Query("SELECT * FROM staff_salary_payments WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyStaffSalaryPaymentsForBusiness(businessId: String): List<StaffSalaryPaymentEntity>

  @Query("SELECT * FROM party_addresses WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyPartyAddressesForBusiness(businessId: String): List<PartyAddressEntity>

  @Query("SELECT * FROM item_variants WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyItemVariantsForBusiness(businessId: String): List<ItemVariantEntity>

  @Query("SELECT * FROM expense_lines WHERE businessId = :businessId AND syncStatus != 'SYNCED'")
  suspend fun getDirtyExpenseLinesForBusiness(businessId: String): List<ExpenseLineEntity>

  @Query("UPDATE staff_attendance SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllStaffAttendanceForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE staff_salary_payments SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllStaffSalaryPaymentsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE party_addresses SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllPartyAddressesForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE item_variants SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllItemVariantsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE expense_lines SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllExpenseLinesForBusiness(businessId: String, nowMs: Long)

  private suspend fun applyStockDeltaForLines(
    invoice: InvoiceEntity,
    lines: List<InvoiceLineEntity>,
    signMultiplier: Int, // +1 normal apply, -1 reverse
    movementTypeOnOut: String,
    movementTypeOnIn: String,
    remarksPrefix: String,
    allowNegativeStock: Boolean,
    now: Long,
  ) {
    val vType = VoucherType.fromCode(invoice.voucherType)
    if (vType.stockImpact == 0) return
    val netDirection = vType.stockImpact * signMultiplier
    val targetGodownId = invoice.godownId
    for (line in lines) {
      if (line.itemId.isBlank()) continue
      val item = getItemById(line.itemId)
      if (item != null && item.itemType == "PRODUCT") {
        val totalLineQty = line.qtyMilli + line.freeQtyMilli
        val delta = netDirection.toLong() * totalLineQty
        val rawQty = item.stockQtyMilli + delta
        val newQty = if (allowNegativeStock) rawQty else rawQty.coerceAtLeast(0L)
        upsertItem(
          item.copy(
            stockQtyMilli = newQty,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
        if (line.variantId.isNotBlank()) {
          val variant = getItemVariantById(line.variantId)
          if (variant != null && !variant.deleted) {
            val rawVQty = variant.stockQtyMilli + delta
            val nextVQty = if (allowNegativeStock) rawVQty else rawVQty.coerceAtLeast(0L)
            upsertItemVariant(
              variant.copy(
                stockQtyMilli = nextVQty,
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
          }
        }
        // Multi-batch FEFO stock adjustment
        if (line.batchNo.isNotBlank()) {
          val existingBatch = getItemBatchByCode(item.id, line.batchNo)
          if (existingBatch != null) {
            val rawBQty = existingBatch.qtyMilli + delta
            val nextBQty = if (allowNegativeStock) rawBQty else rawBQty.coerceAtLeast(0L)
            upsertItemBatch(
              existingBatch.copy(
                qtyMilli = nextBQty,
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
          } else if (netDirection > 0) {
            upsertItemBatch(
              ItemBatchEntity(
                id = newId(),
                userId = invoice.userId,
                businessId = invoice.businessId,
                itemId = item.id,
                batchNo = line.batchNo,
                expiryMs = item.expiryMs,
                qtyMilli = totalLineQty,
                mrpPaise = item.mrpPaise,
                purchasePricePaise = line.ratePaise,
                salePricePaise = item.salePricePaise,
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
          }
        } else if (netDirection < 0) {
          // Auto-deduct via FEFO (earliest expiry first) when line omits explicit batch
          var remaining = totalLineQty
          val batches = getItemBatchesFeFo(item.id)
          for (b in batches) {
            if (remaining <= 0L) break
            if (b.qtyMilli <= 0L) continue
            val take = minOf(b.qtyMilli, remaining)
            upsertItemBatch(
              b.copy(
                qtyMilli = b.qtyMilli - take,
                syncStatus = SyncStatus.PENDING_UPSERT,
                clientUpdatedAtMs = now,
              )
            )
            remaining -= take
          }
        }
        val lineGodown = line.godownId.ifBlank { targetGodownId }
        if (lineGodown.isNotBlank()) {
          val gStock = getItemGodownStock(item.id, lineGodown)
          val rawGQty = (gStock?.qtyMilli ?: 0L) + delta
          val nextGQty = if (allowNegativeStock) rawGQty else rawGQty.coerceAtLeast(0L)
          upsertItemGodownStock(
            ItemGodownStockEntity(
              id = gStock?.id ?: newId(),
              userId = invoice.userId,
              businessId = invoice.businessId,
              itemId = item.id,
              godownId = lineGodown,
              qtyMilli = nextGQty,
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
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
            movementType = if (netDirection < 0) movementTypeOnOut else movementTypeOnIn,
            qtyDeltaMilli = delta,
            unitCostPaise = line.ratePaise,
            remarks = "$remarksPrefix ${invoice.invoiceNumber}",
            occurredAtMs = now,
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
            if (netDirection < 0) {
              // Stock leaving business -> mark SOLD (create row if manually entered)
              upsertItemSerial(
                (existingSn
                  ?: ItemSerialEntity(
                    id = newId(),
                    userId = invoice.userId,
                    businessId = invoice.businessId,
                    itemId = item.id,
                    godownId = lineGodown,
                    serialNo = sn,
                  ))
                  .copy(
                    status = "SOLD",
                    saleVoucherId = invoice.id,
                    syncStatus = SyncStatus.PENDING_UPSERT,
                    clientUpdatedAtMs = now,
                  )
              )
            } else {
              // Stock entering / restored
              if (existingSn != null && existingSn.saleVoucherId == invoice.id) {
                upsertItemSerial(
                  existingSn.copy(
                    status = "IN_STOCK",
                    saleVoucherId = "",
                    syncStatus = SyncStatus.PENDING_UPSERT,
                    clientUpdatedAtMs = now,
                  )
                )
              } else {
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
                    syncStatus = SyncStatus.PENDING_UPSERT,
                    clientUpdatedAtMs = now,
                  )
                )
              }
            }
          }
        }
      }
    }
  }

  @Transaction
  suspend fun createInvoiceAtomically(
    invoice: InvoiceEntity,
    lines: List<InvoiceLineEntity>,
    upfrontPayment: PaymentEntity?,
    redeemedLoyaltyPoints: Long = 0L,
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

    applyStockDeltaForLines(
      invoice = invoice,
      lines = lines,
      signMultiplier = +1,
      movementTypeOnOut = "SALE",
      movementTypeOnIn = "PURCHASE",
      remarksPrefix = vType.shortLabel,
      allowNegativeStock = business?.allowNegativeStock == true,
      now = now,
    )

    if (business != null && business.loyaltyEnabled && vType == VoucherType.SALES_INVOICE) {
      val party = getPartyById(invoice.partyId)
      if (party != null) {
        val redeemed = redeemedLoyaltyPoints.coerceIn(0L, party.loyaltyPoints)
        val earned =
          if (business.loyaltyPointsPer100Rs > 0) {
            (invoice.grandTotalPaise / 10_000L) * business.loyaltyPointsPer100Rs
          } else 0L
        val updatedPoints = (party.loyaltyPoints - redeemed + earned).coerceAtLeast(0L)
        if (updatedPoints != party.loyaltyPoints) {
          upsertParty(
            party.copy(
              loyaltyPoints = updatedPoints,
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

  @Transaction
  suspend fun updateInvoiceAtomically(
    oldInvoiceId: String,
    newInvoice: InvoiceEntity,
    newLines: List<InvoiceLineEntity>,
  ) {
    val existing = getInvoiceWithLines(oldInvoiceId) ?: return
    val oldInv = existing.invoice
    if (oldInv.status == "CANCELLED") return
    val now = System.currentTimeMillis()
    val business = getBusinessById(oldInv.businessId)
    val allowNeg = business?.allowNegativeStock == true

    // Reverse old stock impact
    applyStockDeltaForLines(
      invoice = oldInv,
      lines = existing.lines,
      signMultiplier = -1,
      movementTypeOnOut = "ADJUST_OUT",
      movementTypeOnIn = "ADJUST_IN",
      remarksPrefix = "Edit reverse",
      allowNegativeStock = allowNeg,
      now = now,
    )

    val preservedPaid = oldInv.paidPaise.coerceIn(0L, newInvoice.grandTotalPaise)
    val updatedStatus =
      when {
        newInvoice.grandTotalPaise == 0L || preservedPaid >= newInvoice.grandTotalPaise -> "PAID"
        preservedPaid > 0L -> "PARTIAL"
        else -> "UNPAID"
      }
    val finalInvoice =
      newInvoice.copy(
        id = oldInvoiceId,
        paidPaise = preservedPaid,
        status = updatedStatus,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    upsertInvoice(finalInvoice)
    deleteLinesForInvoice(oldInvoiceId)
    insertInvoiceLines(newLines.map { it.copy(invoiceId = oldInvoiceId) })

    // Apply new stock impact
    applyStockDeltaForLines(
      invoice = finalInvoice,
      lines = newLines,
      signMultiplier = +1,
      movementTypeOnOut = "SALE",
      movementTypeOnIn = "PURCHASE",
      remarksPrefix = "Edited",
      allowNegativeStock = allowNeg,
      now = now,
    )
  }

  private suspend fun applyPaymentToAccount(payment: PaymentEntity) {
    if (payment.chequeStatus != "CLEARED") return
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

  private suspend fun reversePaymentFromAccount(payment: PaymentEntity, reason: String) {
    if (payment.chequeStatus != "CLEARED") return
    if (payment.accountId.isBlank()) return
    val acc = getBankAccountById(payment.accountId) ?: return
    val reverseDelta = if (payment.direction == "IN") -payment.amountPaise else payment.amountPaise
    val now = System.currentTimeMillis()
    upsertBankAccount(
      acc.copy(
        currentBalancePaise = acc.currentBalancePaise + reverseDelta,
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
        txnType = if (reverseDelta >= 0L) "ADD" else "REDUCE",
        amountPaise = payment.amountPaise,
        voucherId = payment.invoiceId ?: payment.id,
        notes = reason.take(200),
        txnDateMs = now,
      )
    )
  }

  @Transaction
  suspend fun recordPaymentAtomically(payment: PaymentEntity) {
    upsertPayment(payment)
    if (payment.chequeStatus != "CLEARED") return
    applyPaymentToAccount(payment)
    val invId = payment.invoiceId
    if (!invId.isNullOrBlank()) {
      applyPaymentAmountToInvoice(invId, payment.direction, payment.amountPaise + payment.discountPaise)
    }
  }

  private suspend fun applyPaymentAmountToInvoice(invoiceId: String, direction: String, amountPaise: Long) {
    val existingInv = getInvoiceWithLines(invoiceId)?.invoice ?: return
    if (existingInv.status == "CANCELLED") return
    val matchesDirection =
      (direction == "IN" && existingInv.voucherType in listOf("SALES_INVOICE", "DEBIT_NOTE")) ||
        (direction == "OUT" && existingInv.voucherType in listOf("PURCHASE", "CREDIT_NOTE"))
    if (matchesDirection) {
      val newPaid = (existingInv.paidPaise + amountPaise).coerceIn(0L, existingInv.grandTotalPaise)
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

  @Transaction
  suspend fun updateChequeStatusAtomically(paymentId: String, newStatus: String) {
    val existing = getPaymentById(paymentId) ?: return
    if (existing.chequeStatus == newStatus) return
    val now = System.currentTimeMillis()
    val updated =
      existing.copy(
        chequeStatus = newStatus,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    upsertPayment(updated)
    if (existing.chequeStatus == "PENDING" && newStatus == "CLEARED") {
      applyPaymentToAccount(updated)
      val invId = existing.invoiceId
      if (!invId.isNullOrBlank()) {
        applyPaymentAmountToInvoice(invId, existing.direction, existing.amountPaise + existing.discountPaise)
      }
    } else if (existing.chequeStatus == "CLEARED" && newStatus == "BOUNCED") {
      reversePaymentFromAccount(existing, "Cheque bounced: ${existing.referenceNo.ifBlank { existing.partyName }}")
      val invId = existing.invoiceId
      if (!invId.isNullOrBlank()) {
        applyPaymentAmountToInvoice(invId, existing.direction, -(existing.amountPaise + existing.discountPaise))
      }
    }
  }

  @Transaction
  suspend fun deletePaymentAtomically(paymentId: String) {
    val existing = getPaymentById(paymentId) ?: return
    if (existing.deleted) return
    val now = System.currentTimeMillis()
    upsertPayment(
      existing.copy(
        deleted = true,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    if (existing.chequeStatus == "CLEARED") {
      reversePaymentFromAccount(existing, "Payment deleted: ${existing.receiptNumber.ifBlank { existing.partyName }}")
      val invId = existing.invoiceId
      if (!invId.isNullOrBlank()) {
        applyPaymentAmountToInvoice(invId, existing.direction, -(existing.amountPaise + existing.discountPaise))
      }
    }
  }

  @Transaction
  suspend fun updatePaymentAtomically(oldPayment: PaymentEntity, updatedPayment: PaymentEntity) {
    val now = System.currentTimeMillis()
    if (oldPayment.chequeStatus == "CLEARED") {
      reversePaymentFromAccount(oldPayment, "Payment edited: ${oldPayment.receiptNumber.ifBlank { oldPayment.partyName }}")
      val oldInvId = oldPayment.invoiceId
      if (!oldInvId.isNullOrBlank()) {
        applyPaymentAmountToInvoice(oldInvId, oldPayment.direction, -(oldPayment.amountPaise + oldPayment.discountPaise))
      }
    }
    val next = updatedPayment.copy(syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now)
    upsertPayment(next)
    if (next.chequeStatus == "CLEARED") {
      applyPaymentToAccount(next)
      val newInvId = next.invoiceId
      if (!newInvId.isNullOrBlank()) {
        applyPaymentAmountToInvoice(newInvId, next.direction, next.amountPaise + next.discountPaise)
      }
    }
  }

  @Transaction
  suspend fun recordMultiInvoicePaymentAtomically(
    payment: PaymentEntity,
    allocations: List<PaymentAllocationInput>,
  ) {
    upsertPayment(payment)
    if (payment.chequeStatus != "CLEARED") return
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
    val business = getBusinessById(inv.businessId)
    upsertInvoice(
      inv.copy(
        status = "CANCELLED",
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    applyStockDeltaForLines(
      invoice = inv,
      lines = withLines.lines,
      signMultiplier = -1,
      movementTypeOnOut = "CANCEL_RESTORE",
      movementTypeOnIn = "CANCEL_RESTORE",
      remarksPrefix = "Cancelled",
      allowNegativeStock = business?.allowNegativeStock == true,
      now = now,
    )
    // Reverse directly linked non-deleted payments & bank balances
    val linkedPayments = getPaymentsForInvoice(invoiceId).filter { !it.deleted }
    for (pay in linkedPayments) {
      reversePaymentFromAccount(pay, "Cancelled ${inv.invoiceNumber}")
      upsertPayment(
        pay.copy(
          deleted = true,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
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
    val business = getBusinessById(inv.businessId)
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
    applyStockDeltaForLines(
      invoice = inv,
      lines = withLines.lines,
      signMultiplier = +1,
      movementTypeOnOut = "RECOVER",
      movementTypeOnIn = "RECOVER",
      remarksPrefix = "Recovered",
      allowNegativeStock = business?.allowNegativeStock == true,
      now = now,
    )
    // Restore only linked payments that were soft-deleted alongside this invoice
    val linkedPayments = getPaymentsForInvoice(invoiceId).filter { pay ->
      pay.deleted && kotlin.math.abs(pay.clientUpdatedAtMs - inv.clientUpdatedAtMs) <= 5_000L
    }
    for (pay in linkedPayments) {
      val restoredPay =
        pay.copy(
          deleted = false,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      upsertPayment(restoredPay)
      applyPaymentToAccount(restoredPay)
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
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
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
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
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
  suspend fun deleteCashBankTxnAtomically(txnId: String) {
    val existing = getCashBankTxnById(txnId) ?: return
    if (existing.deleted) return
    val now = System.currentTimeMillis()
    upsertCashBankTxn(
      existing.copy(
        deleted = true,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    val acc = getBankAccountById(existing.accountId)
    if (acc != null) {
      val reverseDelta =
        when (existing.txnType) {
          "ADD", "PAYMENT_IN" -> -existing.amountPaise
          "REDUCE", "PAYMENT_OUT", "EXPENSE", "TRANSFER" -> existing.amountPaise
          else -> 0L
        }
      upsertBankAccount(
        acc.copy(
          currentBalancePaise = acc.currentBalancePaise + reverseDelta,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
    }
    if (existing.txnType == "TRANSFER" && existing.counterAccountId.isNotBlank()) {
      val dest = getBankAccountById(existing.counterAccountId)
      if (dest != null) {
        upsertBankAccount(
          dest.copy(
            currentBalancePaise = dest.currentBalancePaise - existing.amountPaise,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
    }
  }

  @Transaction
  suspend fun updateCashBankTxnAtomically(oldTxn: CashBankTxnEntity, newAmountPaise: Long, newNotes: String) {
    if (oldTxn.deleted || newAmountPaise <= 0L) return
    val now = System.currentTimeMillis()
    val deltaPaise = newAmountPaise - oldTxn.amountPaise
    if (deltaPaise != 0L) {
      val acc = getBankAccountById(oldTxn.accountId)
      if (acc != null) {
        val accDelta =
          when (oldTxn.txnType) {
            "ADD", "PAYMENT_IN" -> deltaPaise
            "REDUCE", "PAYMENT_OUT", "EXPENSE", "TRANSFER" -> -deltaPaise
            else -> 0L
          }
        upsertBankAccount(
          acc.copy(
            currentBalancePaise = acc.currentBalancePaise + accDelta,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
      if (oldTxn.txnType == "TRANSFER" && oldTxn.counterAccountId.isNotBlank()) {
        getBankAccountById(oldTxn.counterAccountId)?.let { dest ->
          upsertBankAccount(
            dest.copy(
              currentBalancePaise = dest.currentBalancePaise + deltaPaise,
              syncStatus = SyncStatus.PENDING_UPSERT,
              clientUpdatedAtMs = now,
            )
          )
        }
      }
    }
    upsertCashBankTxn(
      oldTxn.copy(
        amountPaise = newAmountPaise,
        notes = newNotes.trim().take(300),
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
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
  suspend fun deleteExpenseAtomically(expenseId: String) {
    val existing = getExpenseById(expenseId) ?: return
    if (existing.deleted) return
    val now = System.currentTimeMillis()
    upsertExpense(
      existing.copy(
        deleted = true,
        syncStatus = SyncStatus.PENDING_UPSERT,
        clientUpdatedAtMs = now,
      )
    )
    if (existing.accountId.isNotBlank()) {
      val acc = getBankAccountById(existing.accountId)
      if (acc != null) {
        upsertBankAccount(
          acc.copy(
            currentBalancePaise = acc.currentBalancePaise + existing.amountPaise,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
        upsertCashBankTxn(
          CashBankTxnEntity(
            id = newId(),
            userId = existing.userId,
            businessId = existing.businessId,
            accountId = acc.id,
            txnType = "ADD",
            amountPaise = existing.amountPaise,
            voucherId = existing.id,
            notes = "Expense reversed: ${existing.expenseNumber}".take(200),
            txnDateMs = now,
          )
        )
      }
    }
  }

  @Query("UPDATE cash_bank_txns SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE voucherId = :voucherId AND txnType = 'EXPENSE' AND deleted = 0")
  suspend fun softDeleteCashBankTxnsForExpense(voucherId: String, nowMs: Long)

  @Transaction
  suspend fun updateExpenseAtomically(oldExpense: ExpenseEntity, updatedExpense: ExpenseEntity) {
    val now = System.currentTimeMillis()
    if (oldExpense.accountId.isNotBlank()) {
      getBankAccountById(oldExpense.accountId)?.let { oldAcc ->
        upsertBankAccount(
          oldAcc.copy(
            currentBalancePaise = oldAcc.currentBalancePaise + oldExpense.amountPaise,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
    }
    softDeleteCashBankTxnsForExpense(oldExpense.id, now)
    val next = updatedExpense.copy(syncStatus = SyncStatus.PENDING_UPSERT, clientUpdatedAtMs = now)
    upsertExpense(next)
    if (next.accountId.isNotBlank()) {
      getBankAccountById(next.accountId)?.let { newAcc ->
        upsertBankAccount(
          newAcc.copy(
            currentBalancePaise = newAcc.currentBalancePaise - next.amountPaise,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
        upsertCashBankTxn(
          CashBankTxnEntity(
            id = newId(),
            userId = next.userId,
            businessId = next.businessId,
            accountId = newAcc.id,
            txnType = "EXPENSE",
            amountPaise = next.amountPaise,
            voucherId = next.id,
            notes = "${next.categoryName}: ${next.notes}".take(200),
            txnDateMs = next.expenseDateMs,
            syncStatus = SyncStatus.PENDING_UPSERT,
            clientUpdatedAtMs = now,
          )
        )
      }
    }
  }

  @Query("UPDATE invoices SET deleted = 1, deletedAtMs = :nowMs, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllInvoicesForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE payments SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllPaymentsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE expenses SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllExpensesForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE cash_bank_txns SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllCashBankTxnsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE stock_movements SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllStockMovementsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE parties SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllPartiesForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE items SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllItemsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE categories SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllCategoriesForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE godowns SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllGodownsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE bank_accounts SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllBankAccountsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE recurring_templates SET deleted = 1, active = 0, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllRecurringForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE item_serials SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllSerialsForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE party_item_prices SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllPartyItemPricesForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE item_godown_stock SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllGodownStockForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE party_reminders SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllRemindersForBusiness(businessId: String, nowMs: Long)

  @Query("UPDATE item_batches SET deleted = 1, syncStatus = 'PENDING_UPSERT', clientUpdatedAtMs = :nowMs WHERE businessId = :businessId AND deleted = 0")
  suspend fun softDeleteAllItemBatchesForBusiness(businessId: String, nowMs: Long)

  @Transaction
  suspend fun resetBusinessOperationalDataAtomically(businessId: String) {
    val now = System.currentTimeMillis()
    softDeleteAllInvoicesForBusiness(businessId, now)
    softDeleteAllPaymentsForBusiness(businessId, now)
    softDeleteAllExpensesForBusiness(businessId, now)
    softDeleteAllCashBankTxnsForBusiness(businessId, now)
    softDeleteAllStockMovementsForBusiness(businessId, now)
    softDeleteAllPartiesForBusiness(businessId, now)
    softDeleteAllItemsForBusiness(businessId, now)
    softDeleteAllCategoriesForBusiness(businessId, now)
    softDeleteAllGodownsForBusiness(businessId, now)
    softDeleteAllBankAccountsForBusiness(businessId, now)
    softDeleteAllRecurringForBusiness(businessId, now)
    softDeleteAllSerialsForBusiness(businessId, now)
    softDeleteAllPartyItemPricesForBusiness(businessId, now)
    softDeleteAllGodownStockForBusiness(businessId, now)
    softDeleteAllRemindersForBusiness(businessId, now)
    softDeleteAllStaffAttendanceForBusiness(businessId, now)
    softDeleteAllStaffSalaryPaymentsForBusiness(businessId, now)
    softDeleteAllPartyAddressesForBusiness(businessId, now)
    softDeleteAllItemVariantsForBusiness(businessId, now)
    softDeleteAllItemBatchesForBusiness(businessId, now)
    softDeleteAllExpenseLinesForBusiness(businessId, now)
    val biz = getBusinessById(businessId)
    if (biz != null) {
      upsertBusiness(
        biz.copy(
          nextInvoiceNumber = 1L,
          lastResetAtMs = now,
          syncStatus = SyncStatus.PENDING_UPSERT,
          clientUpdatedAtMs = now,
        )
      )
    }
  }

  @Query("DELETE FROM invoice_lines WHERE invoiceId IN (SELECT id FROM invoices WHERE businessId = :businessId)")
  suspend fun hardDeleteInvoiceLinesForBusiness(businessId: String)

  @Query("DELETE FROM invoices WHERE businessId = :businessId")
  suspend fun hardDeleteInvoicesForBusiness(businessId: String)

  @Query("DELETE FROM payments WHERE businessId = :businessId")
  suspend fun hardDeletePaymentsForBusiness(businessId: String)

  @Query("DELETE FROM expense_lines WHERE businessId = :businessId")
  suspend fun hardDeleteExpenseLinesForBusiness(businessId: String)

  @Query("DELETE FROM expenses WHERE businessId = :businessId")
  suspend fun hardDeleteExpensesForBusiness(businessId: String)

  @Query("DELETE FROM cash_bank_txns WHERE businessId = :businessId")
  suspend fun hardDeleteCashBankTxnsForBusiness(businessId: String)

  @Query("DELETE FROM bank_accounts WHERE businessId = :businessId")
  suspend fun hardDeleteBankAccountsForBusiness(businessId: String)

  @Query("DELETE FROM item_godown_stock WHERE businessId = :businessId")
  suspend fun hardDeleteGodownStockForBusiness(businessId: String)

  @Query("DELETE FROM stock_movements WHERE businessId = :businessId")
  suspend fun hardDeleteStockMovementsForBusiness(businessId: String)

  @Query("DELETE FROM item_serials WHERE businessId = :businessId")
  suspend fun hardDeleteItemSerialsForBusiness(businessId: String)

  @Query("DELETE FROM item_batches WHERE businessId = :businessId")
  suspend fun hardDeleteItemBatchesForBusiness(businessId: String)

  @Query("DELETE FROM item_variants WHERE businessId = :businessId")
  suspend fun hardDeleteItemVariantsForBusiness(businessId: String)

  @Query("DELETE FROM party_item_prices WHERE businessId = :businessId")
  suspend fun hardDeletePartyItemPricesForBusiness(businessId: String)

  @Query("DELETE FROM party_addresses WHERE businessId = :businessId")
  suspend fun hardDeletePartyAddressesForBusiness(businessId: String)

  @Query("DELETE FROM party_reminders WHERE businessId = :businessId")
  suspend fun hardDeletePartyRemindersForBusiness(businessId: String)

  @Query("DELETE FROM parties WHERE businessId = :businessId")
  suspend fun hardDeletePartiesForBusiness(businessId: String)

  @Query("DELETE FROM items WHERE businessId = :businessId")
  suspend fun hardDeleteItemsForBusiness(businessId: String)

  @Query("DELETE FROM categories WHERE businessId = :businessId")
  suspend fun hardDeleteCategoriesForBusiness(businessId: String)

  @Query("DELETE FROM godowns WHERE businessId = :businessId")
  suspend fun hardDeleteGodownsForBusiness(businessId: String)

  @Query("DELETE FROM voucher_sequences WHERE businessId = :businessId")
  suspend fun hardDeleteVoucherSequencesForBusiness(businessId: String)

  @Query("DELETE FROM recurring_templates WHERE businessId = :businessId")
  suspend fun hardDeleteRecurringTemplatesForBusiness(businessId: String)

  @Query("DELETE FROM staff_attendance WHERE businessId = :businessId")
  suspend fun hardDeleteStaffAttendanceForBusiness(businessId: String)

  @Query("DELETE FROM staff_salary_payments WHERE businessId = :businessId")
  suspend fun hardDeleteStaffSalaryPaymentsForBusiness(businessId: String)

  @Query("DELETE FROM staff_members WHERE businessId = :businessId")
  suspend fun hardDeleteStaffMembersForBusiness(businessId: String)

  @Query("DELETE FROM audit_logs WHERE businessId = :businessId")
  suspend fun hardDeleteAuditLogsForBusiness(businessId: String)

  @Query("DELETE FROM businesses WHERE id = :businessId")
  suspend fun hardDeleteBusinessRow(businessId: String)

  @Transaction
  suspend fun deleteBusinessPermanentlyAtomically(businessId: String) {
    hardDeleteInvoiceLinesForBusiness(businessId)
    hardDeleteInvoicesForBusiness(businessId)
    hardDeletePaymentsForBusiness(businessId)
    hardDeleteExpenseLinesForBusiness(businessId)
    hardDeleteExpensesForBusiness(businessId)
    hardDeleteCashBankTxnsForBusiness(businessId)
    hardDeleteBankAccountsForBusiness(businessId)
    hardDeleteGodownStockForBusiness(businessId)
    hardDeleteStockMovementsForBusiness(businessId)
    hardDeleteItemSerialsForBusiness(businessId)
    hardDeleteItemBatchesForBusiness(businessId)
    hardDeleteItemVariantsForBusiness(businessId)
    hardDeletePartyItemPricesForBusiness(businessId)
    hardDeletePartyAddressesForBusiness(businessId)
    hardDeletePartyRemindersForBusiness(businessId)
    hardDeletePartiesForBusiness(businessId)
    hardDeleteItemsForBusiness(businessId)
    hardDeleteCategoriesForBusiness(businessId)
    hardDeleteGodownsForBusiness(businessId)
    hardDeleteVoucherSequencesForBusiness(businessId)
    hardDeleteRecurringTemplatesForBusiness(businessId)
    hardDeleteStaffAttendanceForBusiness(businessId)
    hardDeleteStaffSalaryPaymentsForBusiness(businessId)
    hardDeleteStaffMembersForBusiness(businessId)
    hardDeleteAuditLogsForBusiness(businessId)
    hardDeleteBusinessRow(businessId)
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
