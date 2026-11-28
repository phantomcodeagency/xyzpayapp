package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ForwardingNetworkClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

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

            val payload = JSONObject().apply {
                put("chat_id", cleanChatId)
                put("text", htmlText)
                put("parse_mode", "HTML")
                put("disable_web_page_preview", true)
            }

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$cleanToken/sendMessage")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val description = parseTelegramError(rawBody) ?: "HTTP ${response.code}"
                    error("Telegram error: $description")
                }
                val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
                if (parsed != null && !parsed.optBoolean("ok", true)) {
                    error("Telegram error: ${parsed.optString("description", "Request rejected")}")
                }
            }
        }
    }

    private fun parseTelegramError(rawBody: String): String? {
        return runCatching {
            JSONObject(rawBody).optString("description").takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
