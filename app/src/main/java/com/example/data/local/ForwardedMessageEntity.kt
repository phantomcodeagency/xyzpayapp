package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.DeliveryStatus

@Entity(tableName = "forwarded_messages")
data class ForwardedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sender: String,
    val body: String,
    val extractedOtp: String? = null,
    val category: String = "General",
    val simNumber: String = "",
    val simSlotIndex: Int = -1,
    val destinationSummary: String = "",
    val telegramDelivered: Boolean = false,
    val status: String = DeliveryStatus.FORWARDED.name,
    val errorDetail: String? = null,
    val receivedAtMillis: Long = System.currentTimeMillis(),
) {
    val deliveryStatus: DeliveryStatus
        get() = DeliveryStatus.entries.firstOrNull { it.name == status } ?: DeliveryStatus.FAILED
}
