package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ForwardedMessageEntity::class, ConnectedDeviceEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class SmsRelayDatabase : RoomDatabase() {
    abstract fun forwardedMessageDao(): ForwardedMessageDao
    abstract fun connectedDeviceDao(): ConnectedDeviceDao

    companion object {
        @Volatile
        private var instance: SmsRelayDatabase? = null

        fun getInstance(context: Context): SmsRelayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmsRelayDatabase::class.java,
                    "sms_relay.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
