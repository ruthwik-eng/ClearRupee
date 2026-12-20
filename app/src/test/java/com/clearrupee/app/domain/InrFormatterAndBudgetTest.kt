package com.clearrupee.app.domain

import com.clearrupee.app.domain.model.BudgetHealth
import com.clearrupee.app.domain.model.BudgetKeys
import com.clearrupee.app.domain.model.BudgetStatus
import com.clearrupee.app.domain.model.BudgetValidator
import com.clearrupee.app.domain.util.InrFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InrFormatterAndBudgetTest {

    @Test
    fun formatsIndianNumberingWithCroresAndLakhs() {
        assertEquals("₹20", InrFormatter.formatPaise(2_000L))
        assertEquals("₹1,250.50", InrFormatter.formatPaise(125_050L))
        assertEquals("₹1,24,500", InrFormatter.formatPaise(12_450_000L))
        assertEquals("₹1,00,00,000", InrFormatter.formatPaise(1_000_000_000L))
        assertEquals("₹ •••••", InrFormatter.formatPaise(12_450_000L, masked = true))
    }

    @Test
    fun parsesRupeeStringsToExactPaise() {
        assertEquals(2_000L, InrFormatter.parseRupeesToPaise("20"))
        assertEquals(125_050L, InrFormatter.parseRupeesToPaise("₹1,250.50"))
        assertEquals(49_900L, InrFormatter.parseRupeesToPaise("INR 499"))
        assertNull(InrFormatter.parseRupeesToPaise("0"))
        assertNull(InrFormatter.parseRupeesToPaise("-50"))
        assertNull(InrFormatter.parseRupeesToPaise("abc"))
    }

    @Test
    fun computesBudgetHealthThresholdsAccurately() {
        val healthy = BudgetStatus("FOOD", "Food", spentPaise = 79_900L, limitPaise = 100_000L)
        assertEquals(BudgetHealth.HEALTHY, healthy.health)
        assertEquals(79, healthy.percentUsed)

        val warning = BudgetStatus("FOOD", "Food", spentPaise = 80_000L, limitPaise = 100_000L)
        assertEquals(BudgetHealth.WARNING, warning.health)
        assertEquals(80, warning.percentUsed)

        val over = BudgetStatus("FOOD", "Food", spentPaise = 105_000L, limitPaise = 100_000L)
        assertEquals(BudgetHealth.OVER_BUDGET, over.health)
        assertEquals(105, over.percentUsed)
        assertEquals(-5_000L, over.remainingPaise)
    }

    @Test
    fun rejectsCategoryOverflowAndOverallUnderAllocation() {
        val current = mapOf(
            BudgetKeys.OVERALL to 200_000L, // ₹2,000
            "FOOD" to 50_000L,              // ₹500
            "TRANSPORT" to 50_000L,         // ₹500
            "GROCERIES" to 20_000L,         // ₹200
            "BILLS" to 10_000L,             // ₹100
            "HEALTH" to 50_000L             // ₹500
        )

        // Raising Bills to ₹1,000 makes total ₹2,700 > ₹2,000 (max allowed is ₹300)
        val overflowError = BudgetValidator.validateBudgetUpdate(
            targetKey = "BILLS",
            newLimitPaise = 100_000L,
            currentBudgets = current,
            formatPaise = { InrFormatter.formatPaise(it) }
        )
        assertNotNull(overflowError)
        assertTrue(overflowError!!.contains("₹300"))

        // Raising Bills to ₹300 fits exactly (total ₹2,000)
        assertNull(
            BudgetValidator.validateBudgetUpdate(
                targetKey = "BILLS",
                newLimitPaise = 30_000L,
                currentBudgets = current,
                formatPaise = { InrFormatter.formatPaise(it) }
            )
        )

        // Lowering Overall below ₹1,800 (current sum) is rejected
        val underError = BudgetValidator.validateBudgetUpdate(
            targetKey = BudgetKeys.OVERALL,
            newLimitPaise = 150_000L,
            currentBudgets = current,
            formatPaise = { InrFormatter.formatPaise(it) }
        )
        assertNotNull(underError)
        assertTrue(underError!!.contains("₹1,800"))

        // Clearing a cap (0) is always allowed
        assertNull(
            BudgetValidator.validateBudgetUpdate(
                targetKey = "BILLS",
                newLimitPaise = 0L,
                currentBudgets = current,
                formatPaise = { InrFormatter.formatPaise(it) }
            )
        )
    }
}
