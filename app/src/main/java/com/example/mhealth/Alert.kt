package com.example.mhealth

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AlertType {
    FALL_DETECTED,
    STEP_GOAL,
    ABNORMAL_HR,
    SEDENTARY_ALERT
}

@Entity(tableName = "alerts")
data class Alert(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: AlertType,
    val title: String,
    val message: String,
    val timeAgo: String,
    val timestamp: Long = System.currentTimeMillis()
)