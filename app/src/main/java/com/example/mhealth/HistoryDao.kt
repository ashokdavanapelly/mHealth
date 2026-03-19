package com.example.mhealth

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface HistoryDao {

    // 1. Save a new reading (e.g., when the user measures their heart rate)
    @Insert
    suspend fun insertRecord(record: HistoryRecord)

    // 2. Get all records of a specific type (e.g., ONLY Heart Rate, or ONLY Steps)
    // Ordered by highest ID first, so the newest records appear at the top of your list!
    @Query("SELECT * FROM history_records WHERE type = :recordType ORDER BY id DESC")
    suspend fun getRecordsByType(recordType: RecordType): List<HistoryRecord>

    // 3. Optional: Clear all history
    @Query("DELETE FROM history_records")
    suspend fun clearAll()
}
