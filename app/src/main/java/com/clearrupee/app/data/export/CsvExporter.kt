package com.clearrupee.app.data.export

import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.util.InrFormatter

/**
 * RFC-4180 compliant CSV serializer for zero-permission Storage Access Framework exports.
 */
object CsvExporter {

    private const val HEADER = "Date,Title,Merchant,Category,Payment Method,Source,Amount INR,Note"

    fun exportToCsv(expenses: List<Expense>): String {
        val sb = StringBuilder()
        sb.append(HEADER).append("\r\n")
        for (expense in expenses) {
            val row = listOf(
                InrFormatter.formatIsoDate(expense.occurredAtMillis),
                expense.title,
                expense.merchant,
                expense.category.label,
                expense.paymentMethod.label,
                expense.source.label,
                InrFormatter.formatPaisePlainDecimal(expense.amountPaise),
                expense.note
            ).joinToString(",") { escapeCsvField(it) }
            sb.append(row).append("\r\n")
        }
        return sb.toString()
    }

    fun escapeCsvField(value: String): String {
        val needsQuoting = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        if (!needsQuoting) return value
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
