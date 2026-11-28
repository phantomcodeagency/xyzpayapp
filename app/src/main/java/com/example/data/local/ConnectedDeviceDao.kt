package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ConnectedDeviceDao {

    @Query("SELECT * FROM connected_devices WHERE isRevoked = 0 ORDER BY lastHeartbeatAtMillis DESC")
    fun observeActiveDevices(): Flow<List<ConnectedDeviceEntity>>

    @Query("SELECT * FROM connected_devices WHERE id = :deviceId LIMIT 1")
    suspend fun getById(deviceId: String): ConnectedDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: ConnectedDeviceEntity)

    @Query(
        "UPDATE connected_devices SET onlineStatus = 'OFFLINE', updatedAtMillis = :nowMillis WHERE id = :deviceId AND isRevoked = 0"
    )
    suspend fun markOffline(deviceId: String, nowMillis: Long)

    @Query(
        "UPDATE connected_devices SET isRevoked = 1, onlineStatus = 'OFFLINE', relayState = 'STANDBY', updatedAtMillis = :nowMillis WHERE id = :deviceId"
    )
    suspend fun markRevoked(deviceId: String, nowMillis: Long)
}
