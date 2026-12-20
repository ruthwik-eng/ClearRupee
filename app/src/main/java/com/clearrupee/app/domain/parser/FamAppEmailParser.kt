package com.clearrupee.app.domain.parser

import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.TransactionType
import com.clearrupee.app.domain.util.InrFormatter
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale

sealed interface FamAppParseResult {
    data class Parsed(val expense: Expense) : FamAppParseResult
    data class Skipped(val reason: String) : FamAppParseResult
}

/**
 * Deterministic on-device parser for FamApp debit, received-money, and refund notification emails
 * (default sender: no-reply@famapp.in).
 *
 * Strips the FamApp footer ("If this was not done by you..." / "Disclaimer: ... OTP ...")
 * before filtering OTP/security alerts so legitimate receipts are never rejected.
 */
object FamAppEmailParser {

    const val DEFAULT_SENDER = "no-reply@famapp.in"
    private val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

    private val subjectSuccessRegex = Regex(
        pattern = "payment\\s+of\\s*(?:₹|Rs\\.?|INR)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*is\\s+successful",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val paidAmountRegex = Regex(
        pattern = "successfully\\s+paid\\s*(?:₹|Rs\\.?|INR)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val paidMerchantRegex = Regex(
        pattern = "successfully\\s+paid\\s*(?:₹|Rs\\.?|INR)\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?\\s*\\bto\\s+(.+?)(?=\\s+(?:at\\s+\\d{1,2}:\\d{2}|on\\s+\\d{1,2}\\s+[A-Za-z]+)|\\s*(?:Transaction\\s*ID\\s*:|Updated\\s*Balance\\s*:|Date\\s*:|\\n\\s*\\n|$))",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val incomeAmountRegex = Regex(
        pattern = "(?:(?:successfully\\s+received|received|refund\\s+of|credited(?:\\s+with)?|added)\\s*(?:₹|Rs\\.?|INR)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)|(?:₹|Rs\\.?|INR)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s+(?:has\\s+been\\s+|was\\s+)?(?:received|credited|refunded|added))",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val incomeSenderRegex = Regex(
        pattern = "\\b(?:successfully\\s+received|received|credited|refunded|refund)\\b.{0,100}?\\bfrom\\s+(.+?)(?=\\s+(?:at\\s+\\d{1,2}:\\d{2}|on\\s+\\d{1,2}\\s+[A-Za-z]+|in\\s+your\\s+)|\\s*(?:Transaction\\s*ID\\s*:|Updated\\s*Balance\\s*:|Date\\s*:|\\n\\s*\\n|$))",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val trailingTimestampRegex = Regex(
        pattern = "\\s+at\\s+\\d{1,2}:\\d{2}(?:\\s*[AP]M)?(?:\\s*IST)?(?:\\s*,?\\s*\\d{1,2}\\s+[A-Za-z]+\\s+\\d{4})?.*$",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val transactionIdRegex = Regex(
        pattern = "Transaction\\s*ID\\s*:\\s*([A-Za-z0-9_-]{4,})",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val dateTimeRegex = Regex(
        pattern = "(?:Date\\s*:|\\bat)\\s*(\\d{1,2}:\\d{2}\\s*[AP]M)\\s*(?:IST)?\\s*,?\\s*(\\d{1,2}\\s+[A-Za-z]+\\s+\\d{4})",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val footerCutoffRegex = Regex(
        pattern = "(?:If\\s+this\\s+was\\s+not\\s+done\\s+by\\s+you|Disclaimer\\s*:)",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val rejectAlertRegex = Regex(
        pattern = "\\b(otp|one[\\s-]?time[\\s-]?password|verification\\s+code|failed|declined|unsuccessful)\\b",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val refundHintRegex = Regex(
        pattern = "\\b(refund|refunded)\\b",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val famDateFormatterFull = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern("h:mm a, d MMMM uuuu")
        .toFormatter(Locale.ENGLISH)
        .withResolverStyle(ResolverStyle.SMART)

    private val famDateFormatterShort = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern("h:mm a, d MMM uuuu")
        .toFormatter(Locale.ENGLISH)
        .withResolverStyle(ResolverStyle.SMART)

    fun isMatchingSender(fromHeader: String, configuredSender: String = DEFAULT_SENDER): Boolean {
        val target = configuredSender.trim().lowercase(Locale.ROOT)
        if (target.isEmpty()) return false
        return fromHeader.lowercase(Locale.ROOT).contains(target)
    }

    fun parseEmail(
        subject: String,
        body: String,
        isHtml: Boolean,
        receivedAtMillis: Long,
        messageId: String? = null
    ): FamAppParseResult {
        val plainBody = if (isHtml) stripHtmlToText(body) else body.replace("\r\n", "\n").replace('\r', '\n')
        val coreBody = stripFooterDisclaimer(plainBody).trim()
        val combinedSubject = subject.trim()

        if (rejectAlertRegex.containsMatchIn(combinedSubject)) {
            return FamAppParseResult.Skipped("Alert/failed subject: $combinedSubject")
        }

        val hasPaidMarker = paidAmountRegex.containsMatchIn(coreBody) ||
            subjectSuccessRegex.containsMatchIn(combinedSubject)

        if (hasPaidMarker) {
            return parseDebit(combinedSubject, coreBody, receivedAtMillis, messageId)
        }

        // Prefer body match over subject match so "You have successfully received ₹60.0 from ..." is extracted fully
        val incomeMatch = incomeAmountRegex.find(coreBody) ?: incomeAmountRegex.find(combinedSubject)
        if (incomeMatch != null) {
            val amountStr = incomeMatch.groupValues[1].ifBlank { incomeMatch.groupValues[2] }
            return parseIncome(combinedSubject, coreBody, amountStr, receivedAtMillis, messageId)
        }

        if (rejectAlertRegex.containsMatchIn(coreBody)) {
            return FamAppParseResult.Skipped("OTP or failed payment email")
        }
        return FamAppParseResult.Skipped("Not a FamApp transaction email")
    }

    private fun parseDebit(
        subject: String,
        coreBody: String,
        receivedAtMillis: Long,
        messageId: String?
    ): FamAppParseResult {
        val amountStr = paidAmountRegex.find(coreBody)?.groupValues?.get(1)
            ?: subjectSuccessRegex.find(subject)?.groupValues?.get(1)
            ?: return FamAppParseResult.Skipped("Could not extract payment amount")

        val amountPaise = InrFormatter.parseRupeesToPaise(amountStr)
            ?: return FamAppParseResult.Skipped("Invalid payment amount: $amountStr")

        val rawMerchant = paidMerchantRegex.find(coreBody)?.groupValues?.get(1)
            ?.replace(Regex("\\s+"), " ")
            ?.let(::stripTrailingTimestamp)
            ?.trim(' ', '.', ',', '-', ':', ';', '\n', '\r', '\t')
            .orEmpty()
        val merchant = if (rawMerchant.isNotBlank()) rawMerchant else "FamApp Payment"

        val txnId = transactionIdRegex.find(coreBody)?.groupValues?.get(1)?.trim()
        val occurredAtMillis = parseFamAppDateMillis(coreBody) ?: receivedAtMillis
        val category = LocalIndianSmsParser.classifyCategory(merchant, "$subject $merchant")
        val paymentMethod = detectPaymentMethod(coreBody)
        val externalId = buildExternalId(txnId, messageId, TransactionType.EXPENSE, amountPaise, merchant, occurredAtMillis)
        val note = if (!txnId.isNullOrBlank()) "FamApp Txn ID: $txnId" else "Imported from FamApp email"

        return FamAppParseResult.Parsed(
            Expense(
                title = merchant,
                merchant = merchant,
                amountPaise = amountPaise,
                category = category,
                paymentMethod = paymentMethod,
                source = ExpenseSource.EMAIL_SYNC,
                note = note,
                occurredAtMillis = occurredAtMillis,
                monthKey = InrFormatter.monthKeyFromMillis(occurredAtMillis),
                updatedAtMillis = System.currentTimeMillis(),
                externalId = externalId,
                type = TransactionType.EXPENSE
            )
        )
    }

    private fun parseIncome(
        subject: String,
        coreBody: String,
        amountStr: String,
        receivedAtMillis: Long,
        messageId: String?
    ): FamAppParseResult {
        val amountPaise = InrFormatter.parseRupeesToPaise(amountStr)
            ?: return FamAppParseResult.Skipped("Invalid received amount: $amountStr")

        val isRefund = refundHintRegex.containsMatchIn(subject) || refundHintRegex.containsMatchIn(coreBody)
        val rawSender = (incomeSenderRegex.find(coreBody) ?: incomeSenderRegex.find(subject))
            ?.groupValues?.get(1)
            ?.replace(Regex("\\s+"), " ")
            ?.let(::stripTrailingTimestamp)
            ?.trim(' ', '.', ',', '-', ':', ';', '\n', '\r', '\t')
            .orEmpty()

        val label = when {
            rawSender.isNotBlank() && isRefund -> "Refund: $rawSender"
            rawSender.isNotBlank() -> rawSender
            isRefund -> "Refund"
            else -> "Money Received"
        }

        val txnId = transactionIdRegex.find(coreBody)?.groupValues?.get(1)?.trim()
        val occurredAtMillis = parseFamAppDateMillis(coreBody) ?: receivedAtMillis
        val externalId = buildExternalId(txnId, messageId, TransactionType.INCOME, amountPaise, label, occurredAtMillis)
        val note = if (!txnId.isNullOrBlank()) "FamApp Txn ID: $txnId" else "Imported from FamApp email"

        return FamAppParseResult.Parsed(
            Expense(
                title = label,
                merchant = rawSender.ifBlank { if (isRefund) "Refund" else "Received" },
                amountPaise = amountPaise,
                category = ExpenseCategory.OTHER,
                paymentMethod = detectPaymentMethod(coreBody),
                source = ExpenseSource.EMAIL_SYNC,
                note = note,
                occurredAtMillis = occurredAtMillis,
                monthKey = InrFormatter.monthKeyFromMillis(occurredAtMillis),
                updatedAtMillis = System.currentTimeMillis(),
                externalId = externalId,
                type = TransactionType.INCOME
            )
        )
    }

    fun stripTrailingTimestamp(text: String): String =
        text.replace(trailingTimestampRegex, "").trim(' ', '.', ',', '-', ':', ';')

    internal fun stripFooterDisclaimer(text: String): String {
        val match = footerCutoffRegex.find(text) ?: return text
        return text.substring(0, match.range.first)
    }

    internal fun parseFamAppDateMillis(text: String): Long? {
        val match = dateTimeRegex.find(text) ?: return null
        val timePart = match.groupValues[1].replace(Regex("\\s+"), " ").trim()
        val datePart = match.groupValues[2].replace(Regex("\\s+"), " ").trim()
        val normalized = "$timePart, $datePart"

        val localDateTime = runCatching {
            LocalDateTime.parse(normalized, famDateFormatterFull)
        }.recoverCatching {
            LocalDateTime.parse(normalized, famDateFormatterShort)
        }.getOrNull() ?: return null

        return localDateTime.atZone(IST_ZONE).toInstant().toEpochMilli()
    }

    internal fun stripHtmlToText(html: String): String {
        var s = html
        s = s.replace(Regex("(?is)<!--.*?-->"), " ")
        s = s.replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
        s = s.replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
        s = s.replace(Regex("(?i)<br\\s*/?>"), "\n")
        s = s.replace(Regex("(?i)</(?:p|div|tr|h[1-6]|li|table)>"), "\n")
        s = s.replace(Regex("(?i)</(?:td|th)>"), " ")
        s = s.replace(Regex("<[^>]+>"), " ")
        s = decodeHtmlEntities(s)
        return s.lines()
            .map { line -> line.replace(Regex("[\\t\\x0B\\f ]+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun decodeHtmlEntities(input: String): String {
        var s = input
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&#160;", " ")
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&#8377;", "₹")
            .replace("&#x20b9;", "₹", ignoreCase = true)

        s = Regex("&#x([0-9a-fA-F]+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { code ->
                runCatching { String(Character.toChars(code)) }.getOrNull()
            } ?: m.value
        }
        s = Regex("&#(\\d+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.let { code ->
                runCatching { String(Character.toChars(code)) }.getOrNull()
            } ?: m.value
        }
        return s
    }

    private fun detectPaymentMethod(coreBody: String): PaymentMethod {
        val lower = coreBody.lowercase(Locale.ROOT)
        return when {
            lower.contains("upi") || lower.contains("vpa") -> PaymentMethod.UPI
            lower.contains("famcard") || lower.contains("card") -> PaymentMethod.CARD
            else -> PaymentMethod.UPI
        }
    }

    private fun buildExternalId(
        txnId: String?,
        messageId: String?,
        type: TransactionType,
        amountPaise: Long,
        merchant: String,
        occurredAtMillis: Long
    ): String {
        if (!txnId.isNullOrBlank()) {
            return "famapp:${txnId.uppercase(Locale.ROOT)}"
        }
        if (!messageId.isNullOrBlank()) {
            return "email:${messageId.trim()}"
        }
        val payload = "famapp|${type.name}|$amountPaise|${merchant.lowercase(Locale.ROOT)}|$occurredAtMillis"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return "famapp-hash:$hex"
    }
}
