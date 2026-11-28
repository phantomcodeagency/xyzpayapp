package com.example.data.security

import com.example.BuildConfig

object GatewaySecretsProvider {

    private fun cleanSecret(raw: String, placeholder: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty() || trimmed == placeholder) "" else trimmed
    }

    val telegramBotToken: String
        get() = cleanSecret(BuildConfig.TELEGRAM_BOT_TOKEN, "TELEGRAM_BOT_TOKEN_DEFAULT_VALUE")

    val telegramChatId: String
        get() = cleanSecret(BuildConfig.TELEGRAM_CHAT_ID, "TELEGRAM_CHAT_ID_DEFAULT_VALUE")

    val hasConfiguredTelegramGateway: Boolean
        get() = telegramBotToken.isNotEmpty() && telegramChatId.isNotEmpty()

    val adminUserIdFromBuild: String
        get() = cleanSecret(BuildConfig.ADMIN_USER_ID, "ADMIN_USER_ID_DEFAULT_VALUE")

    val adminPasswordFromBuild: String
        get() = cleanSecret(BuildConfig.ADMIN_PASSWORD, "ADMIN_PASSWORD_DEFAULT_VALUE")

    val adminSecurityQuestionFromBuild: String
        get() = cleanSecret(BuildConfig.ADMIN_SECURITY_QUESTION, "ADMIN_SECURITY_QUESTION_DEFAULT_VALUE")

    val adminSecurityAnswerFromBuild: String
        get() = cleanSecret(BuildConfig.ADMIN_SECURITY_ANSWER, "ADMIN_SECURITY_ANSWER_DEFAULT_VALUE")

    val hasBuildAdminCredentials: Boolean
        get() = adminUserIdFromBuild.isNotEmpty() &&
            adminPasswordFromBuild.isNotEmpty() &&
            adminSecurityQuestionFromBuild.isNotEmpty() &&
            adminSecurityAnswerFromBuild.isNotEmpty()
}
