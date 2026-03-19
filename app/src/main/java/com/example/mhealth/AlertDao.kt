package com.example.mhealth

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY timestamp DESC")
    fun getAllAlerts(): Flow<List<Alert>>

    @Insert
    suspend fun insertAlert(alert: Alert)

    @Query("DELETE FROM alerts")
    suspend fun deleteAllAlerts()
}