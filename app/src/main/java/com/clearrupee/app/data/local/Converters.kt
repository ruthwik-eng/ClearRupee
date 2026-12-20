package com.clearrupee.app.data.local

import androidx.room.TypeConverter
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.TransactionType

class Converters {
    @TypeConverter
    fun fromCategory(value: ExpenseCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): ExpenseCategory = ExpenseCategory.fromKey(value)

    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod = PaymentMethod.fromKey(value)

    @TypeConverter
    fun fromSource(value: ExpenseSource): String = value.name

    @TypeConverter
    fun toSource(value: String): ExpenseSource = ExpenseSource.fromKey(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.fromKey(value)
}
