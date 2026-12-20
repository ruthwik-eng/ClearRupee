package com.clearrupee.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.TransactionType

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["monthKey"]),
        Index(value = ["occurredAtMillis"]),
        Index(value = ["externalId"], unique = true)
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val merchant: String,
    val amountPaise: Long,
    val category: ExpenseCategory,
    val paymentMethod: PaymentMethod,
    val source: ExpenseSource,
    val note: String,
    val occurredAtMillis: Long,
    val monthKey: String,
    val updatedAtMillis: Long,
    val externalId: String? = null,
    val type: TransactionType = TransactionType.EXPENSE
) {
    fun toDomain(): Expense = Expense(
        id = id,
        title = title,
        merchant = merchant,
        amountPaise = amountPaise,
        category = category,
        paymentMethod = paymentMethod,
        source = source,
        note = note,
        occurredAtMillis = occurredAtMillis,
        monthKey = monthKey,
        updatedAtMillis = updatedAtMillis,
        externalId = externalId,
        type = type
    )

    companion object {
        fun fromDomain(expense: Expense): ExpenseEntity = ExpenseEntity(
            id = expense.id,
            title = expense.title,
            merchant = expense.merchant,
            amountPaise = expense.amountPaise,
            category = expense.category,
            paymentMethod = expense.paymentMethod,
            source = expense.source,
            note = expense.note,
            occurredAtMillis = expense.occurredAtMillis,
            monthKey = expense.monthKey,
            updatedAtMillis = expense.updatedAtMillis,
            externalId = expense.externalId,
            type = expense.type
        )
    }
}
