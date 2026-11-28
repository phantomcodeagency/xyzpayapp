package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SmsRelayApplication
import com.example.data.RelayCoordinator
import com.example.data.local.DeviceRevokedException
import com.example.data.telephony.DeviceTelemetryHelper
import com.example.domain.RelayConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RelayForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val app = application as SmsRelayApplication
        startInForeground(buildNotification(RelayConfig(isRelayActive = true), 0))

        serviceScope.launch {
            combine(
                app.preferencesRepository.configFlow,
                app.messageRepository.forwardedCount,
            ) { config, count -> config to count }.collect { (config, count) ->
                if (!config.isRelayActive || config.isDeviceRevoked) {
                    if (!config.isDeviceRevoked) {
                        app.deviceRegistryRepository.upsertDeviceHeartbeat(
                            deviceId = app.currentDeviceId,
                            deviceName = DeviceTelemetryHelper.resolveDeviceName(),
                            simNumber = config.fullSimNumber,
                            simLabel = config.simLabel,
                            relayState = "STANDBY",
                            onlineStatus = "ONLINE",
                            forwardedCount = count.toLong(),
                            networkType = DeviceTelemetryHelper.readNetworkType(this@RelayForegroundService),
                            batteryLevel = DeviceTelemetryHelper.readBatteryPercent(this@RelayForegroundService),
                        )
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(NOTIFICATION_ID, buildNotification(config, count))
                }
            }
        }

        // Periodic 30-second local heartbeat while gateway is active and not revoked
        serviceScope.launch(Dispatchers.IO) {
            while (isActive) {
                val config = app.preferencesRepository.getCurrentConfig()
                if (config.isDeviceRevoked) {
                    app.preferencesRepository.updateConfig {
                        it.copy(isRelayActive = false, activatedAtMillis = 0L)
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                val count = runCatching { app.messageRepository.forwardedCount.first() }.getOrDefault(0)
                val result = app.deviceRegistryRepository.upsertDeviceHeartbeat(
                    deviceId = app.currentDeviceId,
                    deviceName = DeviceTelemetryHelper.resolveDeviceName(),
                    simNumber = config.fullSimNumber,
                    simLabel = config.simLabel,
                    relayState = if (config.isRelayActive) "ACTIVE" else "STANDBY",
                    onlineStatus = "ONLINE",
                    forwardedCount = count.toLong(),
                    networkType = DeviceTelemetryHelper.readNetworkType(this@RelayForegroundService),
                    batteryLevel = DeviceTelemetryHelper.readBatteryPercent(this@RelayForegroundService),
                )
                if (result.exceptionOrNull() is DeviceRevokedException) {
                    app.preferencesRepository.updateConfig {
                        it.copy(isRelayActive = false, activatedAtMillis = 0L, isDeviceRevoked = true)
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                delay(30_000L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PAUSE_RELAY) {
            val app = application as SmsRelayApplication
            serviceScope.launch {
                app.preferencesRepository.updateConfig {
                    it.copy(isRelayActive = false, activatedAtMillis = 0L)
                }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(config: RelayConfig, forwardedCount: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val pauseIntent = Intent(this, RelayForegroundService::class.java).apply {
            action = ACTION_PAUSE_RELAY
        }
        val pausePending = PendingIntent.getService(
            this,
            1,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val simText = config.fullSimNumber.ifBlank { config.simLabel }
        val destText = config.activeDestinationSummary()

        return NotificationCompat.Builder(this, RelayCoordinator.CHANNEL_SERVICE_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("XYZ Gateway Active • $forwardedCount forwarded")
            .setContentText("From $simText → $destText")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, "Pause Relay", pausePending)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_PAUSE_RELAY = "com.example.action.PAUSE_RELAY"

        fun start(context: Context) {
            val intent = Intent(context, RelayForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RelayForegroundService::class.java))
        }
    }
}
