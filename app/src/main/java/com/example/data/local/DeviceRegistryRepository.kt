package com.example.data.local

import kotlinx.coroutines.flow.Flow

class DeviceRevokedException : IllegalStateException(
    "This device was removed by Admin and cannot post status updates."
)

class DeviceRegistryRepository(
    private val dao: ConnectedDeviceDao,
) {
    private fun sanitizeId(rawId: String): String {
        return rawId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(128)
    }

    fun observeDevices(): Flow<List<ConnectedDeviceEntity>> = dao.observeActiveDevices()

    suspend fun upsertDeviceHeartbeat(
        deviceId: String,
        deviceName: String,
        simNumber: String,
        simLabel: String,
        relayState: String,
        onlineStatus: String,
        forwardedCount: Long,
        networkType: String,
        batteryLevel: Int,
    ): Result<Unit> {
        val cleanId = sanitizeId(deviceId)
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Invalid device ID."))
        }
        val existing = dao.getById(cleanId)
        if (existing?.isRevoked == true) {
            return Result.failure(DeviceRevokedException())
        }

        val now = System.currentTimeMillis()
        val entity = ConnectedDeviceEntity(
            id = cleanId,
            deviceName = deviceName.trim().ifEmpty { "Android Device" }.take(100),
            simNumber = simNumber.trim().take(30),
            simLabel = simLabel.trim().take(60),
            relayState = if (relayState == "ACTIVE") "ACTIVE" else "STANDBY",
            onlineStatus = if (onlineStatus == "ONLINE") "ONLINE" else "OFFLINE",
            forwardedCount = forwardedCount.coerceIn(0L, 10_000_000L),
            networkType = networkType.trim().ifEmpty { "Unknown" }.take(30),
            batteryLevel = batteryLevel.coerceIn(0, 100),
            lastHeartbeatAtMillis = now,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            isRevoked = false,
        )
        dao.upsert(entity)
        return Result.success(Unit)
    }

    suspend fun markDeviceOffline(deviceId: String): Result<Unit> {
        val cleanId = sanitizeId(deviceId)
        if (cleanId.isNotEmpty()) {
            dao.markOffline(cleanId, System.currentTimeMillis())
        }
        return Result.success(Unit)
    }

    suspend fun removeDevice(deviceId: String): Result<Unit> {
        val cleanId = sanitizeId(deviceId)
        if (cleanId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Device ID must not be blank."))
        }
        dao.markRevoked(cleanId, System.currentTimeMillis())
        return Result.success(Unit)
    }
}
