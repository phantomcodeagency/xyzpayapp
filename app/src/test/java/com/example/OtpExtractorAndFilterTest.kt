package com.example

import com.example.domain.ForwardingFilterMode
import com.example.domain.OtpExtractorAndFilter
import com.example.domain.RelayConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpExtractorAndFilterTest {

    @Test
    fun `extracts standard otp code`() {
        val otp = OtpExtractorAndFilter.extractOtp("Your HDFC Bank OTP is 482910. Valid for 5 mins.")
        assertEquals("482910", otp)
    }

    @Test
    fun `extracts verification code when digit precedes phrase`() {
        val otp = OtpExtractorAndFilter.extractOtp("739201 is your verification code for login.")
        assertEquals("739201", otp)
    }

    @Test
    fun `returns null when no auth context or otp`() {
        val otp = OtpExtractorAndFilter.extractOtp("Your parcel will arrive today between 2pm and 5pm.")
        assertNull(otp)
    }

    @Test
    fun `loop protection blocks sms relay marker`() {
        val config = RelayConfig(filterMode = ForwardingFilterMode.ALL_SMS)
        val eval = OtpExtractorAndFilter.evaluate(
            sender = "+919876543210",
            body = "[XYZ Gateway] OTP: 482910\nFrom: HDFCBK\nYour OTP is 482910",
            config = config,
        )
        assertFalse(eval.shouldForward)
        assertEquals("Loop Guard", eval.category)
    }

    @Test
    fun `otp only mode allows otp and excludes plain promotional text`() {
        val config = RelayConfig(filterMode = ForwardingFilterMode.OTP_ONLY)
        val otpResult = OtpExtractorAndFilter.evaluate(
            sender = "VM-BANK",
            body = "Use verification code 991245 to confirm login.",
            config = config,
        )
        val promoResult = OtpExtractorAndFilter.evaluate(
            sender = "VM-SHOP",
            body = "Flat 40% off on weekend orders!",
            config = config,
        )
        assertTrue(otpResult.shouldForward)
        assertEquals("991245", otpResult.extractedOtp)
        assertFalse(promoResult.shouldForward)
    }
}
