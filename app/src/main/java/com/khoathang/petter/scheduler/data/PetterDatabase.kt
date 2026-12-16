package com.khoathang.petter.scheduler.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TaskEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PetterDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var INSTANCE: PetterDatabase? = null

        fun getInstance(context: Context): PetterDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PetterDatabase::class.java,
                    "petter.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
