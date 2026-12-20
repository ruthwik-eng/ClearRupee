package com.clearrupee.app.data.repository

import kotlinx.coroutines.flow.Flow

interface BudgetRepository {
    fun observeResolvedBudgets(monthKey: String): Flow<Map<String, Long>>
    suspend fun setBudget(monthKey: String, categoryKey: String, limitPaise: Long)
    suspend fun clearBudget(monthKey: String, categoryKey: String)
}
