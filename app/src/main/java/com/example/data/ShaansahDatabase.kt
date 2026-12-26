package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SaveSlotEntity::class], version = 1, exportSchema = false)
abstract class ShaansahDatabase : RoomDatabase() {
    abstract fun saveSlotDao(): SaveSlotDao

    companion object {
        @Volatile private var instance: ShaansahDatabase? = null

        fun getInstance(context: Context): ShaansahDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShaansahDatabase::class.java,
                    "shaansah_saves.db"
                ).build().also { instance = it }
            }
    }
}
