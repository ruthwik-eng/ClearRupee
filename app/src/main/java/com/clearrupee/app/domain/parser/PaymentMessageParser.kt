package com.clearrupee.app.domain.parser

import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.PaymentMethod

data class ParsedExpenseDraft(
    val amountPaise: Long,
    val title: String,
    val merchant: String,
    val category: ExpenseCategory,
    val paymentMethod: PaymentMethod,
    val rawMessage: String
)

sealed interface ParseResult {
    data class Success(val draft: ParsedExpenseDraft) : ParseResult
    data class Failure(val reason: String) : ParseResult
}

/**
 * Pluggable interface for extracting expense fields from payment SMS or shared alerts.
 * ClearRupee v1 ships with [LocalIndianSmsParser] (100% offline, zero API keys).
 * Optional cloud/LLM parsers can implement this interface in future versions.
 */
interface PaymentMessageParser {
    fun parse(rawText: String): ParseResult
}
