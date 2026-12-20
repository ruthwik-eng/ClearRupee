package com.clearrupee.app.domain.model

data class Expense(
    val id: Long = 0L,
    val title: String,
    val merchant: String,
    val amountPaise: Long,
    val category: ExpenseCategory,
    val paymentMethod: PaymentMethod,
    val source: ExpenseSource,
    val note: String = "",
    val occurredAtMillis: Long,
    val monthKey: String,
    val updatedAtMillis: Long = occurredAtMillis,
    val externalId: String? = null,
    val type: TransactionType = TransactionType.EXPENSE
)
