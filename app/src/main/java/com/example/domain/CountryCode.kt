package com.example.domain

data class CountryCodeOption(
    val name: String,
    val isoCode: String,
    val dialCode: String,
    val minDigits: Int,
    val maxDigits: Int,
    val flagEmoji: String,
)

object CountryCodes {
    val defaultCountry = CountryCodeOption("India", "IN", "+91", 10, 10, "\uD83C\uDDEE\uD83C\uDDF3")

    val supportedCountries: List<CountryCodeOption> = listOf(
        defaultCountry,
        CountryCodeOption("United States", "US", "+1", 10, 10, "\uD83C\uDDFA\uD83C\uDDF8"),
        CountryCodeOption("United Kingdom", "GB", "+44", 10, 10, "\uD83C\uDDEC\uD83C\uDDE7"),
        CountryCodeOption("United Arab Emirates", "AE", "+971", 9, 9, "\uD83C\uDDE6\uD83C\uDDEA"),
        CountryCodeOption("Singapore", "SG", "+65", 8, 8, "\uD83C\uDDF8\uD83C\uDDEC"),
        CountryCodeOption("Australia", "AU", "+61", 9, 9, "\uD83C\uDDE6\uD83C\uDDFA"),
        CountryCodeOption("Canada", "CA", "+1", 10, 10, "\uD83C\uDDE8\uD83C\uDDE6"),
        CountryCodeOption("Germany", "DE", "+49", 10, 11, "\uD83C\uDDE9\uD83C\uDDEA"),
        CountryCodeOption("France", "FR", "+33", 9, 9, "\uD83C\uDDEB\uD83C\uDDF7"),
        CountryCodeOption("Japan", "JP", "+81", 10, 10, "\uD83C\uDDEF\uD83C\uDDF5"),
        CountryCodeOption("Saudi Arabia", "SA", "+966", 9, 9, "\uD83C\uDDF8\uD83C\uDDE6"),
        CountryCodeOption("Malaysia", "MY", "+60", 9, 10, "\uD83C\uDDF2\uD83C\uDDFE"),
        CountryCodeOption("Indonesia", "ID", "+62", 9, 12, "\uD83C\uDDEE\uD83C\uDDE9"),
        CountryCodeOption("Brazil", "BR", "+55", 10, 11, "\uD83C\uDDE7\uD83C\uDDF7"),
    )

    fun findByDialCode(dialCode: String): CountryCodeOption {
        return supportedCountries.firstOrNull { it.dialCode == dialCode } ?: defaultCountry
    }
}

sealed class MobileValidationResult {
    data class Valid(val e164Number: String, val nationalDigits: String) : MobileValidationResult()
    data class Invalid(val reason: String) : MobileValidationResult()
}

object MobileNumberValidator {
    fun validate(country: CountryCodeOption, rawInput: String): MobileValidationResult {
        val digits = rawInput.filter { it.isDigit() }.trimStart('0').ifEmpty {
            rawInput.filter { it.isDigit() }
        }
        val cleanDigits = rawInput.filter { it.isDigit() }
        if (cleanDigits.isEmpty()) {
            return MobileValidationResult.Invalid("Please enter your mobile number.")
        }
        if (country.dialCode == "+91") {
            val normalized = if (cleanDigits.length == 11 && cleanDigits.startsWith("0")) {
                cleanDigits.drop(1)
            } else {
                cleanDigits
            }
            if (normalized.length != 10) {
                return MobileValidationResult.Invalid("Indian mobile numbers must be 10 digits.")
            }
            if (normalized.first() !in listOf('6', '7', '8', '9')) {
                return MobileValidationResult.Invalid("Indian mobile numbers must start with 6, 7, 8, or 9.")
            }
            return MobileValidationResult.Valid("${country.dialCode}$normalized", normalized)
        }

        if (digits.length < country.minDigits || digits.length > country.maxDigits) {
            val expectedRange = if (country.minDigits == country.maxDigits) {
                "${country.minDigits} digits"
            } else {
                "${country.minDigits}-${country.maxDigits} digits"
            }
            return MobileValidationResult.Invalid(
                "Enter a valid ${country.name} mobile number ($expectedRange)."
            )
        }
        if (digits.toSet().size == 1) {
            return MobileValidationResult.Invalid("Please enter a genuine mobile number.")
        }
        return MobileValidationResult.Valid("${country.dialCode}$digits", digits)
    }
}
