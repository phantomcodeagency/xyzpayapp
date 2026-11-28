package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SmsRelayApplication
import com.example.data.local.ForwardedMessageEntity
import com.example.data.security.AdminCredentialManager
import com.example.data.security.AdminCredentialRecord
import com.example.data.telephony.SimDetector
import com.example.domain.CountryCodes
import com.example.domain.DeliveryStatus
import com.example.domain.DetectedSimInfo
import com.example.domain.ForwardingFilterMode
import com.example.domain.MobileNumberValidator
import com.example.domain.MobileValidationResult
import com.example.domain.RelayConfig
import com.example.domain.RelayPermissionState
import com.example.domain.SimSlotFilter
import com.example.service.RelayForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RelayTab(val label: String) {
    RELAY("Relay"),
    LOGS("Inbox"),
    RULES("Rules"),
}

enum class LogFilterChip(val label: String) {
    ALL("All"),
    OTP_ONLY("OTPs"),
    FORWARDED("Forwarded"),
    FAILED("Failed"),
}

data class UiFeedback(
    val message: String,
    val isError: Boolean = false,
)

data class RelayUiState(
    val config: RelayConfig = RelayConfig(),
    val adminCredentials: AdminCredentialRecord = AdminCredentialRecord(),
    val allMessages: List<ForwardedMessageEntity> = emptyList(),
    val filteredMessages: List<ForwardedMessageEntity> = emptyList(),
    val detectedSims: List<DetectedSimInfo> = emptyList(),
    val permissions: RelayPermissionState = RelayPermissionState(),
    val logFilter: LogFilterChip = LogFilterChip.ALL,
    val searchQuery: String = "",
    val isTestingTelegram: Boolean = false,
    val isSendingTestRelay: Boolean = false,
    val feedback: UiFeedback? = null,
) {
    val totalForwardedCount: Int
        get() = allMessages.count { it.deliveryStatus == DeliveryStatus.FORWARDED }

    val totalOtpCount: Int
        get() = allMessages.count { !it.extractedOtp.isNullOrBlank() }

    val totalFailedCount: Int
        get() = allMessages.count { it.deliveryStatus == DeliveryStatus.FAILED }
}

class RelayViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SmsRelayApplication
    private val preferences = app.preferencesRepository
    private val messageRepo = app.messageRepository
    private val networkClient = app.networkClient
    private val coordinator = app.relayCoordinator

    private val permissionsFlow = MutableStateFlow(readPermissions())
    private val detectedSimsFlow = MutableStateFlow<List<DetectedSimInfo>>(emptyList())
    private val logFilterFlow = MutableStateFlow(LogFilterChip.ALL)
    private val searchQueryFlow = MutableStateFlow("")
    private val testingTelegramFlow = MutableStateFlow(false)
    private val sendingTestRelayFlow = MutableStateFlow(false)
    private val feedbackFlow = MutableStateFlow<UiFeedback?>(null)

    init {
        refreshPermissionsAndSims()
    }

    private val localControlsFlow = combine(
        permissionsFlow,
        detectedSimsFlow,
        logFilterFlow,
        searchQueryFlow,
    ) { perms, sims, filter, query ->
        LocalControls(perms, sims, filter, query)
    }

    private val actionStatusFlow = combine(
        testingTelegramFlow,
        sendingTestRelayFlow,
        feedbackFlow,
    ) { tgTesting, testRelay, feedback ->
        ActionStatus(tgTesting, testRelay, feedback)
    }

    val uiState: StateFlow<RelayUiState> = combine(
        preferences.configFlow,
        preferences.adminCredentialsFlow,
        messageRepo.recentMessages,
        localControlsFlow,
        actionStatusFlow,
    ) { config, adminCreds, messages, controls, actions ->
        val filtered = filterMessages(messages, controls.logFilter, controls.searchQuery)
        RelayUiState(
            config = config,
            adminCredentials = adminCreds,
            allMessages = messages,
            filteredMessages = filtered,
            detectedSims = controls.detectedSims,
            permissions = controls.permissions,
            logFilter = controls.logFilter,
            searchQuery = controls.searchQuery,
            isTestingTelegram = actions.testingTelegram,
            isSendingTestRelay = actions.sendingTestRelay,
            feedback = actions.feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RelayUiState(),
    )

    fun refreshPermissionsAndSims() {
        val perms = readPermissions()
        permissionsFlow.value = perms
        detectedSimsFlow.value = SimDetector.detectActiveSims(app)
    }

    fun dismissFeedback() {
        feedbackFlow.value = null
    }

    fun setLogFilter(filter: LogFilterChip) {
        logFilterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun saveInitialAdminCredentials(
        adminUserId: String,
        rawPassword: String,
        securityQuestion: String,
        rawSecurityAnswer: String,
    ) {
        viewModelScope.launch {
            val hashed = AdminCredentialManager.createHashedRecord(
                adminUserId = adminUserId,
                rawPassword = rawPassword,
                securityQuestion = securityQuestion,
                rawSecurityAnswer = rawSecurityAnswer,
            )
            preferences.saveAdminCredentials(hashed)
            feedbackFlow.value = UiFeedback("High-security Admin credentials saved.")
        }
    }

    fun updateSimConfig(
        countryCode: String,
        number: String,
        label: String,
        slotFilter: SimSlotFilter,
    ) {
        viewModelScope.launch {
            preferences.updateConfig {
                it.copy(
                    simCountryCode = countryCode,
                    simNumber = number.filter { ch -> ch.isDigit() },
                    simLabel = label,
                    simSlotFilter = slotFilter,
                )
            }
        }
    }

    fun applyDetectedSim(sim: DetectedSimInfo) {
        val digits = sim.phoneNumber.filter { it.isDigit() }
        val matchedCountry = CountryCodes.supportedCountries.firstOrNull {
            sim.phoneNumber.startsWith(it.dialCode)
        }
        val dialCode = matchedCountry?.dialCode ?: uiState.value.config.simCountryCode
        val nationalDigits = if (matchedCountry != null) {
            val codeDigits = matchedCountry.dialCode.filter { it.isDigit() }
            digits.removePrefix(codeDigits)
        } else {
            digits.takeLast(10)
        }
        val slotFilter = when (sim.slotIndex) {
            0 -> SimSlotFilter.SIM_1
            1 -> SimSlotFilter.SIM_2
            else -> SimSlotFilter.ALL_SIMS
        }
        updateSimConfig(
            countryCode = dialCode,
            number = nationalDigits,
            label = sim.carrierName.ifBlank { "SIM ${sim.slotIndex + 1}" },
            slotFilter = slotFilter,
        )
        feedbackFlow.value = UiFeedback("Loaded ${sim.displayLabel}")
    }

    fun toggleRelayActive() {
        val current = uiState.value
        val config = current.config

        if (config.isDeviceRevoked) {
            feedbackFlow.value = UiFeedback("This device was removed by Admin and forwarding is disabled.", isError = true)
            return
        }

        if (config.isRelayActive) {
            viewModelScope.launch {
                preferences.updateConfig { it.copy(isRelayActive = false, activatedAtMillis = 0L) }
                RelayForegroundService.stop(app)
                feedbackFlow.value = UiFeedback("XYZ Gateway paused.")
            }
            return
        }

        if (!current.permissions.receiveSmsGranted) {
            feedbackFlow.value = UiFeedback("Grant Receive SMS permission first so incoming OTPs can be read.", isError = true)
            return
        }

        if (config.simNumber.isNotBlank()) {
            val simCountry = CountryCodes.findByDialCode(config.simCountryCode)
            val simResult = MobileNumberValidator.validate(simCountry, config.simNumber)
            if (simResult is MobileValidationResult.Invalid) {
                feedbackFlow.value = UiFeedback("Source SIM number: ${simResult.reason}", isError = true)
                return
            }
        }

        if (!config.hasValidTelegramDestination) {
            feedbackFlow.value = UiFeedback(
                "Telegram Bot Token & Chat ID must be configured in AI Studio Secrets before activating.",
                isError = true,
            )
            return
        }

        viewModelScope.launch {
            preferences.updateConfig {
                it.copy(
                    isRelayActive = true,
                    activatedAtMillis = System.currentTimeMillis(),
                )
            }
            RelayForegroundService.start(app)
            feedbackFlow.value = UiFeedback("Gateway activated! Incoming SMS & OTPs will forward via built-in Telegram channel.")
        }
    }

    fun testTelegramConnection() {
        val config = uiState.value.config
        if (config.isDeviceRevoked) {
            feedbackFlow.value = UiFeedback("This device was removed by Admin.", isError = true)
            return
        }
        if (!config.hasValidTelegramDestination) {
            feedbackFlow.value = UiFeedback(
                "Configure TELEGRAM_BOT_TOKEN and TELEGRAM_CHAT_ID in AI Studio Secrets first.",
                isError = true,
            )
            return
        }

        viewModelScope.launch {
            testingTelegramFlow.value = true
            val simTag = config.fullSimNumber.ifBlank { config.simLabel }
            val result = networkClient.sendTelegramMessage(
                botToken = config.telegramBotToken,
                chatId = config.telegramChatId,
                htmlText = "✅ <b>XYZ Gateway Connected</b>\n📶 <b>SIM:</b> $simTag\n\nIncoming OTPs and SMS from this phone will appear here.",
            )
            testingTelegramFlow.value = false
            feedbackFlow.value = if (result.isSuccess) {
                UiFeedback("Test message sent via Built-in Telegram Gateway!")
            } else {
                UiFeedback(result.exceptionOrNull()?.message ?: "Telegram connection failed.", isError = true)
            }
        }
    }

    fun sendTestRelay() {
        viewModelScope.launch {
            sendingTestRelayFlow.value = true
            val result = coordinator.sendTestRelay()
            sendingTestRelayFlow.value = false
            feedbackFlow.value = if (result.isSuccess) {
                UiFeedback("Test OTP forwarded to Telegram. Check Inbox & your Telegram channel!")
            } else {
                UiFeedback(result.exceptionOrNull()?.message ?: "Test relay failed.", isError = true)
            }
        }
    }

    fun retryMessage(messageId: Long) {
        viewModelScope.launch {
            val result = coordinator.retryMessage(messageId)
            feedbackFlow.value = if (result.isSuccess) {
                UiFeedback("Message re-forwarded to Telegram.")
            } else {
                UiFeedback(result.exceptionOrNull()?.message ?: "Retry failed.", isError = true)
            }
        }
    }

    fun deleteMessage(messageId: Long) {
        viewModelScope.launch {
            messageRepo.deleteById(messageId)
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            messageRepo.clearAll()
            feedbackFlow.value = UiFeedback("Forwarding history cleared.")
        }
    }

    fun setFilterMode(mode: ForwardingFilterMode) {
        viewModelScope.launch {
            preferences.updateConfig { it.copy(filterMode = mode) }
        }
    }

    fun addKeyword(keyword: String) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            preferences.updateConfig { cfg ->
                if (cfg.customKeywords.any { it.equals(clean, ignoreCase = true) }) cfg
                else cfg.copy(customKeywords = cfg.customKeywords + clean)
            }
        }
    }

    fun removeKeyword(keyword: String) {
        viewModelScope.launch {
            preferences.updateConfig { cfg ->
                cfg.copy(customKeywords = cfg.customKeywords.filterNot { it == keyword })
            }
        }
    }

    fun addBlockedSender(sender: String) {
        val clean = sender.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            preferences.updateConfig { cfg ->
                if (cfg.blockedSenders.any { it.equals(clean, ignoreCase = true) }) cfg
                else cfg.copy(blockedSenders = cfg.blockedSenders + clean)
            }
        }
    }

    fun removeBlockedSender(sender: String) {
        viewModelScope.launch {
            preferences.updateConfig { cfg ->
                cfg.copy(blockedSenders = cfg.blockedSenders.filterNot { it == sender })
            }
        }
    }

    fun updateFormattingAndBoot(
        includeSenderId: Boolean,
        includeSimTag: Boolean,
        pinOtpAtTop: Boolean,
        autoStartOnBoot: Boolean,
    ) {
        viewModelScope.launch {
            preferences.updateConfig {
                it.copy(
                    includeSenderId = includeSenderId,
                    includeSimTag = includeSimTag,
                    pinOtpAtTop = pinOtpAtTop,
                    autoStartOnBoot = autoStartOnBoot,
                )
            }
        }
    }

    private fun readPermissions(): RelayPermissionState {
        val receiveSms = ContextCompat.checkSelfPermission(app, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        val phoneState = ContextCompat.checkSelfPermission(app, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return RelayPermissionState(
            receiveSmsGranted = receiveSms,
            readPhoneStateGranted = phoneState,
            notificationsGranted = notif,
        )
    }

    private fun filterMessages(
        messages: List<ForwardedMessageEntity>,
        chip: LogFilterChip,
        query: String,
    ): List<ForwardedMessageEntity> {
        val byChip = when (chip) {
            LogFilterChip.ALL -> messages
            LogFilterChip.OTP_ONLY -> messages.filter { !it.extractedOtp.isNullOrBlank() }
            LogFilterChip.FORWARDED -> messages.filter { it.deliveryStatus == DeliveryStatus.FORWARDED }
            LogFilterChip.FAILED -> messages.filter { it.deliveryStatus == DeliveryStatus.FAILED }
        }
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return byChip
        return byChip.filter { item ->
            item.sender.contains(cleanQuery, ignoreCase = true) ||
                item.body.contains(cleanQuery, ignoreCase = true) ||
                (item.extractedOtp?.contains(cleanQuery, ignoreCase = true) == true)
        }
    }

    private data class LocalControls(
        val permissions: RelayPermissionState,
        val detectedSims: List<DetectedSimInfo>,
        val logFilter: LogFilterChip,
        val searchQuery: String,
    )

    private data class ActionStatus(
        val testingTelegram: Boolean,
        val sendingTestRelay: Boolean,
        val feedback: UiFeedback?,
    )
}
