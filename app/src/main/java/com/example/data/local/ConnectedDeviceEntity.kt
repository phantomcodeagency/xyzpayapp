package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "connected_devices")
data class ConnectedDeviceEntity(
    @PrimaryKey val id: String,
    val deviceName: String,
    val simNumber: String,
    val simLabel: String,
    val relayState: String,
    val onlineStatus: String,
    val forwardedCount: Long,
    val networkType: String,
    val batteryLevel: Int,
    val lastHeartbeatAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isRevoked: Boolean = false,
) {
    fun isCurrentlyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (onlineStatus != "ONLINE" || isRevoked) return false
        return (nowMillis - lastHeartbeatAtMillis) <= HEARTBEAT_ONLINE_WINDOW_MILLIS
    }

    val isGatewayActive: Boolean
        get() = relayState == "ACTIVE"

    companion object {
        const val HEARTBEAT_ONLINE_WINDOW_MILLIS = 90_000L
    }
}
