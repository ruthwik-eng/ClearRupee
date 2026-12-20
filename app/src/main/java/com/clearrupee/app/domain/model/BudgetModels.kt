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
