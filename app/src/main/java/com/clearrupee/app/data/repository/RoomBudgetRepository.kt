package com.clearrupee.app.data.repository

import com.clearrupee.app.data.local.BudgetDao
import com.clearrupee.app.data.local.BudgetEntity
import com.clearrupee.app.domain.model.BudgetKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomBudgetRepository(
    private val budgetDao: BudgetDao
) : BudgetRepository {

    override fun observeResolvedBudgets(monthKey: String): Flow<Map<String, Long>> =
        budgetDao.observeForMonthAndDefaults(monthKey).map { rows ->
            val defaults = rows.filter { it.monthKey == BudgetKeys.DEFAULT_MONTH }
                .associate { it.categoryKey to it.limitPaise }
            val monthSpecific = rows.filter { it.monthKey == monthKey }
                .associate { it.categoryKey to it.limitPaise }
            defaults + monthSpecific
        }

    override suspend fun setBudget(monthKey: String, categoryKey: String, limitPaise: Long) {
        if (limitPaise <= 0L) {
            budgetDao.delete(monthKey, categoryKey)
        } else {
            budgetDao.upsert(BudgetEntity(monthKey = monthKey, categoryKey = categoryKey, limitPaise = limitPaise))
        }
    }

    override suspend fun clearBudget(monthKey: String, categoryKey: String) {
        budgetDao.delete(monthKey, categoryKey)
    }
}
