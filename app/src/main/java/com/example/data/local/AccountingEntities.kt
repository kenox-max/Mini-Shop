package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object AccountType {
    const val ASSET = "ASSET"
    const val LIABILITY = "LIABILITY"
    const val EQUITY = "EQUITY"
    const val REVENUE = "REVENUE"
    const val EXPENSE = "EXPENSE"
}

object NormalBalance {
    const val DEBIT = "DEBIT"
    const val CREDIT = "CREDIT"
}

object JournalStatus {
    const val POSTED = "POSTED"
    const val REVERSED = "REVERSED"
}

object JournalSourceType {
    const val SALE = "SALE"
    const val REFUND = "REFUND"
    const val EXPENSE = "EXPENSE"
    const val PURCHASE = "PURCHASE"
    const val CREDIT_REPAYMENT = "CREDIT_REPAYMENT"
    const val MANUAL = "MANUAL"
    const val REVERSAL = "REVERSAL"
    const val OPENING = "OPENING"
}

object PeriodStatus {
    const val OPEN = "OPEN"
    const val CLOSED = "CLOSED"
}

object StandardAccounts {
    const val CASH_AND_BANK = "1000"
    const val ACCOUNTS_RECEIVABLE = "1100"
    const val INVENTORY = "1200"
    const val ACCOUNTS_PAYABLE = "2000"
    const val TAX_PAYABLE = "2100"
    const val OWNERS_EQUITY = "3000"
    const val SALES_REVENUE = "4000"
    const val SALES_RETURNS_DISCOUNTS = "4100"
    const val COST_OF_GOODS_SOLD = "5000"
    const val OPERATING_EXPENSES = "5100"
}

@Serializable
@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["accountType", "isActive"])
    ]
)
data class AccountEntity(
    @PrimaryKey val accountCode: String,
    val name: String,
    val accountType: String,
    val normalBalance: String,
    @ColumnInfo(defaultValue = "0")
    val isSystemAccount: Boolean = false,
    @ColumnInfo(defaultValue = "1")
    val isActive: Boolean = true,
    @ColumnInfo(defaultValue = "")
    val description: String = ""
)

@Serializable
@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["entryNumber"], unique = true),
        Index(value = ["businessId", "entryDateMs"]),
        Index(value = ["businessId", "periodKey"]),
        Index(value = ["businessId", "sourceType", "sourceId"], unique = true)
    ]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryNumber: String,
    val businessId: String = "",
    @ColumnInfo(defaultValue = "")
    val branchId: String = "",
    @ColumnInfo(defaultValue = "")
    val departmentId: String = "",
    val entryDateMs: Long,
    val periodKey: String,
    val description: String,
    val sourceType: String = JournalSourceType.MANUAL,
    val sourceId: String = "",
    val status: String = JournalStatus.POSTED,
    val reversalOfEntryId: Long? = null,
    val createdBy: String = "OWNER",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "journal_lines",
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["entryId"]),
        Index(value = ["accountCode", "entryId"])
    ]
)
data class JournalLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    val accountCode: String,
    val debitCents: Long = 0L,
    val creditCents: Long = 0L,
    @ColumnInfo(defaultValue = "")
    val memo: String = ""
)

@Serializable
@Entity(
    tableName = "accounting_periods",
    indices = [
        Index(value = ["businessId", "status"])
    ]
)
data class AccountingPeriodEntity(
    @PrimaryKey val periodKey: String, // YYYY-MM (scoped as businessId:YYYY-MM or YYYY-MM)
    val businessId: String = "",
    val status: String = PeriodStatus.OPEN,
    val closedAt: Long? = null,
    @ColumnInfo(defaultValue = "")
    val closedBy: String = "",
    @ColumnInfo(defaultValue = "")
    val notes: String = ""
)
