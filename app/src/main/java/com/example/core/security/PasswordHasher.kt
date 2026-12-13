package com.example.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Salted PBKDF2-HMAC-SHA256 password hashing compatible across Android API 24..36 and JVM tests.
 * Never stores or logs plaintext passwords. Uses constant-time verification.
 */
object PasswordHasher {
    private const val ALGORITHM_PREFIX = "pbkdf2_sha256"
    private const val DEFAULT_ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val KEY_BYTES = 32
    private val secureRandom = SecureRandom()

    fun hashPassword(password: String, iterations: Int = DEFAULT_ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = pbkdf2HmacSha256(password.toByteArray(Charsets.UTF_8), salt, iterations, KEY_BYTES)
        val saltB64 = encodeBase64(salt)
        val hashB64 = encodeBase64(derived)
        return "$ALGORITHM_PREFIX$$iterations$$saltB64$$hashB64"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        if (password.isEmpty() || storedHash.isBlank()) return false
        val parts = storedHash.split("$")
        if (parts.size != 4 || parts[0] != ALGORITHM_PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations < 10_000 || iterations > 1_000_000) return false
        return try {
            val salt = decodeBase64(parts[2])
            val expected = decodeBase64(parts[3])
            val actual = pbkdf2HmacSha256(
                password.toByteArray(Charsets.UTF_8),
                salt,
                iterations,
                expected.size
            )
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun validatePasswordStrength(password: String): String? {
        return when {
            password.length < 8 -> "Password must be at least 8 characters."
            !password.any { it.isUpperCase() } -> "Password must include at least one uppercase letter."
            !password.any { it.isLowerCase() } -> "Password must include at least one lowercase letter."
            !password.any { it.isDigit() } -> "Password must include at least one number."
            else -> null
        }
    }

    private fun pbkdf2HmacSha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        dkLen: Int
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val keySpec = SecretKeySpec(password, "HmacSHA256")
        mac.init(keySpec)

        val hLen = mac.macLength
        val blockCount = (dkLen + hLen - 1) / hLen
        val output = ByteArray(blockCount * hLen)
        val intBuf = ByteArray(4)

        for (block in 1..blockCount) {
            intBuf[0] = (block ushr 24).toByte()
            intBuf[1] = (block ushr 16).toByte()
            intBuf[2] = (block ushr 8).toByte()
            intBuf[3] = block.toByte()

            mac.reset()
            mac.update(salt)
            mac.update(intBuf)
            var u = mac.doFinal()
            val t = u.copyOf()

            for (i in 2..iterations) {
                mac.reset()
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, output, (block - 1) * hLen, hLen)
        }
        return output.copyOf(dkLen)
    }

    private fun encodeBase64(bytes: ByteArray): String =
        try {
            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        } catch (_: Throwable) {
            Base64.getEncoder().encodeToString(bytes)
        }

    private fun decodeBase64(value: String): ByteArray =
        try {
            android.util.Base64.decode(value, android.util.Base64.NO_WRAP)
        } catch (_: Throwable) {
            Base64.getDecoder().decode(value)
        }
}
