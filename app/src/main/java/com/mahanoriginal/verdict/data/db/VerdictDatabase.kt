package com.mahanoriginal.verdict.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [VerdictEntity::class], version = 1, exportSchema = false)
abstract class VerdictDatabase : RoomDatabase() {
    abstract fun verdictDao(): VerdictDao

    companion object {
        @Volatile
        private var INSTANCE: VerdictDatabase? = null

        fun getInstance(context: Context): VerdictDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VerdictDatabase::class.java,
                    "verdict_journal.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
