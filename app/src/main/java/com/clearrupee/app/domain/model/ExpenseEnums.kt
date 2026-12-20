package com.clearrupee.app.domain.model

enum class TransactionType(val label: String) {
    EXPENSE("Spent"),
    INCOME("Received");

    companion object {
        fun fromKey(key: String?): TransactionType =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: EXPENSE
    }
}

enum class ExpenseCategory(val label: String) {
    FOOD("Food"),
    TRANSPORT("Transport"),
    GROCERIES("Groceries"),
    BILLS("Bills"),
    SHOPPING("Shopping"),
    HEALTH("Health"),
    ENTERTAINMENT("Fun"),
    OTHER("Other");

    companion object {
        fun fromKey(key: String?): ExpenseCategory =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: OTHER
    }
}

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CARD("Card"),
    CASH("Cash"),
    NET_BANKING("NetBanking");

    companion object {
        fun fromKey(key: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: UPI
    }
}

enum class ExpenseSource(val label: String) {
    MANUAL("Manual"),
    SMS_PASTE("SMS Paste"),
    SHARE_INTENT("Share Intent"),
    EMAIL_SYNC("Email Sync"),
    DEMO("Demo");

    companion object {
        fun fromKey(key: String?): ExpenseSource =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: MANUAL
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ExpenseSortOrder(val label: String) {
    NEWEST("Newest"),
    HIGHEST("Highest ₹"),
    LOWEST("Lowest ₹")
}
