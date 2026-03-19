package com.example.mhealth

import androidx.room.Entity
import androidx.room.PrimaryKey

// 1. @Entity tells Room to make a SQL table out of this class
@Entity(tableName = "history_records")
data class HistoryRecord(
    val type: RecordType,
    val time: String,
    val value: String,
    
    // 2. Every database table needs a unique ID for each row. 
    // autoGenerate = true means Room handles counting for you (1, 2, 3...)
    @PrimaryKey(autoGenerate = true) 
    val id: Int = 0 
)

enum class RecordType {
    HEART_RATE,
    STEPS,
    SPO2
}
