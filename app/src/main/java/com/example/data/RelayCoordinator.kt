package com.example.data

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ForwardedMessageEntity
import com.example.data.local.ForwardedMessageRepository
import com.example.data.network.ForwardingNetworkClient
import com.example.data.preferences.RelayPreferencesRepository
import com.example.domain.DeliveryStatus
import com.example.domain.ForwardingFilterMode
import com.example.domain.OtpExtractorAndFilter
import com.example.domain.RelayConfig
import com.example.domain.SimSlotFilter

class RelayCoordinator(
    private val context: Context,
    private val preferencesRepository: RelayPreferencesRepository,
    private val messageRepository: ForwardedMessageRepository,
    private val networkClient: ForwardingNetworkClient,
) {
    companion object {
        const val CHANNEL_SERVICE_ID = "sms_relay_service_channel"
        const val CHANNEL_ALERT_ID = "sms_relay_alert_channel"
    }

    suspend fun processIncomingSms(
        sender: String,
        body: String,
        subscriptionId: Int = -1,
        slotIndex: Int = -1,
        receivedAtMillis: Long = System.currentTimeMillis(),
    ) {
        val config = preferencesRepository.getCurrentConfig()
        if (!config.isRelayActive || config.isDeviceRevoked) return

        if (config.simSlotFilter != SimSlotFilter.ALL_SIMS && slotIndex >= 0) {
            if (config.simSlotFilter.slotIndex != slotIndex) {
                return
            }
        }

        val evaluation = OtpExtractorAndFilter.evaluate(sender, body, config)
        val simDisplay = buildSimDisplay(config, slotIndex)

        if (!evaluation.shouldForward) {
            if (evaluation.category != "Loop Guard") {
                messageRepository.insert(
                    ForwardedMessageEntity(
                        sender = sender,
                        body = body,
                        extractedOtp = evaluation.extractedOtp,
                        category = evaluation.category,
                        simNumber = simDisplay,
                        simSlotIndex = slotIndex,
                        destinationSummary = config.activeDestinationSummary(),
                        status = DeliveryStatus.FILTERED.name,
                        errorDetail = evaluation.reason,
                        receivedAtMillis = receivedAtMillis,
                    )
                )
            }
            return
        }

        val entity = dispatchToTelegram(
            config = config,
            sender = sender,
            body = body,
            extractedOtp = evaluation.extractedOtp,
            category = evaluation.category,
            simDisplay = simDisplay,
            slotIndex = slotIndex,
            receivedAtMillis = receivedAtMillis,
        )
        messageRepository.insert(entity)

        if (entity.deliveryStatus == DeliveryStatus.FORWARDED) {
            postForwardedAlertNotification(entity)
        }
    }

    suspend fun retryMessage(messageId: Long): Result<Unit> {
        val existing = messageRepository.getById(messageId)
            ?: return Result.failure(IllegalStateException("Message not found."))
        val config = preferencesRepository.getCurrentConfig()
        if (config.isDeviceRevoked) {
            return Result.failure(IllegalStateException("This device was removed by Admin."))
        }
        if (!config.hasValidTelegramDestination) {
            return Result.failure(IllegalStateException("Telegram Gateway credentials are not configured in Build Secrets."))
        }

        val simDisplay = existing.simNumber.ifBlank { buildSimDisplay(config, existing.simSlotIndex) }
        val updated = dispatchToTelegram(
            config = config,
            sender = existing.sender,
            body = existing.body,
            extractedOtp = existing.extractedOtp,
            category = existing.category,
            simDisplay = simDisplay,
            slotIndex = existing.simSlotIndex,
            receivedAtMillis = existing.receivedAtMillis,
        ).copy(id = existing.id)

        messageRepository.update(updated)
        return if (updated.deliveryStatus == DeliveryStatus.FAILED) {
            Result.failure(IllegalStateException(updated.errorDetail ?: "Retry failed."))
        } else {
            Result.success(Unit)
        }
    }

    suspend fun sendTestRelay(
        sender: String = "TEST-OTP",
        body: String = "Your XYZ Gateway verification code is 482910. Do not share it with anyone.",
    ): Result<ForwardedMessageEntity> {
        val config = preferencesRepository.getCurrentConfig()
        if (config.isDeviceRevoked) {
            return Result.failure(IllegalStateException("This device was removed by Admin and cannot forward messages."))
        }
        if (!config.hasValidTelegramDestination) {
            return Result.failure(IllegalStateException("Built-in Telegram Bot Token & Chat ID are not configured in AI Studio Secrets yet."))
        }
        val now = System.currentTimeMillis()
        val evaluation = OtpExtractorAndFilter.evaluate(
            sender = sender,
            body = body,
            config = config.copy(filterMode = ForwardingFilterMode.ALL_SMS),
        )
        val simDisplay = buildSimDisplay(config, 0)
        val entity = dispatchToTelegram(
            config = config,
            sender = sender,
            body = body,
            extractedOtp = evaluation.extractedOtp,
            category = "Test",
            simDisplay = simDisplay,
            slotIndex = 0,
            receivedAtMillis = now,
        )
        messageRepository.insert(entity)
        return if (entity.deliveryStatus == DeliveryStatus.FAILED) {
            Result.failure(IllegalStateException(entity.errorDetail ?: "Delivery failed."))
        } else {
            Result.success(entity)
        }
    }

    private suspend fun dispatchToTelegram(
        config: RelayConfig,
        sender: String,
        body: String,
        extractedOtp: String?,
        category: String,
        simDisplay: String,
        slotIndex: Int,
        receivedAtMillis: Long,
    ): ForwardedMessageEntity {
        if (!config.hasValidTelegramDestination) {
            return ForwardedMessageEntity(
                sender = sender,
                body = body,
                extractedOtp = extractedOtp,
                category = category,
                simNumber = simDisplay,
                simSlotIndex = slotIndex,
                destinationSummary = config.activeDestinationSummary(),
                telegramDelivered = false,
                status = DeliveryStatus.FAILED.name,
                errorDetail = "Telegram Bot Token or Channel ID missing",
                receivedAtMillis = receivedAtMillis,
            )
        }

        val htmlText = OtpExtractorAndFilter.formatTelegramMessage(
            sender = sender,
            body = body,
            extractedOtp = extractedOtp,
            simDisplay = simDisplay,
            receivedAtMillis = receivedAtMillis,
            config = config,
        )
        val result = networkClient.sendTelegramMessage(
            botToken = config.telegramBotToken,
            chatId = config.telegramChatId,
            htmlText = htmlText,
        )

        return ForwardedMessageEntity(
            sender = sender,
            body = body,
            extractedOtp = extractedOtp,
            category = category,
            simNumber = simDisplay,
            simSlotIndex = slotIndex,
            destinationSummary = config.activeDestinationSummary(),
            telegramDelivered = result.isSuccess,
            status = if (result.isSuccess) DeliveryStatus.FORWARDED.name else DeliveryStatus.FAILED.name,
            errorDetail = result.exceptionOrNull()?.message,
            receivedAtMillis = receivedAtMillis,
        )
    }

    private fun buildSimDisplay(config: RelayConfig, slotIndex: Int): String {
        val numberPart = config.fullSimNumber
        val slotPart = if (slotIndex >= 0) "SIM ${slotIndex + 1}" else ""
        return when {
            numberPart.isNotBlank() && slotPart.isNotBlank() -> "$numberPart ($slotPart)"
            numberPart.isNotBlank() -> numberPart
            slotPart.isNotBlank() -> slotPart
            config.simLabel.isNotBlank() -> config.simLabel
            else -> "Device SIM"
        }
    }

    private fun postForwardedAlertNotification(entity: ForwardedMessageEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (!entity.extractedOtp.isNullOrBlank()) {
            "OTP ${entity.extractedOtp} forwarded from ${entity.sender}"
        } else {
            "SMS forwarded from ${entity.sender}"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("Delivered to ${entity.destinationSummary}")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.notify((System.currentTimeMillis() % 10000).toInt() + 2000, notification)
    }
}
