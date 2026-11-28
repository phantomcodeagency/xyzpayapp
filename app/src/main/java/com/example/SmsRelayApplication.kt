package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.RelayCoordinator
import com.example.data.local.DeviceRegistryRepository
import com.example.data.local.ForwardedMessageRepository
import com.example.data.local.SmsRelayDatabase
import com.example.data.network.ForwardingNetworkClient
import com.example.data.preferences.RelayPreferencesRepository
import com.example.data.telephony.DeviceTelemetryHelper

class SmsRelayApplication : Application() {

    lateinit var database: SmsRelayDatabase
        private set
    lateinit var messageRepository: ForwardedMessageRepository
        private set
    lateinit var preferencesRepository: RelayPreferencesRepository
        private set
    lateinit var networkClient: ForwardingNetworkClient
        private set
    lateinit var relayCoordinator: RelayCoordinator
        private set
    lateinit var deviceRegistryRepository: DeviceRegistryRepository
        private set
    lateinit var currentDeviceId: String
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        database = SmsRelayDatabase.getInstance(this)
        messageRepository = ForwardedMessageRepository(database.forwardedMessageDao())
        preferencesRepository = RelayPreferencesRepository(this)
        networkClient = ForwardingNetworkClient()
        relayCoordinator = RelayCoordinator(
            context = this,
            preferencesRepository = preferencesRepository,
            messageRepository = messageRepository,
            networkClient = networkClient,
        )
        deviceRegistryRepository = DeviceRegistryRepository(database.connectedDeviceDao())
        currentDeviceId = DeviceTelemetryHelper.resolveDeviceId(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val serviceChannel = NotificationChannel(
                RelayCoordinator.CHANNEL_SERVICE_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }

            val alertChannel = NotificationChannel(
                RelayCoordinator.CHANNEL_ALERT_ID,
                getString(R.string.notification_alert_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_alert_channel_desc)
            }

            manager.createNotificationChannel(serviceChannel)
            manager.createNotificationChannel(alertChannel)
        }
    }
}
