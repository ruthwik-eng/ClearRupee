package com.clearrupee.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY occurredAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE monthKey = :monthKey ORDER BY occurredAtMillis DESC, id DESC")
    fun observeByMonth(monthKey: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY occurredAtMillis DESC, id DESC")
    suspend fun getAllOnce(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE source = :source")
    suspend fun getBySource(source: com.clearrupee.app.domain.model.ExpenseSource): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE monthKey = :monthKey ORDER BY occurredAtMillis DESC, id DESC")
    suspend fun getByMonthOnce(monthKey: String): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE occurredAtMillis >= :startMillis AND occurredAtMillis < :endExclusiveMillis ORDER BY occurredAtMillis DESC, id DESC")
    suspend fun getByDateRangeOnce(startMillis: Long, endExclusiveMillis: Long): List<ExpenseEntity>

    @Query("SELECT COUNT(*) FROM expenses")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ExpenseEntity>)

    @Update
    suspend fun update(entity: ExpenseEntity)

    @Delete
    suspend fun delete(entity: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
