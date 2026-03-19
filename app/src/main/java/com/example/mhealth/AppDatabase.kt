package com.example.mhealth

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

// Tell Room which entities (tables) belong to this database
@Database(entities = [HistoryRecord::class, Alert::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun historyDao(): HistoryDao
    abstract fun alertDao(): AlertDao

    // We use a "Companion Object" to ensure we only ever build ONE instance of the database.
    // Opening multiple connections at once can crash the app.
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mhealth_database"
                )
                .fallbackToDestructiveMigration() // Added to handle schema changes easily during development
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}