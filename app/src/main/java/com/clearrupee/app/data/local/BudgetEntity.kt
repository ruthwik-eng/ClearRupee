package com.clearrupee.app.data.local

import androidx.room.Entity

@Entity(
    tableName = "budgets",
    primaryKeys = ["monthKey", "categoryKey"]
)
data class BudgetEntity(
    val monthKey: String,
    val categoryKey: String,
    val limitPaise: Long
)
