package com.clearrupee.app.domain

import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.parser.LocalIndianSmsParser
import com.clearrupee.app.domain.parser.ParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalIndianSmsParserTest {

    private val parser = LocalIndianSmsParser()

    @Test
    fun parsesHdfcUpiDebitWithCommasAndPaise() {
        val sms = "HDFC Bank: Rs. 1,250.50 debited from A/c XX4821 via UPI to Swiggy on 19-Dec-26. Ref No 63521489."
        val result = parser.parse(sms)
        assertTrue(result is ParseResult.Success)
        val draft = (result as ParseResult.Success).draft
        assertEquals(125_050L, draft.amountPaise)
        assertEquals("Swiggy", draft.merchant)
        assertEquals(ExpenseCategory.FOOD, draft.category)
        assertEquals(PaymentMethod.UPI, draft.paymentMethod)
    }

    @Test
    fun parsesIciciCreditCardAlert() {
        val sms = "INR 1,849.00 spent on ICICI Bank Credit Card XX9012 at Amazon India on 16-Dec-26."
        val result = parser.parse(sms)
        assertTrue(result is ParseResult.Success)
        val draft = (result as ParseResult.Success).draft
        assertEquals(184_900L, draft.amountPaise)
        assertEquals("Amazon India", draft.merchant)
        assertEquals(ExpenseCategory.SHOPPING, draft.category)
        assertEquals(PaymentMethod.CARD, draft.paymentMethod)
    }

    @Test
    fun parsesSbiUpiInfoPattern() {
        val sms = "Dear UPI user A/C X1234 debited by ₹45 on 19Dec26 Info: UPI/987654321/Chai Point Ref 112233."
        val result = parser.parse(sms)
        assertTrue(result is ParseResult.Success)
        val draft = (result as ParseResult.Success).draft
        assertEquals(4_500L, draft.amountPaise)
        assertEquals("Chai Point", draft.merchant)
        assertEquals(ExpenseCategory.FOOD, draft.category)
        assertEquals(PaymentMethod.UPI, draft.paymentMethod)
    }

    @Test
    fun parsesAxisPhonePeGroceryPayment() {
        val sms = "Rs 840 paid to blinkit@ybl via PhonePe from Axis Bank A/c XX7712 on 18-Dec."
        val result = parser.parse(sms)
        assertTrue(result is ParseResult.Success)
        val draft = (result as ParseResult.Success).draft
        assertEquals(84_000L, draft.amountPaise)
        assertEquals("Blinkit", draft.merchant)
        assertEquals(ExpenseCategory.GROCERIES, draft.category)
        assertEquals(PaymentMethod.UPI, draft.paymentMethod)
    }

    @Test
    fun rejectsOtpMessage() {
        val sms = "Your OTP for HDFC Bank txn of Rs. 2,500 is 482910. Do not share this code with anyone."
        val result = parser.parse(sms)
        assertTrue(result is ParseResult.Failure)
    }

    @Test
    fun rejectsCreditSalaryMessage() {
        val sms = "Your A/c XX4821 has been credited with INR 75,000.00 towards Salary on 01-Dec-26."
        val result = parser.parse(sms)
        assertTrue(result is ParseResult.Failure)
    }
}
