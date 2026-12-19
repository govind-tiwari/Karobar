package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    BusinessEntity::class,
    PartyEntity::class,
    ItemEntity::class,
    InvoiceEntity::class,
    InvoiceLineEntity::class,
    PaymentEntity::class,
    CategoryEntity::class,
    GodownEntity::class,
    ItemGodownStockEntity::class,
    StockMovementEntity::class,
    ItemSerialEntity::class,
    PartyItemPriceEntity::class,
    BankAccountEntity::class,
    CashBankTxnEntity::class,
    ExpenseEntity::class,
    PartyReminderEntity::class,
    VoucherSequenceEntity::class,
    RecurringTemplateEntity::class,
    StaffMemberEntity::class,
    AuditLogEntity::class,
    StaffAttendanceEntity::class,
    StaffSalaryPaymentEntity::class,
    PartyAddressEntity::class,
    ItemVariantEntity::class,
    ExpenseLineEntity::class,
    JoinedBusinessEntity::class,
    ItemBatchEntity::class,
  ],
  version = 9,
  exportSchema = false,
)
abstract class LekhaDatabase : RoomDatabase() {
  abstract fun lekhaDao(): LekhaDao

  companion object {
    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE businesses ADD COLUMN logoPath TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE businesses ADD COLUMN signaturePath TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE businesses ADD COLUMN fyStartMonth INTEGER NOT NULL DEFAULT 4")
          db.execSQL("ALTER TABLE businesses ADD COLUMN gstRegType TEXT NOT NULL DEFAULT 'REGULAR'")
          db.execSQL("ALTER TABLE businesses ADD COLUMN isGodownEnabled INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE businesses ADD COLUMN selectedThemeId TEXT NOT NULL DEFAULT 'MODERN'")
          db.execSQL("ALTER TABLE businesses ADD COLUMN themeColorHex TEXT NOT NULL DEFAULT '#1E3A5F'")
          db.execSQL("ALTER TABLE businesses ADD COLUMN loyaltyEnabled INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE businesses ADD COLUMN loyaltyPointsPer100Rs INTEGER NOT NULL DEFAULT 1")

          db.execSQL("ALTER TABLE parties ADD COLUMN pan TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE parties ADD COLUMN creditPeriodDays INTEGER NOT NULL DEFAULT 15")
          db.execSQL("ALTER TABLE parties ADD COLUMN categoryId TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE parties ADD COLUMN shippingAddress TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE parties ADD COLUMN loyaltyPoints INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE parties ADD COLUMN dobMs INTEGER")
          db.execSQL("ALTER TABLE parties ADD COLUMN notes TEXT NOT NULL DEFAULT ''")

          db.execSQL("ALTER TABLE items ADD COLUMN categoryId TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE items ADD COLUMN mrpPaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE items ADD COLUMN wholesalePricePaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE items ADD COLUMN wholesaleMinQtyMilli INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE items ADD COLUMN cessRateBps INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE items ADD COLUMN barcodeValue TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE items ADD COLUMN altUnit TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE items ADD COLUMN altUnitConversionMilli INTEGER NOT NULL DEFAULT 1000")
          db.execSQL("ALTER TABLE items ADD COLUMN batchNo TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE items ADD COLUMN expiryMs INTEGER")
          db.execSQL("ALTER TABLE items ADD COLUMN serialTracking INTEGER NOT NULL DEFAULT 0")

          db.execSQL("ALTER TABLE invoices ADD COLUMN voucherType TEXT NOT NULL DEFAULT 'SALES_INVOICE'")
          db.execSQL("ALTER TABLE invoices ADD COLUMN sourceVoucherId TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN tdsPaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE invoices ADD COLUMN tcsPaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE invoices ADD COLUMN taxSourceName TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN cessPaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE invoices ADD COLUMN currencyCode TEXT NOT NULL DEFAULT 'INR'")
          db.execSQL("ALTER TABLE invoices ADD COLUMN exchangeRateMicros INTEGER NOT NULL DEFAULT 1000000")
          db.execSQL("ALTER TABLE invoices ADD COLUMN godownId TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN deletedAtMs INTEGER")

          db.execSQL("ALTER TABLE invoice_lines ADD COLUMN cessPaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE invoice_lines ADD COLUMN freeQtyMilli INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE invoice_lines ADD COLUMN batchNo TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoice_lines ADD COLUMN serialNumbersJson TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoice_lines ADD COLUMN godownId TEXT NOT NULL DEFAULT ''")

          db.execSQL("ALTER TABLE payments ADD COLUMN tdsPaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE payments ADD COLUMN accountId TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE payments ADD COLUMN allocationsJson TEXT NOT NULL DEFAULT ''")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `categories` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `name` TEXT NOT NULL, `categoryType` TEXT NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_businessId` ON `categories` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_userId` ON `categories` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `godowns` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `name` TEXT NOT NULL, `address` TEXT NOT NULL, `isDefault` INTEGER NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_godowns_businessId` ON `godowns` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_godowns_userId` ON `godowns` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `item_godown_stock` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `itemId` TEXT NOT NULL, `godownId` TEXT NOT NULL, `qtyMilli` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_godown_stock_businessId` ON `item_godown_stock` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_godown_stock_itemId` ON `item_godown_stock` (`itemId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_godown_stock_godownId` ON `item_godown_stock` (`godownId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `stock_movements` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `itemId` TEXT NOT NULL, `godownId` TEXT NOT NULL, `destGodownId` TEXT NOT NULL,
              `voucherId` TEXT NOT NULL, `movementType` TEXT NOT NULL, `qtyDeltaMilli` INTEGER NOT NULL,
              `unitCostPaise` INTEGER NOT NULL, `remarks` TEXT NOT NULL, `occurredAtMs` INTEGER NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_businessId` ON `stock_movements` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_itemId` ON `stock_movements` (`itemId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_userId` ON `stock_movements` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `item_serials` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `itemId` TEXT NOT NULL, `godownId` TEXT NOT NULL, `serialNo` TEXT NOT NULL,
              `status` TEXT NOT NULL, `purchaseVoucherId` TEXT NOT NULL, `saleVoucherId` TEXT NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_serials_businessId` ON `item_serials` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_serials_itemId` ON `item_serials` (`itemId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `party_item_prices` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `partyId` TEXT NOT NULL, `itemId` TEXT NOT NULL, `customPricePaise` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_item_prices_businessId` ON `party_item_prices` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_item_prices_partyId` ON `party_item_prices` (`partyId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_item_prices_itemId` ON `party_item_prices` (`itemId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bank_accounts` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `accountType` TEXT NOT NULL, `aliasName` TEXT NOT NULL, `accountNoMasked` TEXT NOT NULL,
              `ifsc` TEXT NOT NULL, `bankName` TEXT NOT NULL, `branchName` TEXT NOT NULL,
              `upiId` TEXT NOT NULL, `openingBalancePaise` INTEGER NOT NULL, `currentBalancePaise` INTEGER NOT NULL,
              `isDefault` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL,
              `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_accounts_businessId` ON `bank_accounts` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_accounts_userId` ON `bank_accounts` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cash_bank_txns` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `accountId` TEXT NOT NULL, `counterAccountId` TEXT NOT NULL, `txnType` TEXT NOT NULL,
              `amountPaise` INTEGER NOT NULL, `voucherId` TEXT NOT NULL, `notes` TEXT NOT NULL,
              `txnDateMs` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL,
              `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_bank_txns_businessId` ON `cash_bank_txns` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_bank_txns_accountId` ON `cash_bank_txns` (`accountId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_bank_txns_userId` ON `cash_bank_txns` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `expenses` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `expenseNumber` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `categoryName` TEXT NOT NULL,
              `partyId` TEXT NOT NULL, `partyName` TEXT NOT NULL, `paymentMode` TEXT NOT NULL,
              `accountId` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `gstPaise` INTEGER NOT NULL,
              `gstRateBps` Int NOT NULL DEFAULT 0, `notes` TEXT NOT NULL, `expenseDateMs` INTEGER NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent().replace("Int NOT NULL", "INTEGER NOT NULL")
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_businessId` ON `expenses` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_userId` ON `expenses` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `party_reminders` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `partyId` TEXT NOT NULL, `partyName` TEXT NOT NULL, `title` TEXT NOT NULL,
              `notes` TEXT NOT NULL, `remindAtMs` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_reminders_businessId` ON `party_reminders` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_reminders_partyId` ON `party_reminders` (`partyId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `voucher_sequences` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `voucherType` TEXT NOT NULL, `fiscalYear` TEXT NOT NULL, `prefix` TEXT NOT NULL,
              `nextSeq` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_voucher_sequences_businessId` ON `voucher_sequences` (`businessId`)")
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE businesses ADD COLUMN allowNegativeStock INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE businesses ADD COLUMN pinHash TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE businesses ADD COLUMN referralCode TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE businesses ADD COLUMN referredByCode TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE businesses ADD COLUMN lastResetAtMs INTEGER")

          db.execSQL("ALTER TABLE parties ADD COLUMN contactPerson TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE parties ADD COLUMN customFieldsJson TEXT NOT NULL DEFAULT ''")

          db.execSQL("ALTER TABLE items ADD COLUMN imageUri TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE items ADD COLUMN purchaseTaxInclusive INTEGER NOT NULL DEFAULT 0")

          db.execSQL("ALTER TABLE invoices ADD COLUMN shippingAddress TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN poNumber TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN ewayBillNo TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN vehicleNo TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN transporterName TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN transportDistanceKm INTEGER NOT NULL DEFAULT 0")

          db.execSQL("ALTER TABLE payments ADD COLUMN chequeStatus TEXT NOT NULL DEFAULT 'CLEARED'")
          db.execSQL("ALTER TABLE payments ADD COLUMN chequeDateMs INTEGER")
          db.execSQL("ALTER TABLE payments ADD COLUMN bankName TEXT NOT NULL DEFAULT ''")

          for (tbl in listOf("item_godown_stock", "item_serials", "party_item_prices", "party_reminders", "voucher_sequences")) {
            db.execSQL("ALTER TABLE `$tbl` ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `$tbl` ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING_UPSERT'")
            db.execSQL("ALTER TABLE `$tbl` ADD COLUMN clientUpdatedAtMs INTEGER NOT NULL DEFAULT 0")
          }

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `recurring_templates` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `title` TEXT NOT NULL, `partyId` TEXT NOT NULL, `partyName` TEXT NOT NULL,
              `voucherType` TEXT NOT NULL, `frequency` TEXT NOT NULL, `intervalCount` INTEGER NOT NULL,
              `nextRunMs` INTEGER NOT NULL, `lastRunMs` INTEGER, `active` INTEGER NOT NULL,
              `linesJson` TEXT NOT NULL, `notes` TEXT NOT NULL, `autoSendReminder` INTEGER NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_templates_businessId` ON `recurring_templates` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_templates_userId` ON `recurring_templates` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `staff_members` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `role` TEXT NOT NULL,
              `pinHash` TEXT NOT NULL, `active` INTEGER NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_members_businessId` ON `staff_members` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_members_userId` ON `staff_members` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `audit_logs` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `staffId` TEXT NOT NULL, `staffName` TEXT NOT NULL, `action` TEXT NOT NULL,
              `entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `summary` TEXT NOT NULL,
              `occurredAtMs` INTEGER NOT NULL, `deleted` INTEGER NOT NULL,
              `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_businessId` ON `audit_logs` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_logs_userId` ON `audit_logs` (`userId`)")
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE payments ADD COLUMN discountPaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE staff_members ADD COLUMN dailyRatePaise INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE staff_members ADD COLUMN salaryCycle TEXT NOT NULL DEFAULT 'MONTHLY'")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `staff_attendance` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `staffId` TEXT NOT NULL, `staffName` TEXT NOT NULL, `dateKey` TEXT NOT NULL,
              `status` TEXT NOT NULL, `overtimeMinutes` INTEGER NOT NULL, `overtimePayPaise` INTEGER NOT NULL,
              `notes` TEXT NOT NULL, `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL,
              `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_attendance_businessId` ON `staff_attendance` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_attendance_staffId` ON `staff_attendance` (`staffId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_attendance_userId` ON `staff_attendance` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `staff_salary_payments` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `staffId` TEXT NOT NULL, `staffName` TEXT NOT NULL, `monthKey` TEXT NOT NULL,
              `entryType` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `paymentMode` TEXT NOT NULL,
              `accountId` TEXT NOT NULL, `paidAtMs` INTEGER NOT NULL, `notes` TEXT NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_salary_payments_businessId` ON `staff_salary_payments` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_salary_payments_staffId` ON `staff_salary_payments` (`staffId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_salary_payments_userId` ON `staff_salary_payments` (`userId`)")
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE invoices ADD COLUMN createdByStaffId TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN createdByStaffName TEXT NOT NULL DEFAULT ''")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `party_addresses` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `partyId` TEXT NOT NULL, `label` TEXT NOT NULL, `addressLine` TEXT NOT NULL,
              `city` TEXT NOT NULL, `stateCode` TEXT NOT NULL, `pincode` TEXT NOT NULL,
              `isDefault` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL,
              `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_addresses_businessId` ON `party_addresses` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_addresses_partyId` ON `party_addresses` (`partyId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_addresses_userId` ON `party_addresses` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `item_variants` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `itemId` TEXT NOT NULL, `variantName` TEXT NOT NULL, `sku` TEXT NOT NULL,
              `barcodeValue` TEXT NOT NULL, `salePricePaise` INTEGER NOT NULL, `purchasePricePaise` INTEGER NOT NULL,
              `stockQtyMilli` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL,
              `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_variants_businessId` ON `item_variants` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_variants_itemId` ON `item_variants` (`itemId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_variants_userId` ON `item_variants` (`userId`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `expense_lines` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `expenseId` TEXT NOT NULL, `itemName` TEXT NOT NULL, `qtyMilli` INTEGER NOT NULL,
              `ratePaise` INTEGER NOT NULL, `taxRateBps` INTEGER NOT NULL, `amountPaise` INTEGER NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_lines_businessId` ON `expense_lines` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_lines_expenseId` ON `expense_lines` (`expenseId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_lines_userId` ON `expense_lines` (`userId`)")
        }
      }

    val MIGRATION_5_6 =
      object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE businesses ADD COLUMN customFieldsConfigJson TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE businesses ADD COLUMN invoiceSettingsJson TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN extraChargesJson TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoices ADD COLUMN customColumnsJson TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoice_lines ADD COLUMN variantId TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE invoice_lines ADD COLUMN customColumnsJson TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE payments ADD COLUMN receiptNumber TEXT NOT NULL DEFAULT ''")
        }
      }

    val MIGRATION_6_7 =
      object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE items ADD COLUMN customFieldsJson TEXT NOT NULL DEFAULT ''")
        }
      }

    val MIGRATION_7_8 =
      object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE parties ADD COLUMN lastRemindedAtMs INTEGER")
          db.execSQL("ALTER TABLE staff_members ADD COLUMN email TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE staff_members ADD COLUMN linkedUid TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE staff_members ADD COLUMN inviteCode TEXT NOT NULL DEFAULT ''")
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `joined_businesses` (
              `id` TEXT NOT NULL, `staffUid` TEXT NOT NULL, `ownerUid` TEXT NOT NULL,
              `businessId` TEXT NOT NULL, `businessName` TEXT NOT NULL, `staffId` TEXT NOT NULL,
              `staffName` TEXT NOT NULL, `role` TEXT NOT NULL, `inviteCode` TEXT NOT NULL,
              `active` INTEGER NOT NULL, `joinedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_joined_businesses_staffUid` ON `joined_businesses` (`staffUid`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_joined_businesses_businessId` ON `joined_businesses` (`businessId`)")
        }
      }

    val MIGRATION_8_9 =
      object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE bank_accounts ADD COLUMN loanInterestRateBps INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE bank_accounts ADD COLUMN loanTenureMonths INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE bank_accounts ADD COLUMN loanEmiDay INTEGER NOT NULL DEFAULT 5")
          db.execSQL("ALTER TABLE bank_accounts ADD COLUMN loanStartMs INTEGER NOT NULL DEFAULT 0")
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `item_batches` (
              `id` TEXT NOT NULL, `userId` TEXT NOT NULL, `businessId` TEXT NOT NULL,
              `itemId` TEXT NOT NULL, `batchNo` TEXT NOT NULL, `expiryMs` INTEGER,
              `qtyMilli` INTEGER NOT NULL, `mrpPaise` INTEGER NOT NULL,
              `purchasePricePaise` INTEGER NOT NULL, `salePricePaise` INTEGER NOT NULL,
              `deleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL,
              `clientUpdatedAtMs` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batches_businessId` ON `item_batches` (`businessId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batches_itemId` ON `item_batches` (`itemId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batches_userId` ON `item_batches` (`userId`)")
        }
      }

    @Volatile private var instance: LekhaDatabase? = null

    fun getInstance(context: Context): LekhaDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                LekhaDatabase::class.java,
                "lekhabill.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
              .build()
              .also { instance = it }
        }
    }
  }
}
