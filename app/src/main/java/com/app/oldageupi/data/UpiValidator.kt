package com.app.oldageupi.data

import android.net.Uri
import java.net.URLDecoder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object UpiValidator {

    private val phoneRegex = Regex("^\\d{10}$")
    private val otpRegex = Regex("^\\d{4}$")
    private val indianLocale = Locale.forLanguageTag("en-IN")

    fun isValidPhone(rawPhone: String): Boolean = phoneRegex.matches(rawPhone.trim())

    fun isValidOtp(rawOtp: String): Boolean = otpRegex.matches(rawOtp.trim())

    fun isEligibleAge(age: Int): Boolean = age >= 60

    fun formatIndianNumber(amountRupees: Long): String {
        val formatter = NumberFormat.getNumberInstance(indianLocale)
        return formatter.format(amountRupees)
    }

    fun formatIndianRupees(amountPaiseOrRupees: Long): String {
        return "₹${formatIndianNumber(amountPaiseOrRupees)}"
    }

    fun formatRupeesTextForSpeech(amountRupees: Long, lang: AppLang): String {
        return if (lang == AppLang.HI) {
            "आपका बैंक बैलेंस $amountRupees रुपये है।"
        } else {
            "Your bank balance is $amountRupees rupees."
        }
    }

    fun formatIndianDateTime(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", indianLocale)
        return sdf.format(Date(timestampMillis))
    }

    fun parseUpiQr(rawQr: String): ParsedUpiQr? {
        val trimmed = rawQr.trim()
        if (!trimmed.startsWith("upi://pay", ignoreCase = true)) {
            return null
        }

        val queryPart = trimmed.substringAfter("?", "")
        if (queryPart.isBlank()) return null

        val params = mutableMapOf<String, String>()
        queryPart.split("&").forEach { pair ->
            val idx = pair.indexOf("=")
            if (idx > 0) {
                val key = pair.substring(0, idx).lowercase(Locale.ROOT)
                val rawVal = pair.substring(idx + 1)
                val decoded = try {
                    URLDecoder.decode(rawVal, "UTF-8")
                } catch (_: Exception) {
                    rawVal
                }
                params[key] = decoded.trim()
            }
        }

        val pa = params["pa"] ?: return null
        if (!pa.contains("@") || pa.length < 4) return null

        val pn = params["pn"]?.takeIf { it.isNotBlank() } ?: pa.substringBefore("@")
        val amRaw = params["am"]
        val amountRupees = if (!amRaw.isNullOrBlank()) {
            val parsedDouble = amRaw.toDoubleOrNull() ?: return null
            if (parsedDouble <= 0.0) return null
            kotlin.math.round(parsedDouble).toLong()
        } else {
            null
        }

        return ParsedUpiQr(
            payeeName = pn,
            payeeUpi = pa,
            amountRupees = amountRupees
        )
    }
}
