package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.SmsRelayApplication
import com.example.data.telephony.SimDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val subscriptionId = extractSubscriptionId(intent)
        val slotIndex = SimDetector.resolveSlotIndex(context, subscriptionId)
        val receivedAt = System.currentTimeMillis()

        // Group multipart SMS PDUs by sender
        val groupedBodies = linkedMapOf<String, StringBuilder>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "Unknown"
            val builder = groupedBodies.getOrPut(sender) { StringBuilder() }
            builder.append(sms.displayMessageBody ?: sms.messageBody ?: "")
        }

        val app = context.applicationContext as? SmsRelayApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                for ((sender, bodyBuilder) in groupedBodies) {
                    app.relayCoordinator.processIncomingSms(
                        sender = sender,
                        body = bodyBuilder.toString(),
                        subscriptionId = subscriptionId,
                        slotIndex = slotIndex,
                        receivedAtMillis = receivedAt,
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun extractSubscriptionId(intent: Intent): Int {
        val keys = listOf(
            "android.telephony.extra.SUBSCRIPTION_INDEX",
            "subscription",
            "Subscription",
        )
        for (key in keys) {
            val value = intent.getIntExtra(key, -1)
            if (value >= 0) return value
        }
        return -1
    }
}
