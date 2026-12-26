package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class AccountBalanceAggRow(
    val accountCode: String,
    val totalDebitCents: Long,
    val totalCreditCents: Long
)

data class CashFlowAggRow(
    val totalInflowCents: Long,
    val totalOutflowCents: Long
)

@Dao
interface AccountingDao {
    // Accounts
    @Query("SELECT * FROM accounts ORDER BY accountCode ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY accountCode ASC")
    suspend fun getAllAccounts(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccounts(items: List<AccountEntity>)

    @Query("DELETE FROM accounts")
    suspend fun deleteAllAccounts()

    // Journal Entries
    @Query("SELECT * FROM journal_entries WHERE businessId = :businessId ORDER BY entryDateMs DESC, id DESC LIMIT :limit")
    fun observeRecentEntries(businessId: String, limit: Int = 100): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE businessId = :businessId ORDER BY entryDateMs DESC, id DESC LIMIT :limit")
    suspend fun getRecentEntries(businessId: String, limit: Int = 150): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries ORDER BY id ASC")
    suspend fun getAllEntries(): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: Long): JournalEntryEntity?

    @Query(
        """
        SELECT sourceId FROM journal_entries
        WHERE businessId = :businessId AND sourceType = :sourceType
        """
    )
    suspend fun getPostedSourceIds(businessId: String, sourceType: String): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: JournalEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllEntries(items: List<JournalEntryEntity>)

    @Query("UPDATE journal_entries SET status = :status WHERE id = :entryId")
    suspend fun updateEntryStatus(entryId: Long, status: String)

    @Query("DELETE FROM journal_entries")
    suspend fun deleteAllEntries()

    // Journal Lines
    @Query("SELECT * FROM journal_lines ORDER BY id ASC")
    suspend fun getAllLines(): List<JournalLineEntity>

    @Query("SELECT * FROM journal_lines WHERE entryId = :entryId ORDER BY id ASC")
    suspend fun getLinesForEntry(entryId: Long): List<JournalLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(lines: List<JournalLineEntity>)

    @Query("DELETE FROM journal_lines")
    suspend fun deleteAllLines()

    // Fast SQL-side aggregations using composite indexes (avoids loading all rows into memory)
    @Query(
        """
        SELECT jl.accountCode AS accountCode,
               COALESCE(SUM(jl.debitCents), 0) AS totalDebitCents,
               COALESCE(SUM(jl.creditCents), 0) AS totalCreditCents
        FROM journal_lines jl
        INNER JOIN journal_entries je ON je.id = jl.entryId
        WHERE je.businessId = :businessId AND je.entryDateMs <= :asOfMs
        GROUP BY jl.accountCode
        ORDER BY jl.accountCode ASC
        """
    )
    suspend fun getAccountBalanceAggregates(businessId: String, asOfMs: Long): List<AccountBalanceAggRow>

    @Query(
        """
        SELECT COALESCE(SUM(jl.debitCents), 0) AS totalInflowCents,
               COALESCE(SUM(jl.creditCents), 0) AS totalOutflowCents
        FROM journal_lines jl
        INNER JOIN journal_entries je ON je.id = jl.entryId
        WHERE je.businessId = :businessId
          AND jl.accountCode = :cashAccountCode
          AND je.entryDateMs BETWEEN :startMs AND :endMs
        """
    )
    suspend fun getCashFlowAggregate(
        businessId: String,
        cashAccountCode: String,
        startMs: Long,
        endMs: Long
    ): CashFlowAggRow

    @Query(
        """
        SELECT * FROM accounting_periods
        WHERE businessId = :businessId
        ORDER BY periodKey DESC
        """
    )
    fun observePeriods(businessId: String): Flow<List<AccountingPeriodEntity>>

    @Query(
        """
        SELECT * FROM accounting_periods
        WHERE businessId = :businessId
        ORDER BY periodKey DESC
        """
    )
    suspend fun getPeriodsForBusiness(businessId: String): List<AccountingPeriodEntity>

    @Query("SELECT * FROM accounting_periods ORDER BY periodKey DESC")
    suspend fun getAllPeriods(): List<AccountingPeriodEntity>

    @Query("SELECT * FROM accounting_periods WHERE periodKey = :periodKey LIMIT 1")
    suspend fun getPeriod(periodKey: String): AccountingPeriodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeriod(period: AccountingPeriodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPeriods(items: List<AccountingPeriodEntity>)

    @Query("DELETE FROM accounting_periods")
    suspend fun deleteAllPeriods()
}
