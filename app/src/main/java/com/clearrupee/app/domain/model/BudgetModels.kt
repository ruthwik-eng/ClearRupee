package com.clearrupee.app.domain.model

enum class BudgetHealth {
    HEALTHY,     // < 80%
    WARNING,     // 80% - 99.9%
    OVER_BUDGET  // >= 100%
}

data class BudgetStatus(
    val categoryKey: String,
    val label: String,
    val spentPaise: Long,
    val limitPaise: Long,
    val category: ExpenseCategory? = null
) {
    val utilizationRatio: Float
        get() = if (limitPaise <= 0L) 0f else spentPaise.toFloat() / limitPaise.toFloat()

    val percentUsed: Int
        get() = if (limitPaise <= 0L) 0 else ((spentPaise * 100.0) / limitPaise).toInt()

    val remainingPaise: Long
        get() = limitPaise - spentPaise

    val health: BudgetHealth
        get() = when {
            limitPaise <= 0L -> BudgetHealth.HEALTHY
            spentPaise >= limitPaise -> BudgetHealth.OVER_BUDGET
            utilizationRatio >= 0.80f -> BudgetHealth.WARNING
            else -> BudgetHealth.HEALTHY
        }
}

object BudgetKeys {
    const val OVERALL = "OVERALL"
    const val DEFAULT_MONTH = "DEFAULT"
}

object BudgetValidator {
    fun sumCategoryBudgets(budgets: Map<String, Long>): Long =
        ExpenseCategory.entries.sumOf { budgets[it.name] ?: 0L }

    /**
     * Returns a user-facing error message if [newLimitPaise] violates the Overall Monthly Budget
     * allocation invariant, or null when the update is valid.
     */
    fun validateBudgetUpdate(
        targetKey: String,
        newLimitPaise: Long,
        currentBudgets: Map<String, Long>,
        formatPaise: (Long) -> String
    ): String? {
        if (newLimitPaise == 0L) return null
        if (newLimitPaise < 0L) return "Enter a valid non-negative amount."

        return if (targetKey == BudgetKeys.OVERALL) {
            val categorySum = sumCategoryBudgets(currentBudgets)
            if (newLimitPaise < categorySum) {
                "Cannot be less than combined category budgets (${formatPaise(categorySum)})."
            } else {
                null
            }
        } else {
            val overallLimit = currentBudgets[BudgetKeys.OVERALL] ?: 0L
            if (overallLimit <= 0L) return null
            val otherSum = ExpenseCategory.entries
                .filter { it.name != targetKey }
                .sumOf { currentBudgets[it.name] ?: 0L }
            if (otherSum + newLimitPaise > overallLimit) {
                val maxAllowed = (overallLimit - otherSum).coerceAtLeast(0L)
                "Exceeds overall budget (${formatPaise(overallLimit)}). Max allowed: ${formatPaise(maxAllowed)}."
            } else {
                null
            }
        }
    }
}
