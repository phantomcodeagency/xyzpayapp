package com.example.domain

enum class ForwardingFilterMode(val title: String, val subtitle: String) {
    ALL_SMS("All Incoming SMS", "Forward every SMS & OTP received on this SIM"),
    OTP_ONLY("OTPs & Verification Only", "Forward only messages containing OTP or security codes"),
    KEYWORD_MATCH("Custom Keywords", "Forward only messages matching your keyword list"),
}

enum class SimSlotFilter(val label: String, val slotIndex: Int?) {
    ALL_SIMS("All SIMs", null),
    SIM_1("SIM 1", 0),
    SIM_2("SIM 2", 1),
}

enum class DeliveryStatus(val label: String) {
    FORWARDED("Forwarded"),
    FAILED("Failed"),
    FILTERED("Filtered"),
}

data class DetectedSimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val carrierName: String,
    val phoneNumber: String,
) {
    val displayLabel: String
        get() = buildString {
            append("SIM ${slotIndex + 1}")
            if (carrierName.isNotBlank()) append(" · $carrierName")
            if (phoneNumber.isNotBlank()) append(" ($phoneNumber)")
        }
}

data class RelayPermissionState(
    val receiveSmsGranted: Boolean = false,
    val readPhoneStateGranted: Boolean = false,
    val notificationsGranted: Boolean = true,
) {
    val canInterceptSms: Boolean
        get() = receiveSmsGranted
}

data class RelayConfig(
    val simCountryCode: String = "+91",
    val simNumber: String = "",
    val simLabel: String = "Primary SIM",
    val simSlotFilter: SimSlotFilter = SimSlotFilter.ALL_SIMS,
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val filterMode: ForwardingFilterMode = ForwardingFilterMode.ALL_SMS,
    val customKeywords: List<String> = listOf("OTP", "code", "bank", "verify"),
    val blockedSenders: List<String> = emptyList(),
    val includeSenderId: Boolean = true,
    val includeSimTag: Boolean = true,
    val pinOtpAtTop: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val appPinEnabled: Boolean = false,
    val appPinCode: String = "",
    val isRelayActive: Boolean = false,
    val activatedAtMillis: Long = 0L,
    val isDeviceRevoked: Boolean = false,
) {
    val fullSimNumber: String
        get() {
            val digits = simNumber.filter { it.isDigit() }
            return if (digits.isBlank()) "" else "$simCountryCode$digits"
        }

    val hasValidTelegramDestination: Boolean
        get() = telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()

    fun activeDestinationSummary(): String {
        return if (hasValidTelegramDestination) {
            "Built-in Telegram Gateway"
        } else {
            "Telegram Gateway not configured"
        }
    }
}
