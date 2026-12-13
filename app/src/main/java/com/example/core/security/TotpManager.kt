package com.example.core.security

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * RFC 6238 Time-Based One-Time Password (TOTP) manager compatible with Google Authenticator
 * and any standard authenticator app. Independent from Google Sign-In / Google OAuth.
 */
object TotpManager {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val TIME_STEP_SECONDS = 30L
    private const val CODE_DIGITS = 6
    private val secureRandom = SecureRandom()

    fun generateBase32Secret(byteLength: Int = 20): String {
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return encodeBase32(bytes)
    }

    fun generateRecoveryCodes(count: Int = 8): List<String> {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return List(count) {
            val part1 = (1..4).map { chars[secureRandom.nextInt(chars.length)] }.joinToString("")
            val part2 = (1..4).map { chars[secureRandom.nextInt(chars.length)] }.joinToString("")
            "$part1-$part2"
        }
    }

    fun buildOtpAuthUri(
        userId: String,
        secret: String,
        issuer: String = "Sashi & Company",
        accountLabelPrefix: String = "Registry Manager"
    ): String {
        val encIssuer = URLEncoder.encode(issuer, "UTF-8").replace("+", "%20")
        val encLabel = URLEncoder.encode("$accountLabelPrefix:$userId", "UTF-8").replace("+", "%20")
        return "otpauth://totp/$encLabel?secret=$secret&issuer=$encIssuer&algorithm=SHA1&digits=$CODE_DIGITS&period=$TIME_STEP_SECONDS"
    }

    fun generateCode(secretBase32: String, timeMillis: Long = System.currentTimeMillis()): String {
        val key = decodeBase32(secretBase32)
        if (key.isEmpty()) return ""
        val counter = (timeMillis / 1000L) / TIME_STEP_SECONDS
        val data = ByteBuffer.allocate(8).putLong(counter).array()

        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(data)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val modulo = 10.0.pow(CODE_DIGITS).toInt()
        val otp = binary % modulo
        return String.format(Locale.US, "%0${CODE_DIGITS}d", otp)
    }

    fun verifyCode(
        secretBase32: String,
        userInputCode: String,
        timeMillis: Long = System.currentTimeMillis(),
        windowSteps: Int = 1
    ): Boolean {
        val clean = userInputCode.filter { it.isDigit() }
        if (clean.length != CODE_DIGITS) return false
        for (offset in -windowSteps..windowSteps) {
            val candidateMillis = timeMillis + offset * TIME_STEP_SECONDS * 1000L
            val expected = generateCode(secretBase32, candidateMillis)
            if (expected.isNotEmpty() && constantTimeEquals(expected, clean)) {
                return true
            }
        }
        return false
    }

    fun generateQrBitmap(uri: String, sizePx: Int = 512): Bitmap? {
        return try {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.parseColor("#0A3C6F") else Color.WHITE)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBase32(data: ByteArray): String {
        val result = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                bitsLeft -= 5
                result.append(BASE32_ALPHABET[index])
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            result.append(BASE32_ALPHABET[index])
        }
        return result.toString()
    }

    fun decodeBase32(encoded: String): ByteArray {
        val clean = encoded.uppercase(Locale.US).replace(Regex("[^A-Z2-7]"), "")
        val out = ByteArray((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        var outIndex = 0
        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out[outIndex++] = ((buffer shr (bitsLeft - 8)) and 0xFF).toByte()
                bitsLeft -= 8
            }
        }
        return out.copyOf(outIndex)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }
}
