package com.clearrupee.app.data

import com.clearrupee.app.data.export.CsvExporter
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CsvExporterTest {

    @Test
    fun escapesCommasQuotesAndNewlinesPerRfc4180() {
        assertEquals("Masala Chai", CsvExporter.escapeCsvField("Masala Chai"))
        assertEquals("\"Chai, Samosa\"", CsvExporter.escapeCsvField("Chai, Samosa"))
        assertEquals("\"Item \"\"X\"\"\"", CsvExporter.escapeCsvField("Item \"X\""))
        assertEquals("\"Line 1\nLine 2\"", CsvExporter.escapeCsvField("Line 1\nLine 2"))
    }

    @Test
    fun exportsHeaderAndFormattedRows() {
        val millis = LocalDate.of(2026, 12, 19)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val expense = Expense(
            id = 1L,
            title = "Masala Chai, Special",
            merchant = "Chai \"Point\"",
            amountPaise = 4_550L,
            category = ExpenseCategory.FOOD,
            paymentMethod = PaymentMethod.UPI,
            source = ExpenseSource.MANUAL,
            note = "Paid with friend",
            occurredAtMillis = millis,
            monthKey = "2026-12"
        )

        val csv = CsvExporter.exportToCsv(listOf(expense))
        val lines = csv.trim().split("\r\n")
        assertEquals(2, lines.size)
        assertEquals("Date,Title,Merchant,Category,Payment Method,Source,Amount INR,Note", lines[0])
        assertTrue(lines[1].contains("\"Masala Chai, Special\""))
        assertTrue(lines[1].contains("\"Chai \"\"Point\"\"\""))
        assertTrue(lines[1].contains(",45.50,"))
    }
}
