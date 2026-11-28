package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class ForwardingNetworkClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val migratedChatIds = ConcurrentHashMap<String, String>()

    suspend fun sendTelegramMessage(
        botToken: String,
        chatId: String,
        htmlText: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = botToken.trim().removePrefix("bot")
            val cleanChatId = chatId.trim()
            require(cleanToken.isNotBlank()) { "Telegram Bot Token is empty." }
            require(cleanChatId.isNotBlank()) { "Telegram Channel / Chat ID is empty." }

            val targetChatId = migratedChatIds[cleanChatId] ?: cleanChatId
            val firstOutcome = executeSendMessage(cleanToken, targetChatId, htmlText)

            if (firstOutcome.migratedToChatId != null) {
                val newSupergroupId = firstOutcome.migratedToChatId
                migratedChatIds[cleanChatId] = newSupergroupId
                val retryOutcome = executeSendMessage(cleanToken, newSupergroupId, htmlText)
                if (!retryOutcome.success) {
                    error("Telegram error: ${retryOutcome.errorDescription ?: "Supergroup retry failed"}")
                }
            } else if (!firstOutcome.success) {
                error("Telegram error: ${firstOutcome.errorDescription ?: "Request rejected"}")
            }
        }
    }

    private fun executeSendMessage(
        botToken: String,
        chatId: String,
        htmlText: String,
    ): TelegramSendOutcome {
        val payload = JSONObject().apply {
            put("chat_id", chatId)
            put("text", htmlText)
            put("parse_mode", "HTML")
            put("disable_web_page_preview", true)
        }

        val request = Request.Builder()
            .url("https://api.telegram.org/bot$botToken/sendMessage")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
            val migratedId = parsed
                ?.optJSONObject("parameters")
                ?.optLong("migrate_to_chat_id", 0L)
                ?.takeIf { it != 0L }
                ?.toString()

            if (response.isSuccessful && (parsed == null || parsed.optBoolean("ok", true))) {
                return TelegramSendOutcome(success = true)
            }

            val description = parsed?.optString("description")?.takeIf { it.isNotBlank() }
                ?: "HTTP ${response.code}"

            return TelegramSendOutcome(
                success = false,
                errorDescription = description,
                migratedToChatId = migratedId,
            )
        }
    }

    private data class TelegramSendOutcome(
        val success: Boolean,
        val errorDescription: String? = null,
        val migratedToChatId: String? = null,
    )
}
