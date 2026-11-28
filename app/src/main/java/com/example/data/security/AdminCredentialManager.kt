package com.example.data.security

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class AdminCredentialRecord(
    val adminUserId: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val securityQuestion: String = "",
    val answerSalt: String = "",
    val answerHash: String = "",
) {
    val isConfigured: Boolean
        get() = adminUserId.isNotBlank() &&
            passwordSalt.isNotBlank() &&
            passwordHash.isNotBlank() &&
            securityQuestion.isNotBlank() &&
            answerSalt.isNotBlank() &&
            answerHash.isNotBlank()
}

data class GeneratedAdminCredentials(
    val adminUserId: String,
    val password: String,
    val securityQuestion: String,
    val securityAnswer: String,
)

object AdminCredentialManager {

    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "@#$%&*!?"
    private const val ALL_PASSWORD_CHARS = UPPER + LOWER + DIGITS + SYMBOLS
    private const val ID_CHARS = UPPER + DIGITS

    val defaultSecurityQuestions: List<String> = listOf(
        "What is your XYZ Gateway master recovery key?",
        "What is the secret codename for your gateway network?",
        "Which trusted city or code unlocks this admin vault?",
    )

    fun generateHighSecurityCredentials(
        securityQuestion: String = defaultSecurityQuestions.first(),
    ): GeneratedAdminCredentials {
        val random = SecureRandom()

        val idSuffix = buildString {
            repeat(8) { append(ID_CHARS[random.nextInt(ID_CHARS.length)]) }
        }
        val adminId = "XYZ-ADM-$idSuffix"

        val passwordChars = mutableListOf<Char>().apply {
            repeat(4) { add(UPPER[random.nextInt(UPPER.length)]) }
            repeat(4) { add(LOWER[random.nextInt(LOWER.length)]) }
            repeat(4) { add(DIGITS[random.nextInt(DIGITS.length)]) }
            repeat(4) { add(SYMBOLS[random.nextInt(SYMBOLS.length)]) }
            while (size < 16) {
                add(ALL_PASSWORD_CHARS[random.nextInt(ALL_PASSWORD_CHARS.length)])
            }
        }
        for (i in passwordChars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = passwordChars[i]
            passwordChars[i] = passwordChars[j]
            passwordChars[j] = tmp
        }
        val password = passwordChars.joinToString("")

        val answerBlocks = (1..3).joinToString("-") {
            buildString {
                repeat(4) { append(ID_CHARS[random.nextInt(ID_CHARS.length)]) }
            }
        }

        return GeneratedAdminCredentials(
            adminUserId = adminId,
            password = password,
            securityQuestion = securityQuestion.trim().ifEmpty { defaultSecurityQuestions.first() },
            securityAnswer = answerBlocks,
        )
    }

    fun createHashedRecord(
        adminUserId: String,
        rawPassword: String,
        securityQuestion: String,
        rawSecurityAnswer: String,
    ): AdminCredentialRecord {
        val random = SecureRandom()
        val pwdSalt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val ansSalt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }

        val pwdHash = pbkdf2Hash(rawPassword.toCharArray(), pwdSalt)
        val normalizedAnswer = rawSecurityAnswer.trim().lowercase().toCharArray()
        val ansHash = pbkdf2Hash(normalizedAnswer, ansSalt)

        return AdminCredentialRecord(
            adminUserId = adminUserId.trim(),
            passwordSalt = pwdSalt.toHex(),
            passwordHash = pwdHash.toHex(),
            securityQuestion = securityQuestion.trim(),
            answerSalt = ansSalt.toHex(),
            answerHash = ansHash.toHex(),
        )
    }

    fun isAdminConfigured(localRecord: AdminCredentialRecord): Boolean {
        return GatewaySecretsProvider.hasBuildAdminCredentials || localRecord.isConfigured
    }

    fun activeSecurityQuestion(localRecord: AdminCredentialRecord): String {
        return if (GatewaySecretsProvider.hasBuildAdminCredentials) {
            GatewaySecretsProvider.adminSecurityQuestionFromBuild
        } else {
            localRecord.securityQuestion
        }
    }

    fun verifyIdAndPassword(
        enteredId: String,
        enteredPassword: String,
        localRecord: AdminCredentialRecord,
    ): Boolean {
        val cleanId = enteredId.trim()
        if (cleanId.isEmpty() || enteredPassword.isEmpty()) return false

        if (GatewaySecretsProvider.hasBuildAdminCredentials) {
            val idMatch = constantTimeEquals(
                cleanId.toByteArray(StandardCharsets.UTF_8),
                GatewaySecretsProvider.adminUserIdFromBuild.toByteArray(StandardCharsets.UTF_8),
            )
            val pwdMatch = constantTimeEquals(
                enteredPassword.toByteArray(StandardCharsets.UTF_8),
                GatewaySecretsProvider.adminPasswordFromBuild.toByteArray(StandardCharsets.UTF_8),
            )
            return idMatch && pwdMatch
        }

        if (!localRecord.isConfigured) return false
        val idMatch = constantTimeEquals(
            cleanId.toByteArray(StandardCharsets.UTF_8),
            localRecord.adminUserId.toByteArray(StandardCharsets.UTF_8),
        )
        val pwdMatch = verifyHash(
            secret = enteredPassword.toCharArray(),
            saltHex = localRecord.passwordSalt,
            expectedHashHex = localRecord.passwordHash,
        )
        return idMatch && pwdMatch
    }

    fun verifySecurityAnswer(
        enteredAnswer: String,
        localRecord: AdminCredentialRecord,
    ): Boolean {
        val cleanAnswer = enteredAnswer.trim().lowercase()
        if (cleanAnswer.isEmpty()) return false

        if (GatewaySecretsProvider.hasBuildAdminCredentials) {
            val expected = GatewaySecretsProvider.adminSecurityAnswerFromBuild.trim().lowercase()
            return constantTimeEquals(
                cleanAnswer.toByteArray(StandardCharsets.UTF_8),
                expected.toByteArray(StandardCharsets.UTF_8),
            )
        }

        if (!localRecord.isConfigured) return false
        return verifyHash(
            secret = cleanAnswer.toCharArray(),
            saltHex = localRecord.answerSalt,
            expectedHashHex = localRecord.answerHash,
        )
    }

    private fun verifyHash(
        secret: CharArray,
        saltHex: String,
        expectedHashHex: String,
    ): Boolean {
        return try {
            val salt = saltHex.fromHex()
            val expected = expectedHashHex.fromHex()
            val actual = pbkdf2Hash(secret, salt)
            constantTimeEquals(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2Hash(secret: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray {
        require(length % 2 == 0) { "Invalid hex length" }
        return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        return MessageDigest.isEqual(a, b)
    }
}
