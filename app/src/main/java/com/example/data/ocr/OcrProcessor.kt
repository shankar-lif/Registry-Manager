package com.example.data.ocr

import android.content.Context
import android.net.Uri
import com.example.core.security.PiiMasking
import com.example.data.model.OcrDocumentType
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ExtractedOcrData(
    val documentType: OcrDocumentType,
    val fullName: String = "",
    val guardianOrFatherName: String = "",
    val dob: String = "",
    val gender: String = "",
    val address: String = "",
    val aadhaarMasked: String = "",
    val panNumber: String = "",
    val isPanValidFormat: Boolean = false,
    val confidenceNote: String = ""
) {
    fun toFieldMap(): Map<String, String> = buildMap {
        if (fullName.isNotBlank()) put("fullName", fullName)
        if (guardianOrFatherName.isNotBlank()) put("guardianOrFatherName", guardianOrFatherName)
        if (dob.isNotBlank()) put("dob", dob)
        if (gender.isNotBlank()) put("gender", gender)
        if (address.isNotBlank()) put("address", address)
        if (aadhaarMasked.isNotBlank()) put("aadhaarMasked", aadhaarMasked)
        if (panNumber.isNotBlank()) put("panNumber", panNumber)
    }
}

/**
 * Pure Kotlin parser for Indian Aadhaar (Front/Back) and PAN cards.
 * Separated from Android ML Kit runtime for reliable JVM unit testing.
 */
object OcrTextParser {
    private val DOB_REGEX = Regex("\\b(0?[1-9]|[12][0-9]|3[01])[/\\-.](0?[1-9]|1[0-2])[/\\-.](19\\d{2}|20\\d{2})\\b")
    private val YOB_REGEX = Regex("(?:Year\\s+of\\s+Birth|YOB)[:\\s-]*((?:19|20)\\d{2})", RegexOption.IGNORE_CASE)
    private val AADHAAR_REGEX = Regex("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b")
    private val PAN_REGEX = Regex("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b")
    private val PIN_CODE_REGEX = Regex("\\b[1-9][0-9]{5}\\b")

    private val NOISE_KEYWORDS = listOf(
        "GOVERNMENT", "INDIA", "UNIQUE", "IDENTIFICATION", "AUTHORITY", "AADHAAR",
        "INCOME TAX", "DEPARTMENT", "PERMANENT ACCOUNT", "NUMBER", "CARD",
        "SIGNATURE", "MERA", "PEHCHAN", "HELP@", "WWW.", "UIDAI", "GOVT", "DOB",
        "DATE OF BIRTH", "YEAR OF BIRTH", "MALE", "FEMALE", "TRANSGENDER", "ADDRESS"
    )

    fun parse(rawText: String, documentType: OcrDocumentType): ExtractedOcrData {
        return when (documentType) {
            OcrDocumentType.AADHAAR_FRONT -> parseAadhaarFront(rawText)
            OcrDocumentType.AADHAAR_BACK -> parseAadhaarBack(rawText)
            OcrDocumentType.PAN -> parsePanCard(rawText)
        }
    }

    fun parseAadhaarFront(rawText: String): ExtractedOcrData {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }

        val dob = DOB_REGEX.find(rawText)?.value
            ?: YOB_REGEX.find(rawText)?.groupValues?.getOrNull(1)
            ?: ""

        val upper = rawText.uppercase(Locale.US)
        val gender = when {
            upper.contains("TRANSGENDER") -> "Transgender"
            upper.contains("FEMALE") -> "Female"
            upper.contains("MALE") -> "Male"
            else -> ""
        }

        // Mask Aadhaar strictly — only retain last 4 digits formatted as XXXX-XXXX-1234
        val rawAadhaar = AADHAAR_REGEX.find(rawText)?.value.orEmpty()
        val maskedAadhaar = if (rawAadhaar.isNotBlank()) PiiMasking.maskAadhaar(rawAadhaar) else ""

        // Heuristic: Full Name usually appears on the line immediately preceding DOB / YOB / S/O / W/O
        val dobLineIdx = lines.indexOfFirst { line ->
            DOB_REGEX.containsMatchIn(line) || YOB_REGEX.containsMatchIn(line) ||
                line.uppercase(Locale.US).contains("DOB") || line.uppercase(Locale.US).contains("YEAR OF BIRTH")
        }
        val candidateName = findLikelyName(lines, dobLineIdx)

        val guardian = extractGuardianFromLines(lines)

        return ExtractedOcrData(
            documentType = OcrDocumentType.AADHAAR_FRONT,
            fullName = candidateName,
            guardianOrFatherName = guardian,
            dob = dob,
            gender = gender,
            aadhaarMasked = maskedAadhaar,
            confidenceNote = if (candidateName.isNotBlank() || dob.isNotBlank()) {
                "Extracted on-device via ML Kit. Please review & confirm."
            } else {
                "Low text clarity. Please verify or edit fields manually before confirming."
            }
        )
    }

    fun parseAadhaarBack(rawText: String): ExtractedOcrData {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val guardian = extractGuardianFromLines(lines)

        val addrStartIdx = lines.indexOfFirst { line ->
            val u = line.uppercase(Locale.US)
            u.startsWith("ADDRESS") || u.contains("ADDRESS:") ||
                u.startsWith("S/O") || u.startsWith("W/O") || u.startsWith("D/O") || u.startsWith("C/O")
        }

        val addressLines = if (addrStartIdx >= 0) {
            lines.drop(addrStartIdx)
                .map { it.replace(Regex("(?i)^address\\s*:?\\s*"), "").trim() }
                .filter { line ->
                    val u = line.uppercase(Locale.US)
                    line.isNotBlank() &&
                        !AADHAAR_REGEX.containsMatchIn(line) &&
                        !u.contains("UIDAI") && !u.contains("WWW.") && !u.contains("HELP@") &&
                        !u.contains("1947") && !u.contains("UNIQUE IDENTIFICATION")
                }
                .take(6)
        } else {
            // Fallback: pick lines around PIN code
            val pinIdx = lines.indexOfFirst { PIN_CODE_REGEX.containsMatchIn(it) }
            if (pinIdx >= 0) {
                lines.subList((pinIdx - 3).coerceAtLeast(0), (pinIdx + 1).coerceAtMost(lines.size))
            } else emptyList()
        }

        val address = addressLines.joinToString(", ")
            .replace(Regex(",\\s*,"), ",")
            .trim(',', ' ')

        val rawAadhaar = AADHAAR_REGEX.find(rawText)?.value.orEmpty()
        val maskedAadhaar = if (rawAadhaar.isNotBlank()) PiiMasking.maskAadhaar(rawAadhaar) else ""

        return ExtractedOcrData(
            documentType = OcrDocumentType.AADHAAR_BACK,
            guardianOrFatherName = guardian,
            address = address,
            aadhaarMasked = maskedAadhaar,
            confidenceNote = if (address.isNotBlank()) {
                "Address extracted on-device. Please review & confirm."
            } else {
                "Could not detect clear address block. Please enter or refine address manually."
            }
        )
    }

    fun parsePanCard(rawText: String): ExtractedOcrData {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val normalizedUpper = rawText.uppercase(Locale.US)
        val panMatch = PAN_REGEX.find(normalizedUpper)?.value.orEmpty()
        val dob = DOB_REGEX.find(rawText)?.value.orEmpty()

        // Explicit label matching (modern PAN cards include "Name" and "Father's Name")
        var fullName = ""
        var fatherName = ""
        for (i in lines.indices) {
            val u = lines[i].uppercase(Locale.US)
            if (u.contains("FATHER") && i + 1 < lines.size && fatherName.isBlank()) {
                val next = lines[i + 1]
                if (isLikelyPersonName(next)) fatherName = next
            } else if ((u == "NAME" || u.endsWith("/ NAME") || u.startsWith("NAME:")) && i + 1 < lines.size && fullName.isBlank()) {
                val next = lines[i + 1]
                if (isLikelyPersonName(next)) fullName = next
            }
        }

        // Positional fallback for classic PAN layout (Name, Father's Name, DOB)
        if (fullName.isBlank() || fatherName.isBlank()) {
            val nameCandidates = lines.filter { line ->
                isLikelyPersonName(line) && !PAN_REGEX.containsMatchIn(line.uppercase(Locale.US))
            }
            if (fullName.isBlank() && nameCandidates.isNotEmpty()) {
                fullName = nameCandidates[0]
            }
            if (fatherName.isBlank() && nameCandidates.size >= 2) {
                fatherName = nameCandidates[1]
            }
        }

        return ExtractedOcrData(
            documentType = OcrDocumentType.PAN,
            fullName = fullName,
            guardianOrFatherName = fatherName,
            dob = dob,
            panNumber = panMatch,
            isPanValidFormat = PiiMasking.isValidPan(panMatch),
            confidenceNote = if (PiiMasking.isValidPan(panMatch)) {
                "Valid PAN format detected ($panMatch). Please verify Name & Father's Name."
            } else {
                "PAN number not clearly detected. Enter or verify 10-character PAN (e.g. ABCDE1234F)."
            }
        )
    }

    private fun extractGuardianFromLines(lines: List<String>): String {
        val regex = Regex("(?i)(?:S/O|W/O|D/O|C/O)[:\\s.-]*([A-Za-z .]{3,50})")
        for (line in lines) {
            val m = regex.find(line)
            if (m != null) {
                val name = m.groupValues[1].trim(',', '.', ' ')
                if (name.length >= 3) return name
            }
        }
        return ""
    }

    private fun findLikelyName(lines: List<String>, anchorIndex: Int): String {
        if (anchorIndex > 0) {
            for (i in (anchorIndex - 1) downTo (anchorIndex - 3).coerceAtLeast(0)) {
                if (isLikelyPersonName(lines[i])) return lines[i]
            }
        }
        return lines.firstOrNull { isLikelyPersonName(it) }.orEmpty()
    }

    private fun isLikelyPersonName(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 3 || trimmed.length > 60) return false
        if (trimmed.any { it.isDigit() }) return false
        val upper = trimmed.uppercase(Locale.US)
        if (NOISE_KEYWORDS.any { upper.contains(it) }) return false
        val letters = trimmed.count { it.isLetter() }
        return letters >= 3 && trimmed.all { it.isLetter() || it == ' ' || it == '.' || it == '-' }
    }
}

/**
 * On-device Google ML Kit OCR engine for Aadhaar (Front/Back) and PAN cards.
 * Never transmits Aadhaar/PAN images to external third-party OCR servers.
 */
class MlKitOcrProcessor(private val context: Context) {
    private val appContext = context.applicationContext

    suspend fun processImageFile(
        file: File,
        documentType: OcrDocumentType
    ): Result<ExtractedOcrData> = withContext(Dispatchers.IO) {
        try {
            val image = InputImage.fromFilePath(appContext, Uri.fromFile(file))
            val rawText = recognizeText(image)
            Result.success(OcrTextParser.parse(rawText, documentType))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun recognizeText(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(visionText.text)
                }
                .addOnFailureListener { error ->
                    recognizer.close()
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }
}
