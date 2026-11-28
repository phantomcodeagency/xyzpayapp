package com.example.domain

object OtpExtractorAndFilter {

    data class FilterEvaluation(
        val shouldForward: Boolean,
        val reason: String,
        val extractedOtp: String?,
        val category: String,
    )

    private const val LOOP_MARKER = "[XYZ Gateway]"

    private val explicitOtpPatterns = listOf(
        Regex("(?:otp|one[-\\s]?time[-\\s]?(?:password|passcode|pin|code)|verification\\s+code|auth(?:entication)?\\s+code|security\\s+code|login\\s+code|passcode|pin|mpin|tpin)\\s*(?:is|:|=|-|\\s)?\\s*([A-Z0-9-]{4,10})", RegexOption.IGNORE_CASE),
        Regex("\\b(\\d{4,8})\\s+(?:is\\s+(?:your|the)\\s+(?:otp|verification|security|login|auth|one[-\\s]?time|confirm(?:ation)?)\\s*(?:code|pin|password|passcode))", RegexOption.IGNORE_CASE),
        Regex("\\bG-(\\d{6})\\b"),
    )

    private val authContextPattern = Regex(
        "\\b(?:otp|verify|verification|authenticate|authentication|login|signin|sign-in|password|passcode|confirm|code|secret|token|pin|2fa|mfa|use\\s+this)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val standaloneNumericOtp = Regex("\\b(\\d{4,8})\\b")

    fun extractOtp(body: String): String? {
        val clean = body.trim()
        if (clean.isEmpty()) return null

        for (pattern in explicitOtpPatterns) {
            val match = pattern.find(clean)
            val candidate = match?.groupValues?.getOrNull(1)?.trim()
            if (!candidate.isNullOrBlank() && candidate.any { it.isDigit() }) {
                return candidate
            }
        }

        if (authContextPattern.containsMatchIn(clean)) {
            val numericMatch = standaloneNumericOtp.find(clean)
            if (numericMatch != null) {
                return numericMatch.groupValues[1]
            }
        }

        return null
    }

    fun evaluate(
        sender: String,
        body: String,
        config: RelayConfig,
    ): FilterEvaluation {
        val cleanSender = sender.trim()
        val cleanBody = body.trim()
        val otp = extractOtp(cleanBody)

        if (cleanBody.isEmpty()) {
            return FilterEvaluation(
                shouldForward = false,
                reason = "Empty SMS body",
                extractedOtp = null,
                category = "Empty",
            )
        }

        if (cleanBody.contains(LOOP_MARKER, ignoreCase = true)) {
            return FilterEvaluation(
                shouldForward = false,
                reason = "Skipped: Loop protection marker detected",
                extractedOtp = otp,
                category = "Loop Guard",
            )
        }

        if (config.blockedSenders.any { blocked ->
                blocked.isNotBlank() && cleanSender.contains(blocked.trim(), ignoreCase = true)
            }
        ) {
            return FilterEvaluation(
                shouldForward = false,
                reason = "Skipped: Sender is on blocked list",
                extractedOtp = otp,
                category = "Blocked",
            )
        }

        val category = classifyMessage(cleanBody, otp)

        return when (config.filterMode) {
            ForwardingFilterMode.ALL_SMS -> FilterEvaluation(
                shouldForward = true,
                reason = "Matched: All incoming SMS",
                extractedOtp = otp,
                category = category,
            )

            ForwardingFilterMode.OTP_ONLY -> {
                if (otp != null || authContextPattern.containsMatchIn(cleanBody)) {
                    FilterEvaluation(
                        shouldForward = true,
                        reason = "Matched: OTP / Verification message",
                        extractedOtp = otp,
                        category = "OTP",
                    )
                } else {
                    FilterEvaluation(
                        shouldForward = false,
                        reason = "Filtered: Non-OTP SMS excluded",
                        extractedOtp = null,
                        category = category,
                    )
                }
            }

            ForwardingFilterMode.KEYWORD_MATCH -> {
                val keywords = config.customKeywords.map { it.trim() }.filter { it.isNotEmpty() }
                if (keywords.isEmpty() || keywords.any { kw ->
                        cleanBody.contains(kw, ignoreCase = true) || cleanSender.contains(kw, ignoreCase = true)
                    }
                ) {
                    FilterEvaluation(
                        shouldForward = true,
                        reason = "Matched: Custom keyword rule",
                        extractedOtp = otp,
                        category = category,
                    )
                } else {
                    FilterEvaluation(
                        shouldForward = false,
                        reason = "Filtered: No keyword matched",
                        extractedOtp = otp,
                        category = category,
                    )
                }
            }
        }
    }

    fun formatTelegramMessage(
        sender: String,
        body: String,
        extractedOtp: String?,
        simDisplay: String,
        receivedAtMillis: Long,
        config: RelayConfig,
    ): String {
        return buildString {
            append("📲 <b>XYZ Gateway</b>")
            if (config.pinOtpAtTop && !extractedOtp.isNullOrBlank()) {
                append("\n🔑 <b>OTP:</b> <code>").append(escapeHtml(extractedOtp)).append("</code>")
            }
            if (config.includeSenderId) {
                append("\n👤 <b>From:</b> ").append(escapeHtml(sender))
            }
            if (config.includeSimTag && simDisplay.isNotBlank()) {
                append("\n📶 <b>SIM:</b> ").append(escapeHtml(simDisplay))
            }
            append("\n🕒 <b>Time:</b> ").append(ElapsedTimeFormatter.formatDateTime(receivedAtMillis))
            append("\n\n").append(escapeHtml(body.trim()))
        }
    }

    private fun escapeHtml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }

    private fun classifyMessage(body: String, otp: String?): String {
        if (otp != null) return "OTP"
        val lower = body.lowercase()
        return when {
            listOf("bank", "upi", "debited", "credited", "a/c", "txn", "card").any { lower.contains(it) } -> "Banking"
            listOf("deliver", "order", "shipped", "tracking", "parcel").any { lower.contains(it) } -> "Delivery"
            listOf("login", "verify", "security", "password", "auth").any { lower.contains(it) } -> "Security"
            else -> "General"
        }
    }
}
