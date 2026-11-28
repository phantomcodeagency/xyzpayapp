package com.example

import com.example.data.security.AdminCredentialManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminCredentialManagerTest {

    @Test
    fun generatedCredentialsHashAndVerifyIdPasswordAndSecurityQuestion() {
        val generated = AdminCredentialManager.generateHighSecurityCredentials(
            securityQuestion = "What is your XYZ Gateway master recovery key?",
        )

        assertTrue(generated.adminUserId.startsWith("XYZ-ADM-"))
        assertTrue(generated.password.length >= 16)
        assertTrue(generated.securityAnswer.length >= 12)

        val record = AdminCredentialManager.createHashedRecord(
            adminUserId = generated.adminUserId,
            rawPassword = generated.password,
            securityQuestion = generated.securityQuestion,
            rawSecurityAnswer = generated.securityAnswer,
        )

        assertTrue(record.isConfigured)
        assertFalse(record.passwordHash.contains(generated.password))
        assertFalse(record.answerHash.contains(generated.securityAnswer))

        assertTrue(
            AdminCredentialManager.verifyIdAndPassword(
                enteredId = generated.adminUserId,
                enteredPassword = generated.password,
                localRecord = record,
            )
        )
        assertFalse(
            AdminCredentialManager.verifyIdAndPassword(
                enteredId = generated.adminUserId,
                enteredPassword = "wrong-password",
                localRecord = record,
            )
        )
        assertTrue(
            AdminCredentialManager.verifySecurityAnswer(
                enteredAnswer = generated.securityAnswer.lowercase(),
                localRecord = record,
            )
        )
        assertFalse(
            AdminCredentialManager.verifySecurityAnswer(
                enteredAnswer = "wrong-answer",
                localRecord = record,
            )
        )
    }
}
