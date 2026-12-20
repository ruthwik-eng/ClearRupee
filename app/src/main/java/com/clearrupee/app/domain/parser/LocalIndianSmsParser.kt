package com.clearrupee.app.domain.parser

import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.util.InrFormatter

/**
 * Fast, deterministic on-device parser for Indian bank & UPI debit messages
 * (HDFC, ICICI, SBI, Axis, Kotak, GPay, PhonePe, Paytm, BHIM).
 */
class LocalIndianSmsParser : PaymentMessageParser {

    private val otpOrPromoRegex = Regex(
        pattern = "\\b(otp|one[\\s-]?time[\\s-]?password|verification\\s+code|do\\s+not\\s+share|pre-?approved|loan\\s+offer|cashback\\s+offer|win\\s+upto|kyc\\s+pending)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val debitSignalRegex = Regex(
        pattern = "\\b(debited|debit|spent|paid|sent|withdrawn|purchase|charged|deducted|payment\\s+of|txn\\s+of|transferred|autopay)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val creditOnlySignalRegex = Regex(
        pattern = "\\b(credited|received|refund\\s+of|deposited|salary\\s+credited)\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val amountRegex = Regex(
        pattern = "(?:₹|Rs\\.?|INR)\\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )

    private val merchantPatterns = listOf(
        // UPI structured info: Info: UPI/123456/Swiggy or UPI/DR/123/Merchant
        Regex("(?:Info|UPI)[/:\\s]+(?:DR|CR|P2M|P2P)?[/:\\s]*[0-9]{4,}[/:\\s]+([A-Za-z0-9 &._'-]{2,40})", RegexOption.IGNORE_CASE),
        // "paid to <Merchant>", "sent to <Merchant>", "transferred to <Merchant>"
        Regex("\\b(?:paid\\s+to|sent\\s+to|transferred\\s+to|trf\\s+to|to\\s+VPA|to)\\s+([A-Za-z0-9@ &._'-]{2,42}?)(?=\\s+(?:on|via|using|from|ref|utr|avl|bal|at\\s+\\d|not\\s+you|if\\s+not|call|sms|\\()|[.,;\\n]|$)", RegexOption.IGNORE_CASE),
        // "spent at <Merchant>", "at <Merchant>"
        Regex("\\b(?:spent\\s+at|purchase\\s+at|used\\s+at|at)\\s+([A-Za-z0-9 &._'-]{2,42}?)(?=\\s+(?:on|via|using|from|ref|utr|avl|bal|not\\s+you|if\\s+not|\\()|[.,;\\n]|$)", RegexOption.IGNORE_CASE),
        // "towards <Merchant>"
        Regex("\\btowards\\s+([A-Za-z0-9 &._'-]{2,42}?)(?=\\s+(?:on|via|ref|utr|avl|bal)|[.,;\\n]|$)", RegexOption.IGNORE_CASE)
    )

    private val noiseTokens = listOf(
        "your account", "your a/c", "a/c", "acct", "card", "upi", "bank", "ref no", "utr"
    )

    override fun parse(rawText: String): ParseResult {
        val text = rawText.trim().replace(Regex("\\s+"), " ")
        if (text.isBlank()) {
            return ParseResult.Failure("Paste a bank or UPI payment SMS to extract details.")
        }

        if (otpOrPromoRegex.containsMatchIn(text)) {
            return ParseResult.Failure("This looks like an OTP or promotional alert, not a debit expense.")
        }

        val hasDebit = debitSignalRegex.containsMatchIn(text)
        val hasCredit = creditOnlySignalRegex.containsMatchIn(text)
        if (!hasDebit && hasCredit) {
            return ParseResult.Failure("This looks like a credit/incoming payment rather than an expense.")
        }
        if (!hasDebit) {
            return ParseResult.Failure("No debit or payment keywords found. You can still enter the expense manually.")
        }

        val amountMatch = amountRegex.find(text)
            ?: return ParseResult.Failure("Could not find an INR amount (₹ / Rs. / INR) in this message.")

        val amountPaise = InrFormatter.parseRupeesToPaise(amountMatch.groupValues[1])
            ?: return ParseResult.Failure("Extracted amount was invalid.")

        val paymentMethod = detectPaymentMethod(text)
        val merchant = extractMerchant(text)
        val category = classifyCategory(merchant, text)
        val title = if (merchant.isNotBlank()) merchant else "${category.label} Expense"

        return ParseResult.Success(
            ParsedExpenseDraft(
                amountPaise = amountPaise,
                title = title,
                merchant = merchant,
                category = category,
                paymentMethod = paymentMethod,
                rawMessage = text
            )
        )
    }

    private fun detectPaymentMethod(text: String): PaymentMethod {
        val lower = text.lowercase()
        return when {
            lower.contains("upi") ||
                lower.contains("vpa") ||
                lower.contains("gpay") ||
                lower.contains("google pay") ||
                lower.contains("phonepe") ||
                lower.contains("paytm") ||
                lower.contains("bhim") ||
                Regex("[a-z0-9._-]+@[a-z]{2,}").containsMatchIn(lower) -> PaymentMethod.UPI

            lower.contains("credit card") ||
                lower.contains("debit card") ||
                lower.contains("card xx") ||
                lower.contains("card ending") ||
                lower.contains("pos ") ||
                lower.contains("visa") ||
                lower.contains("mastercard") ||
                lower.contains("rupay") -> PaymentMethod.CARD

            lower.contains("imps") ||
                lower.contains("neft") ||
                lower.contains("rtgs") ||
                lower.contains("netbanking") ||
                lower.contains("net banking") -> PaymentMethod.NET_BANKING

            lower.contains("atm") || lower.contains("cash") -> PaymentMethod.CASH
            else -> PaymentMethod.UPI
        }
    }

    private fun extractMerchant(text: String): String {
        for (regex in merchantPatterns) {
            val match = regex.find(text) ?: continue
            val rawCandidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            val cleaned = cleanMerchant(rawCandidate)
            if (cleaned.length >= 2 && !isPureNoise(cleaned)) {
                return cleaned
            }
        }
        return ""
    }

    private fun cleanMerchant(raw: String): String {
        var s = raw
            .replace(Regex("^(?:VPA\\s+|M/S\\.?\\s+|Mr\\.?\\s+|Ms\\.?\\s+)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*(?:Ref|UTR|UPI|Txn|Avl|Bal).*$", RegexOption.IGNORE_CASE), "")
            .trim(' ', '-', ':', '.', ',', '/', '*')

        // Convert VPA like "swiggy@okhdfcbank" or "chai.point@ybl" into clean title case
        if (s.contains("@")) {
            s = s.substringBefore("@").replace('.', ' ').replace('_', ' ').replace('-', ' ')
        }

        val words = s.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return ""
        return words.joinToString(" ") { word ->
            if (word.length <= 3 && word.all { it.isUpperCase() }) {
                word
            } else {
                word.lowercase().replaceFirstChar { it.titlecase() }
            }
        }
    }

    private fun isPureNoise(candidate: String): Boolean {
        val lower = candidate.lowercase()
        return noiseTokens.any { lower == it || lower.startsWith("$it ") } ||
            candidate.all { it.isDigit() || it == 'X' || it == 'x' || it == '*' }
    }

    internal companion object {
        fun classifyCategory(merchant: String, fullText: String): ExpenseCategory {
            val haystack = "$merchant $fullText".lowercase()
            return when {
                containsAny(
                    haystack,
                    "swiggy", "zomato", "starbucks", "chai", "cafe", "coffee", "domino",
                    "pizza", "burger", "kfc", "mcdonald", "biryani", "bakery", "restaurant",
                    "haldiram", "barista", "eatsure", "behrouz", "tiffin", "canteen", "dhaba"
                ) -> ExpenseCategory.FOOD

                containsAny(
                    haystack,
                    "uber", "ola", "rapido", "metro", "irctc", "petrol", "diesel", "fuel",
                    "indianoil", "hpcl", "bpcl", "shell", "fastag", "redbus", "indigo",
                    "makemytrip", "auto", "cab", "parking", "toll"
                ) -> ExpenseCategory.TRANSPORT

                containsAny(
                    haystack,
                    "blinkit", "zepto", "bigbasket", "instamart", "dmart", "reliance fresh",
                    "supermarket", "jiomart", "grocery", "kirana", "milk", "vegetables",
                    "fruits", "nature's basket", "ratnadeep", "more retail"
                ) -> ExpenseCategory.GROCERIES

                containsAny(
                    haystack,
                    "electricity", "bescom", "tsspdcl", "tneb", "airtel", "jio", "vodafone",
                    "broadband", "act fibernet", "recharge", "gas", "indane", "bharatgas",
                    "water bill", "rent", "maintenance", "billdesk", "bbps", "postpaid", "dth"
                ) -> ExpenseCategory.BILLS

                containsAny(
                    haystack,
                    "amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "croma",
                    "decathlon", "zara", "uniqlo", "westside", "tata cliq", "ikea", "lifestyle"
                ) -> ExpenseCategory.SHOPPING

                containsAny(
                    haystack,
                    "apollo", "pharmeasy", "1mg", "medplus", "hospital", "clinic", "doctor",
                    "pharmacy", "medical", "diagnostics", "lab", "cult.fit", "gym", "dental"
                ) -> ExpenseCategory.HEALTH

                containsAny(
                    haystack,
                    "bookmyshow", "netflix", "spotify", "prime video", "hotstar", "pvr",
                    "inox", "cinema", "movie", "steam", "playstation", "youtube premium",
                    "google play", "play store", "app store"
                ) -> ExpenseCategory.ENTERTAINMENT

                else -> ExpenseCategory.OTHER
            }
        }

        private fun containsAny(text: String, vararg keywords: String): Boolean =
            keywords.any { text.contains(it) }
    }
}
