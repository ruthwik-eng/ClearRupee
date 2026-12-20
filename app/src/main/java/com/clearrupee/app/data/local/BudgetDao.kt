package com.clearrupee.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE monthKey = :monthKey OR monthKey = 'DEFAULT'")
    fun observeForMonthAndDefaults(monthKey: String): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE monthKey = :monthKey AND categoryKey = :categoryKey")
    suspend fun delete(monthKey: String, categoryKey: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}
