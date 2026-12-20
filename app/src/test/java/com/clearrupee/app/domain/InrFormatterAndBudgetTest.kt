package com.clearrupee.app.domain

import com.clearrupee.app.domain.model.BudgetHealth
import com.clearrupee.app.domain.model.BudgetStatus
import com.clearrupee.app.domain.util.InrFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
