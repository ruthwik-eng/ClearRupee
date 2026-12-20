package com.clearrupee.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.clearrupee.app.data.local.ClearRupeeDatabase
import com.clearrupee.app.data.repository.RoomExpenseRepository
import com.clearrupee.app.domain.model.Expense
import com.clearrupee.app.domain.model.ExpenseCategory
import com.clearrupee.app.domain.model.ExpenseSource
import com.clearrupee.app.domain.model.PaymentMethod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomExpenseRepositoryTest {

    private lateinit var database: ClearRupeeDatabase
    private lateinit var repository: RoomExpenseRepository

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ClearRupeeDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = RoomExpenseRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertRenameAndDeleteExpense() = runTest {
        val millis = LocalDate.of(2026, 12, 19)
            .atTime(17, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val id = repository.upsertExpense(
            Expense(
                title = "Item X",
                merchant = "Corner Stall",
                amountPaise = 2_000L,
                category = ExpenseCategory.FOOD,
                paymentMethod = PaymentMethod.CASH,
                source = ExpenseSource.MANUAL,
                occurredAtMillis = millis,
                monthKey = "2026-12"
            )
        )

        val inserted = repository.observeExpensesForMonth("2026-12").first().single()
        assertEquals(id, inserted.id)
        assertEquals("Item X", inserted.title)

        // Rename "Item X" -> "Masala Chai"
        repository.upsertExpense(inserted.copy(title = "Masala Chai"))
        val updated = repository.observeExpensesForMonth("2026-12").first().single()
        assertEquals("Masala Chai", updated.title)
        assertEquals(2_000L, updated.amountPaise)

        // Delete
        repository.deleteExpense(updated)
        assertTrue(repository.observeAllExpenses().first().isEmpty())
    }

    @Test
    fun seedsDemoDataAndClearsCleanly() = runTest {
        repository.seedDemoData("2026-12")
        val all = repository.observeAllExpenses().first()
        assertEquals(24, all.size)

        val decOnly = repository.observeExpensesForMonth("2026-12").first()
        assertEquals(16, decOnly.size)

        repository.clearAllData()
        assertTrue(repository.observeAllExpenses().first().isEmpty())
    }

    @Test
    fun insertIfAbsentDeduplicatesByExternalIdAndAllowsMultipleNulls() = runTest {
        val millis = LocalDate.of(2026, 12, 18)
            .atTime(23, 3)
            .atZone(ZoneId.of("Asia/Kolkata"))
            .toInstant()
            .toEpochMilli()

        val synced = Expense(
            title = "Google Play",
            merchant = "Google Play",
            amountPaise = 200L,
            category = ExpenseCategory.ENTERTAINMENT,
            paymentMethod = PaymentMethod.UPI,
            source = ExpenseSource.EMAIL_SYNC,
            occurredAtMillis = millis,
            monthKey = "2026-12",
            externalId = "famapp:FMPIB0000000001"
        )

        assertTrue(repository.insertIfAbsent(synced))
        assertTrue(!repository.insertIfAbsent(synced))

        val manual1 = synced.copy(source = ExpenseSource.MANUAL, externalId = null)
        val manual2 = synced.copy(source = ExpenseSource.MANUAL, externalId = null)
        assertTrue(repository.insertIfAbsent(manual1))
        assertTrue(repository.insertIfAbsent(manual2))

        assertEquals(3, repository.observeAllExpenses().first().size)
    }
}
