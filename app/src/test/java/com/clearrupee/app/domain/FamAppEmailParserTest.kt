package com.clearrupee.app.domain

import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import com.clearrupee.app.domain.model.TransactionType
import com.clearrupee.app.domain.parser.FamAppEmailParser
import com.clearrupee.app.domain.parser.FamAppParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class FamAppEmailParserTest {

    @Test
    fun parsesPlainTextFamAppReceiptDespiteOtpDisclaimer() {
        val body = """
            Hey Sample User,

            You have successfully paid
            ₹2.0
            to Google Play

            Transaction ID : FMPIB0000000001
            Date : 11:03 PM IST, 18 December 2026
            Updated Balance : ₹67.06

            If this was not done by you, call us and report this at +91 8000000000 or email us at support@famapp.in
            Best, Fam.

            Disclaimer: Please do not share your FamApp OTP, card details and any confidential information with anyone even if they claim to be from Fam.
        """.trimIndent()

        val result = FamAppEmailParser.parseEmail(
            subject = "Your payment of ₹2.0 is successful",
            body = body,
            isHtml = false,
            receivedAtMillis = 0L,
            messageId = "<msg-1@famapp.in>"
        )

        assertTrue("Expected Parsed result, got $result", result is FamAppParseResult.Parsed)
        val expense = (result as FamAppParseResult.Parsed).expense
        assertEquals(200L, expense.amountPaise)
        assertEquals("Google Play", expense.merchant)
        assertEquals("Google Play", expense.title)
        assertEquals(ExpenseCategory.ENTERTAINMENT, expense.category)
        assertEquals(PaymentMethod.UPI, expense.paymentMethod)
        assertEquals(ExpenseSource.EMAIL_SYNC, expense.source)
        assertEquals("famapp:FMPIB0000000001", expense.externalId)
        assertTrue(expense.note.contains("FMPIB0000000001"))

        val ist = Instant.ofEpochMilli(expense.occurredAtMillis).atZone(ZoneId.of("Asia/Kolkata"))
        assertEquals(2026, ist.year)
        assertEquals(12, ist.monthValue)
        assertEquals(18, ist.dayOfMonth)
        assertEquals(23, ist.hour)
        assertEquals(3, ist.minute)
    }

    @Test
    fun parsesHtmlFamAppReceiptWithEntityAndTableRows() {
        val html = """
            <html>
              <head><style>.muted { color: #888; }</style></head>
              <body>
                <p>Hey Sample User,</p>
                <p>You have successfully paid</p>
                <h1>&#8377;1,250.50</h1>
                <p>to <strong>Swiggy</strong></p>
                <table>
                  <tr><td>Transaction ID :</td><td>FMPIB9988776655</td></tr>
                  <tr><td>Date :</td><td>9:15 AM IST, 19 December 2026</td></tr>
                  <tr><td>Updated Balance :</td><td>&#8377;3,400.00</td></tr>
                </table>
                <p>Disclaimer: Please do not share your FamApp OTP or card details.</p>
              </body>
            </html>
        """.trimIndent()

        val result = FamAppEmailParser.parseEmail(
            subject = "Your payment of ₹1,250.50 is successful",
            body = html,
            isHtml = true,
            receivedAtMillis = 0L
        )

        assertTrue("Expected Parsed result, got $result", result is FamAppParseResult.Parsed)
        val expense = (result as FamAppParseResult.Parsed).expense
        assertEquals(125_050L, expense.amountPaise)
        assertEquals("Swiggy", expense.merchant)
        assertEquals(ExpenseCategory.FOOD, expense.category)
        assertEquals("famapp:FMPIB9988776655", expense.externalId)
    }

    @Test
    fun skipsOtpAndFailedEmailsAndParsesRefundAndReceivedAsIncome() {
        val otp = FamAppEmailParser.parseEmail(
            subject = "Your FamApp OTP is 123456",
            body = "Use OTP 123456 to log in. Do not share this code.",
            isHtml = false,
            receivedAtMillis = 1000L
        )
        assertTrue(otp is FamAppParseResult.Skipped)

        val failed = FamAppEmailParser.parseEmail(
            subject = "Your payment of ₹50 failed",
            body = "Payment failed due to timeout.",
            isHtml = false,
            receivedAtMillis = 1000L
        )
        assertTrue(failed is FamAppParseResult.Skipped)

        val refund = FamAppEmailParser.parseEmail(
            subject = "Refund of ₹150.00 credited",
            body = "₹150.00 has been refunded to your FamApp wallet.\nTransaction ID : FMREF123456\nDisclaimer: Please do not share OTP.",
            isHtml = false,
            receivedAtMillis = 1000L
        )
        assertTrue("Expected refund Parsed, got $refund", refund is FamAppParseResult.Parsed)
        val refundExpense = (refund as FamAppParseResult.Parsed).expense
        assertEquals(TransactionType.INCOME, refundExpense.type)
        assertEquals(15_000L, refundExpense.amountPaise)
        assertEquals("famapp:FMREF123456", refundExpense.externalId)

        val received = FamAppEmailParser.parseEmail(
            subject = "You received ₹500.0 from Sample Friend",
            body = "Hey User, you have received ₹500.0 from Sample Friend at 6:30 PM IST, 19 December 2026\nTransaction ID : FMRCV987654",
            isHtml = false,
            receivedAtMillis = 1000L
        )
        assertTrue("Expected received Parsed, got $received", received is FamAppParseResult.Parsed)
        val receivedExpense = (received as FamAppParseResult.Parsed).expense
        assertEquals(TransactionType.INCOME, receivedExpense.type)
        assertEquals(50_000L, receivedExpense.amountPaise)
        assertEquals("Sample Friend", receivedExpense.title)
        assertEquals("famapp:FMRCV987654", receivedExpense.externalId)
    }

    @Test
    fun stripsInlineTimestampFromPlainTextFamAppMerchant() {
        val body = """
            Hey Sample User,
            You have successfully paid ₹2.0 to Google Play at 11:03 PM IST, 18 December 2026
            Transaction ID: FMPIB0000000042
            Updated Balance: ₹67.06
            Disclaimer: Please do not share your FamApp OTP or card details.
        """.trimIndent()

        val result = FamAppEmailParser.parseEmail(
            subject = "Your payment of ₹2.0 is successful",
            body = body,
            isHtml = false,
            receivedAtMillis = 0L
        )

        assertTrue("Expected Parsed result, got $result", result is FamAppParseResult.Parsed)
        val expense = (result as FamAppParseResult.Parsed).expense
        assertEquals(200L, expense.amountPaise)
        assertEquals("Google Play", expense.merchant)
        assertEquals("Google Play", expense.title)
        assertEquals(ExpenseCategory.ENTERTAINMENT, expense.category)
        assertEquals("famapp:FMPIB0000000042", expense.externalId)
        val ist = Instant.ofEpochMilli(expense.occurredAtMillis).atZone(ZoneId.of("Asia/Kolkata"))
        assertEquals(2026, ist.year)
        assertEquals(12, ist.monthValue)
        assertEquals(18, ist.dayOfMonth)
        assertEquals(23, ist.hour)
        assertEquals(3, ist.minute)
    }

    @Test
    fun parsesFamXSuccessfullyReceivedHtmlEmail() {
        val html = """
            <html>
              <body>
                <p>Hey Sample User,</p>
                <p>You have successfully received</p>
                <h1>&#8377;60.0</h1>
                <p>from <strong>Sample Sender</strong></p>
                <table>
                  <tr><td>Transaction ID :</td><td>FMRCV0000000060</td></tr>
                  <tr><td>Date :</td><td>11:13 PM IST, 16 December 2026</td></tr>
                  <tr><td>Updated Balance :</td><td>&#8377;127.06</td></tr>
                </table>
                <p>Disclaimer: Please do not share your FamApp OTP or card details.</p>
              </body>
            </html>
        """.trimIndent()

        val result = FamAppEmailParser.parseEmail(
            subject = "You received ₹60.0 in your FamX account",
            body = html,
            isHtml = true,
            receivedAtMillis = 0L
        )

        assertTrue("Expected Parsed result, got $result", result is FamAppParseResult.Parsed)
        val expense = (result as FamAppParseResult.Parsed).expense
        assertEquals(TransactionType.INCOME, expense.type)
        assertEquals(6_000L, expense.amountPaise)
        assertEquals("Sample Sender", expense.title)
        assertEquals("famapp:FMRCV0000000060", expense.externalId)
        val ist = Instant.ofEpochMilli(expense.occurredAtMillis).atZone(ZoneId.of("Asia/Kolkata"))
        assertEquals(2026, ist.year)
        assertEquals(12, ist.monthValue)
        assertEquals(16, ist.dayOfMonth)
        assertEquals(23, ist.hour)
        assertEquals(13, ist.minute)
    }

    @Test
    fun matchesFamAppSenderHeader() {
        assertTrue(FamAppEmailParser.isMatchingSender("FamApp <no-reply@famapp.in>"))
        assertTrue(FamAppEmailParser.isMatchingSender("NO-REPLY@FAMAPP.IN"))
        assertFalse(FamAppEmailParser.isMatchingSender("someone@example.com"))
    }
}
