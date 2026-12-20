package com.clearrupee.app.data.repository

import com.clearrupee.app.data.local.BudgetEntity
import com.clearrupee.app.data.local.ExpenseEntity
import com.clearrupee.app.domain.model.BudgetKeys
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import java.time.YearMonth
import java.time.ZoneId

object DemoDataSeeder {

    fun defaultBudgets(): List<BudgetEntity> = listOf(
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, BudgetKeys.OVERALL, 30_000_00L),
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, ExpenseCategory.FOOD.name, 6_500_00L),
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, ExpenseCategory.GROCERIES.name, 6_000_00L),
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, ExpenseCategory.TRANSPORT.name, 4_000_00L),
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, ExpenseCategory.BILLS.name, 5_500_00L),
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, ExpenseCategory.SHOPPING.name, 5_000_00L),
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, ExpenseCategory.HEALTH.name, 2_500_00L),
        BudgetEntity(BudgetKeys.DEFAULT_MONTH, ExpenseCategory.ENTERTAINMENT.name, 2_000_00L)
    )

    /**
     * Generates 24 realistic INR transactions spanning the active month and previous month.
     */
    fun buildDemoExpenses(currentMonthKey: String, zoneId: ZoneId = ZoneId.systemDefault()): List<ExpenseEntity> {
        val currentYm = YearMonth.parse(currentMonthKey)
        val prevYm = currentYm.minusMonths(1)

        fun millis(ym: YearMonth, day: Int, hour: Int, minute: Int = 15): Long {
            val safeDay = day.coerceAtMost(ym.lengthOfMonth())
            return ym.atDay(safeDay).atTime(hour, minute).atZone(zoneId).toInstant().toEpochMilli()
        }

        fun item(
            ym: YearMonth,
            day: Int,
            hour: Int,
            title: String,
            merchant: String,
            rupees: Long,
            paise: Long = 0L,
            category: ExpenseCategory,
            method: PaymentMethod,
            note: String = ""
        ): ExpenseEntity {
            val ts = millis(ym, day, hour)
            return ExpenseEntity(
                title = title,
                merchant = merchant,
                amountPaise = rupees * 100L + paise,
                category = category,
                paymentMethod = method,
                source = ExpenseSource.DEMO,
                note = note,
                occurredAtMillis = ts,
                monthKey = ym.toString(),
                updatedAtMillis = ts
            )
        }

        return listOf(
            // Current month (16 transactions across Food, Transport, Groceries, Bills, Shopping, Health, Entertainment)
            item(currentYm, 19, 17, "Masala Chai & Samosa", "Chai Point", 45, 0, ExpenseCategory.FOOD, PaymentMethod.UPI, "Evening snack"),
            item(currentYm, 19, 13, "Lunch Thali", "Swiggy", 285, 50, ExpenseCategory.FOOD, PaymentMethod.UPI, "Office lunch"),
            item(currentYm, 18, 20, "Weekly Vegetables & Milk", "Blinkit", 840, 0, ExpenseCategory.GROCERIES, PaymentMethod.UPI, "10-min delivery"),
            item(currentYm, 18, 9, "Metro Smart Card Top-up", "Hyderabad Metro", 500, 0, ExpenseCategory.TRANSPORT, PaymentMethod.UPI),
            item(currentYm, 17, 19, "Electricity Bill", "TSSPDCL", 1_890, 0, ExpenseCategory.BILLS, PaymentMethod.NET_BANKING, "Monthly home bill"),
            item(currentYm, 16, 15, "Running Socks & Water Bottle", "Decathlon", 1_299, 0, ExpenseCategory.SHOPPING, PaymentMethod.CARD),
            item(currentYm, 15, 21, "Dinner Biryani", "Zomato", 540, 0, ExpenseCategory.FOOD, PaymentMethod.UPI, "Weekend dinner"),
            item(currentYm, 14, 11, "Vitamin D3 & Cold Relief", "Apollo Pharmacy", 620, 0, ExpenseCategory.HEALTH, PaymentMethod.UPI),
            item(currentYm, 13, 18, "Auto to Railway Station", "Rapido", 135, 0, ExpenseCategory.TRANSPORT, PaymentMethod.UPI),
            item(currentYm, 12, 10, "Monthly Broadband", "ACT Fibernet", 1_179, 0, ExpenseCategory.BILLS, PaymentMethod.UPI, "150 Mbps fiber"),
            item(currentYm, 11, 16, "Staples & Cooking Oil", "DMart", 2_460, 0, ExpenseCategory.GROCERIES, PaymentMethod.CARD, "Monthly pantry"),
            item(currentYm, 10, 20, "Movie Tickets", "BookMyShow", 680, 0, ExpenseCategory.ENTERTAINMENT, PaymentMethod.UPI, "Evening show"),
            item(currentYm, 8, 8, "Petrol Refill", "IndianOil", 1_500, 0, ExpenseCategory.TRANSPORT, PaymentMethod.CARD),
            item(currentYm, 6, 14, "USB-C Cable & Desk Stand", "Amazon India", 1_849, 0, ExpenseCategory.SHOPPING, PaymentMethod.CARD),
            item(currentYm, 4, 12, "Mobile Postpaid Plan", "Airtel", 599, 0, ExpenseCategory.BILLS, PaymentMethod.UPI),
            item(currentYm, 2, 18, "Filter Coffee", "Local Darshini", 30, 0, ExpenseCategory.FOOD, PaymentMethod.CASH, "Cash micro-expense"),

            // Previous month (8 transactions for month-switcher history)
            item(prevYm, 27, 19, "Grocery Restock", "Zepto", 1_120, 0, ExpenseCategory.GROCERIES, PaymentMethod.UPI),
            item(prevYm, 24, 13, "South Indian Meals", "Swiggy", 310, 0, ExpenseCategory.FOOD, PaymentMethod.UPI),
            item(prevYm, 21, 18, "Airport Cab", "Uber", 920, 0, ExpenseCategory.TRANSPORT, PaymentMethod.UPI),
            item(prevYm, 18, 11, "Electricity Bill", "TSSPDCL", 1_740, 0, ExpenseCategory.BILLS, PaymentMethod.NET_BANKING),
            item(prevYm, 15, 16, "Cotton Kurta", "Myntra", 1_699, 0, ExpenseCategory.SHOPPING, PaymentMethod.CARD),
            item(prevYm, 12, 10, "Annual Blood Panel", "Tata 1mg", 1_499, 0, ExpenseCategory.HEALTH, PaymentMethod.UPI),
            item(prevYm, 8, 21, "OTT Renewal", "Netflix", 499, 0, ExpenseCategory.ENTERTAINMENT, PaymentMethod.CARD),
            item(prevYm, 3, 17, "Cutting Chai", "Corner Stall", 20, 0, ExpenseCategory.FOOD, PaymentMethod.CASH)
        )
    }
}
