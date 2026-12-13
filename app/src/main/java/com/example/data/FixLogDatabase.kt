package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ObservationEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FixLogDatabase : RoomDatabase() {
    abstract fun observationDao(): ObservationDao

    companion object {
        @Volatile
        private var INSTANCE: FixLogDatabase? = null

        fun getInstance(context: Context): FixLogDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FixLogDatabase::class.java,
                    "fixlog_observations.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
