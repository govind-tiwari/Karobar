package com.example.domain

import java.security.MessageDigest

enum class StaffRole(
  val code: String,
  val label: String,
  val description: String,
) {
  ADMIN("ADMIN", "Admin / Owner", "Full access to settings, staff, deletion, and billing"),
  MANAGER("MANAGER", "Manager", "Can create/edit/cancel vouchers, items, parties & stock"),
  CASHIER("CASHIER", "Cashier / POS", "Can create sales bills, POS counter sales & collect payments"),
  ACCOUNTANT("ACCOUNTANT", "Accountant", "Read-only access to reports, GST exports, Tally & ledger"),
  ;

  val canManageBusinessSettings: Boolean
    get() = this == ADMIN

  val canManageStaff: Boolean
    get() = this == ADMIN

  val canDeleteOrReset: Boolean
    get() = this == ADMIN || this == MANAGER

  val canCreateOrEditVouchers: Boolean
    get() = this == ADMIN || this == MANAGER || this == CASHIER

  val canEditItemsAndParties: Boolean
    get() = this == ADMIN || this == MANAGER || this == CASHIER

  val canRecordPaymentsAndExpenses: Boolean
    get() = this == ADMIN || this == MANAGER || this == CASHIER || this == ACCOUNTANT

  val canViewFinancialReports: Boolean
    get() = this == ADMIN || this == MANAGER || this == ACCOUNTANT

  companion object {
    fun fromCode(code: String?): StaffRole =
      entries.firstOrNull { it.code == code } ?: ADMIN
  }
}

object PinSecurityHelper {
  private const val SALT = "lekhabill_local_v3_"

  fun hashPin(pin: String): String {
    val clean = pin.trim()
    if (clean.isEmpty()) return ""
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest((SALT + clean).toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun verifyPin(inputPin: String, storedHash: String): Boolean {
    if (storedHash.isBlank()) return true
    return hashPin(inputPin) == storedHash
  }
}
