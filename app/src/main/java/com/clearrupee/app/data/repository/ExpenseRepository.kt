package com.clearrupee.app.data.repository

import com.clearrupee.app.domain.model.Expense
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    fun observeAllExpenses(): Flow<List<Expense>>
    fun observeExpensesForMonth(monthKey: String): Flow<List<Expense>>
    suspend fun getAllExpensesOnce(): List<Expense>
    suspend fun upsertExpense(expense: Expense): Long
    suspend fun insertIfAbsent(expense: Expense): Boolean
    suspend fun deleteExpense(expense: Expense)
    suspend fun seedDemoData(currentMonthKey: String)
    suspend fun clearAllData()
    suspend fun cleanImportedMerchantTimestamps()
}
