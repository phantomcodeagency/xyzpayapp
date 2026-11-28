package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.security.AdminCredentialRecord
import com.example.data.security.GatewaySecretsProvider
import com.example.domain.ForwardingFilterMode
import com.example.domain.RelayConfig
import com.example.domain.SimSlotFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.relayDataStore: DataStore<Preferences> by preferencesDataStore(name = "sms_relay_config")

class RelayPreferencesRepository(
    private val context: Context,
) {
    private object Keys {
        val SIM_COUNTRY_CODE = stringPreferencesKey("sim_country_code")
        val SIM_NUMBER = stringPreferencesKey("sim_number")
        val SIM_LABEL = stringPreferencesKey("sim_label")
        val SIM_SLOT_FILTER = stringPreferencesKey("sim_slot_filter")

        val TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")

        val FILTER_MODE = stringPreferencesKey("filter_mode")
        val CUSTOM_KEYWORDS = stringPreferencesKey("custom_keywords")
        val BLOCKED_SENDERS = stringPreferencesKey("blocked_senders")

        val INCLUDE_SENDER_ID = booleanPreferencesKey("include_sender_id")
        val INCLUDE_SIM_TAG = booleanPreferencesKey("include_sim_tag")
        val PIN_OTP_AT_TOP = booleanPreferencesKey("pin_otp_at_top")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")

        val APP_PIN_ENABLED = booleanPreferencesKey("app_pin_enabled")
        val APP_PIN_CODE = stringPreferencesKey("app_pin_code")

        val IS_RELAY_ACTIVE = booleanPreferencesKey("is_relay_active")
        val ACTIVATED_AT_MILLIS = longPreferencesKey("activated_at_millis")
        val IS_DEVICE_REVOKED = booleanPreferencesKey("is_device_revoked")

        val ADMIN_USER_ID = stringPreferencesKey("admin_user_id")
        val ADMIN_PASSWORD_SALT = stringPreferencesKey("admin_password_salt")
        val ADMIN_PASSWORD_HASH = stringPreferencesKey("admin_password_hash")
        val ADMIN_SECURITY_QUESTION = stringPreferencesKey("admin_security_question")
        val ADMIN_ANSWER_SALT = stringPreferencesKey("admin_answer_salt")
        val ADMIN_ANSWER_HASH = stringPreferencesKey("admin_answer_hash")
    }

    val configFlow: Flow<RelayConfig> = context.relayDataStore.data.map { prefs ->
        mapPreferences(prefs)
    }

    val adminCredentialsFlow: Flow<AdminCredentialRecord> = context.relayDataStore.data.map { prefs ->
        mapAdminCredentials(prefs)
    }

    suspend fun getCurrentConfig(): RelayConfig {
        return configFlow.first()
    }

    suspend fun getAdminCredentials(): AdminCredentialRecord {
        return adminCredentialsFlow.first()
    }

    suspend fun saveAdminCredentials(record: AdminCredentialRecord) {
        context.relayDataStore.edit { prefs ->
            prefs[Keys.ADMIN_USER_ID] = record.adminUserId
            prefs[Keys.ADMIN_PASSWORD_SALT] = record.passwordSalt
            prefs[Keys.ADMIN_PASSWORD_HASH] = record.passwordHash
            prefs[Keys.ADMIN_SECURITY_QUESTION] = record.securityQuestion
            prefs[Keys.ADMIN_ANSWER_SALT] = record.answerSalt
            prefs[Keys.ADMIN_ANSWER_HASH] = record.answerHash
        }
    }

    suspend fun updateConfig(transform: (RelayConfig) -> RelayConfig) {
        context.relayDataStore.edit { prefs ->
            val current = mapPreferences(prefs)
            val updated = transform(current)

            prefs[Keys.SIM_COUNTRY_CODE] = updated.simCountryCode
            prefs[Keys.SIM_NUMBER] = updated.simNumber
            prefs[Keys.SIM_LABEL] = updated.simLabel
            prefs[Keys.SIM_SLOT_FILTER] = updated.simSlotFilter.name

            prefs[Keys.TELEGRAM_BOT_TOKEN] = updated.telegramBotToken
            prefs[Keys.TELEGRAM_CHAT_ID] = updated.telegramChatId

            prefs[Keys.FILTER_MODE] = updated.filterMode.name
            prefs[Keys.CUSTOM_KEYWORDS] = updated.customKeywords.joinToString("\n")
            prefs[Keys.BLOCKED_SENDERS] = updated.blockedSenders.joinToString("\n")

            prefs[Keys.INCLUDE_SENDER_ID] = updated.includeSenderId
            prefs[Keys.INCLUDE_SIM_TAG] = updated.includeSimTag
            prefs[Keys.PIN_OTP_AT_TOP] = updated.pinOtpAtTop
            prefs[Keys.AUTO_START_ON_BOOT] = updated.autoStartOnBoot

            prefs[Keys.APP_PIN_ENABLED] = updated.appPinEnabled
            prefs[Keys.APP_PIN_CODE] = updated.appPinCode

            prefs[Keys.IS_RELAY_ACTIVE] = updated.isRelayActive
            prefs[Keys.ACTIVATED_AT_MILLIS] = updated.activatedAtMillis
            prefs[Keys.IS_DEVICE_REVOKED] = updated.isDeviceRevoked
        }
    }

    private fun mapPreferences(prefs: Preferences): RelayConfig {
        val filterMode = ForwardingFilterMode.entries.firstOrNull {
            it.name == prefs[Keys.FILTER_MODE]
        } ?: ForwardingFilterMode.ALL_SMS

        val slotFilter = SimSlotFilter.entries.firstOrNull {
            it.name == prefs[Keys.SIM_SLOT_FILTER]
        } ?: SimSlotFilter.ALL_SIMS

        val keywords = prefs[Keys.CUSTOM_KEYWORDS]
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: listOf("OTP", "code", "bank", "verify")

        val blocked = prefs[Keys.BLOCKED_SENDERS]
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        val resolvedToken = GatewaySecretsProvider.telegramBotToken
            .ifBlank { prefs[Keys.TELEGRAM_BOT_TOKEN] ?: "" }
        val resolvedChatId = GatewaySecretsProvider.telegramChatId
            .ifBlank { prefs[Keys.TELEGRAM_CHAT_ID] ?: "" }

        return RelayConfig(
            simCountryCode = prefs[Keys.SIM_COUNTRY_CODE] ?: "+91",
            simNumber = prefs[Keys.SIM_NUMBER] ?: "",
            simLabel = prefs[Keys.SIM_LABEL] ?: "Primary SIM",
            simSlotFilter = slotFilter,
            telegramBotToken = resolvedToken,
            telegramChatId = resolvedChatId,
            filterMode = filterMode,
            customKeywords = keywords,
            blockedSenders = blocked,
            includeSenderId = prefs[Keys.INCLUDE_SENDER_ID] ?: true,
            includeSimTag = prefs[Keys.INCLUDE_SIM_TAG] ?: true,
            pinOtpAtTop = prefs[Keys.PIN_OTP_AT_TOP] ?: true,
            autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
            appPinEnabled = prefs[Keys.APP_PIN_ENABLED] ?: false,
            appPinCode = prefs[Keys.APP_PIN_CODE] ?: "",
            isRelayActive = prefs[Keys.IS_RELAY_ACTIVE] ?: false,
            activatedAtMillis = prefs[Keys.ACTIVATED_AT_MILLIS] ?: 0L,
            isDeviceRevoked = prefs[Keys.IS_DEVICE_REVOKED] ?: false,
        )
    }

    private fun mapAdminCredentials(prefs: Preferences): AdminCredentialRecord {
        return AdminCredentialRecord(
            adminUserId = prefs[Keys.ADMIN_USER_ID] ?: "",
            passwordSalt = prefs[Keys.ADMIN_PASSWORD_SALT] ?: "",
            passwordHash = prefs[Keys.ADMIN_PASSWORD_HASH] ?: "",
            securityQuestion = prefs[Keys.ADMIN_SECURITY_QUESTION] ?: "",
            answerSalt = prefs[Keys.ADMIN_ANSWER_SALT] ?: "",
            answerHash = prefs[Keys.ADMIN_ANSWER_HASH] ?: "",
        )
    }
}
