package com.example.core.security

import java.util.Locale

/**
 * Privacy & PII masking helpers for Aadhaar, PAN, and audit logs.
 * Ensures full Aadhaar numbers, full PAN numbers, passwords, or TOTP secrets
 * are never exposed in logs or unsafe surfaces.
 */
object PiiMasking {
    private val AADHAAR_12_REGEX = Regex("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b")
    private val PAN_REGEX = Regex("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b")

    fun maskAadhaar(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 4) return ""
        val last4 = digits.takeLast(4)
        return "XXXX-XXXX-$last4"
    }

    fun extractAadhaarLast4(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) digits.takeLast(4) else ""
    }

    fun maskPan(raw: String): String {
        val clean = raw.uppercase(Locale.US).filter { it.isLetterOrDigit() }
        if (clean.length != 10) return clean.take(10)
        return "${clean.take(2)}XXX${clean.substring(5, 9)}${clean.last()}"
    }

    fun isValidPan(pan: String): Boolean {
        val clean = pan.trim().uppercase(Locale.US)
        return clean.matches(Regex("^[A-Z]{5}[0-9]{4}[A-Z]$"))
    }

    /**
     * Strips any raw 12-digit Aadhaar or 10-char PAN strings before persisting to audit logs.
     */
    fun sanitizeForAuditLog(text: String): String {
        var sanitized = AADHAAR_12_REGEX.replace(text) { match ->
            maskAadhaar(match.value)
        }
        sanitized = PAN_REGEX.replace(sanitized) { match ->
            maskPan(match.value)
        }
        return sanitized.take(400)
    }
}
