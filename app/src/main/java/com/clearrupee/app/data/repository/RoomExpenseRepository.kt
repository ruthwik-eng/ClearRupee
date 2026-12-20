package com.clearrupee.app.data.repository

import androidx.room.withTransaction
import com.clearrupee.app.data.local.ClearRupeeDatabase
import com.clearrupee.app.data.local.ExpenseEntity
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.parser.FamAppEmailParser
import com.clearrupee.app.domain.util.InrFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomExpenseRepository(
    private val database: ClearRupeeDatabase
) : ExpenseRepository {

    private val expenseDao = database.expenseDao()
    private val budgetDao = database.budgetDao()

    override fun observeAllExpenses(): Flow<List<Expense>> =
        expenseDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeExpensesForMonth(monthKey: String): Flow<List<Expense>> =
        expenseDao.observeByMonth(monthKey).map { list -> list.map { it.toDomain() } }

    override suspend fun getAllExpensesOnce(): List<Expense> =
        expenseDao.getAllOnce().map { it.toDomain() }

    override suspend fun upsertExpense(expense: Expense): Long {
        val computedMonthKey = InrFormatter.monthKeyFromMillis(expense.occurredAtMillis)
        val normalized = expense.copy(
            title = expense.title.trim(),
            merchant = expense.merchant.trim(),
            note = expense.note.trim(),
            monthKey = computedMonthKey,
            updatedAtMillis = System.currentTimeMillis()
        )
        val entity = ExpenseEntity.fromDomain(normalized)
        return if (entity.id == 0L) {
            expenseDao.insert(entity)
        } else {
            expenseDao.update(entity)
            entity.id
        }
    }

    override suspend fun insertIfAbsent(expense: Expense): Boolean {
        val computedMonthKey = InrFormatter.monthKeyFromMillis(expense.occurredAtMillis)
        val normalized = expense.copy(
            title = expense.title.trim(),
            merchant = expense.merchant.trim(),
            note = expense.note.trim(),
            monthKey = computedMonthKey,
            updatedAtMillis = System.currentTimeMillis()
        )
        return expenseDao.insertIgnore(ExpenseEntity.fromDomain(normalized)) != -1L
    }

    override suspend fun deleteExpense(expense: Expense) {
        expenseDao.delete(ExpenseEntity.fromDomain(expense))
    }

    override suspend fun seedDemoData(currentMonthKey: String) {
        database.withTransaction {
            budgetDao.upsertAll(DemoDataSeeder.defaultBudgets())
            expenseDao.insertAll(DemoDataSeeder.buildDemoExpenses(currentMonthKey))
        }
    }

    override suspend fun clearAllData() {
        database.withTransaction {
            expenseDao.deleteAll()
            budgetDao.deleteAll()
        }
    }

    override suspend fun cleanImportedMerchantTimestamps() {
        val syncedRows = expenseDao.getBySource(ExpenseSource.EMAIL_SYNC)
        val now = System.currentTimeMillis()
        for (row in syncedRows) {
            val cleanTitle = FamAppEmailParser.stripTrailingTimestamp(row.title)
            val cleanMerchant = FamAppEmailParser.stripTrailingTimestamp(row.merchant)
            if (cleanTitle != row.title || cleanMerchant != row.merchant) {
                expenseDao.update(
                    row.copy(
                        title = cleanTitle.ifBlank { row.title },
                        merchant = cleanMerchant.ifBlank { row.merchant },
                        updatedAtMillis = now
                    )
                )
            }
        }
    }
}
