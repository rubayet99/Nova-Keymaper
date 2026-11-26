package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        GameEntity::class,
        ProfileEntity::class,
        ControlEntity::class,
        SensitivityEntity::class,
        DeviceSnapshotEntity::class,
        SessionEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NovaDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun gameDao(): GameDao
    abstract fun deviceSnapshotDao(): DeviceSnapshotDao
    abstract fun sessionDao(): SessionDao

    companion object {
        private const val DATABASE_NAME = "nova_keymapper.db"

        @Volatile
        private var instance: NovaDatabase? = null

        fun getInstance(context: Context): NovaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
    }
}
