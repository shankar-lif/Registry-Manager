package com.example

import com.example.core.security.PasswordHasher
import com.example.core.security.PiiMasking
import com.example.core.security.TotpManager
import com.example.data.model.BiharReferenceData
import com.example.data.model.OcrDocumentType
import com.example.data.model.PartyMember
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryComplianceValidator
import com.example.data.ocr.OcrTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistryEnhancementTests {

    // -------------------------------------------------------------------------
    // 1. Salted PBKDF2-HMAC-SHA256 Password Hashing
    // -------------------------------------------------------------------------

    @Test
    fun passwordHasher_hashesWithUniqueSaltAndVerifies() {
        val h1 = PasswordHasher.hashPassword("SashiAdmin@2026", iterations = 10_000)
        val h2 = PasswordHasher.hashPassword("SashiAdmin@2026", iterations = 10_000)

        assertNotEquals("Salted hashes for identical passwords must differ", h1, h2)
        assertTrue(h1.startsWith("pbkdf2_sha256$10000$"))
        assertTrue(PasswordHasher.verifyPassword("SashiAdmin@2026", h1))
        assertTrue(PasswordHasher.verifyPassword("SashiAdmin@2026", h2))
        assertFalse(PasswordHasher.verifyPassword("WrongPass@2026", h1))
        assertFalse(PasswordHasher.verifyPassword("", h1))
    }

    @Test
    fun passwordHasher_strengthValidationEnforced() {
        assertNotNull(PasswordHasher.validatePasswordStrength("short1A"))
        assertNotNull(PasswordHasher.validatePasswordStrength("alllowercase1"))
        assertNotNull(PasswordHasher.validatePasswordStrength("ALLUPPERCASE1"))
        assertNotNull(PasswordHasher.validatePasswordStrength("NoDigitsHere"))
        assertNull(PasswordHasher.validatePasswordStrength("StrongPass2026"))
    }

    // -------------------------------------------------------------------------
    // 2. RFC 6238 Google Authenticator TOTP 2FA
    // -------------------------------------------------------------------------

    @Test
    fun totpManager_roundTripBase32AndCodeVerification() {
        val secret = TotpManager.generateBase32Secret()
        assertTrue(secret.length >= 32)
        val decoded = TotpManager.decodeBase32(secret)
        assertEquals(secret, TotpManager.encodeBase32(decoded))

        val fixedTime = 1_760_000_000_000L
        val code = TotpManager.generateCode(secret, fixedTime)
        assertEquals(6, code.length)
        assertTrue(TotpManager.verifyCode(secret, code, fixedTime))
        // Still valid within ±1 step (30s)
        assertTrue(TotpManager.verifyCode(secret, code, fixedTime + 30_000L))
        // Invalid far away
        assertFalse(TotpManager.verifyCode(secret, code, fixedTime + 300_000L))
        assertFalse(TotpManager.verifyCode(secret, "000000", fixedTime) && code != "000000")

        val uri = TotpManager.buildOtpAuthUri(userId = "sashi_admin", secret = secret)
        assertTrue(uri.startsWith("otpauth://totp/"))
        assertTrue(uri.contains("secret=$secret"))
        assertTrue(uri.contains("Sashi"))
    }

    // -------------------------------------------------------------------------
    // 3. PII Masking & Audit Log Sanitization
    // -------------------------------------------------------------------------

    @Test
    fun piiMasking_masksAadhaarPanAndSanitizesAuditText() {
        assertEquals("XXXX-XXXX-9012", PiiMasking.maskAadhaar("1234 5678 9012"))
        assertEquals("9012", PiiMasking.extractAadhaarLast4("1234-5678-9012"))
        assertTrue(PiiMasking.isValidPan("ABCDE1234F"))
        assertFalse(PiiMasking.isValidPan("12345ABCDE"))
        assertEquals("ABXXX1234F", PiiMasking.maskPan("ABCDE1234F"))

        val rawAudit = "Confirmed OCR Aadhaar 1234 5678 9012 and PAN ABCDE1234F for buyer"
        val clean = PiiMasking.sanitizeForAuditLog(rawAudit)
        assertFalse(clean.contains("1234 5678 9012"))
        assertFalse(clean.contains("ABCDE1234F"))
        assertTrue(clean.contains("XXXX-XXXX-9012"))
        assertTrue(clean.contains("ABXXX1234F"))
    }

    // -------------------------------------------------------------------------
    // 4. On-Device OCR Text Parser (Aadhaar Front, Aadhaar Back, PAN)
    // -------------------------------------------------------------------------

    @Test
    fun ocrParser_extractsAadhaarFrontWithMaskedNumber() {
        val sampleFront = """
            GOVERNMENT OF INDIA
            Ramesh Kumar Sinha
            DOB: 14/08/1984
            MALE
            4512 8890 3421
        """.trimIndent()

        val parsed = OcrTextParser.parse(sampleFront, OcrDocumentType.AADHAAR_FRONT)
        assertEquals("Ramesh Kumar Sinha", parsed.fullName)
        assertEquals("14/08/1984", parsed.dob)
        assertEquals("Male", parsed.gender)
        assertEquals("XXXX-XXXX-3421", parsed.aadhaarMasked)
    }

    @Test
    fun ocrParser_extractsAadhaarBackAddressAndGuardian() {
        val sampleBack = """
            Unique Identification Authority of India
            Address: S/O Suresh Prasad Sinha,
            Boring Road, Patna, Bihar - 800001
        """.trimIndent()

        val parsed = OcrTextParser.parse(sampleBack, OcrDocumentType.AADHAAR_BACK)
        assertTrue(parsed.address.contains("Patna", ignoreCase = true))
        assertTrue(parsed.address.contains("800001"))
        assertTrue(parsed.guardianOrFatherName.contains("Suresh Prasad Sinha", ignoreCase = true))
    }

    @Test
    fun ocrParser_extractsPanNumberAndValidatesFormat() {
        val samplePan = """
            INCOME TAX DEPARTMENT
            GOVT. OF INDIA
            Permanent Account Number Card
            AFZPK7190K
            Name
            SUNITA DEVI
            Father's Name
            MOHAN PRASAD
            12/03/1979
        """.trimIndent()

        val parsed = OcrTextParser.parse(samplePan, OcrDocumentType.PAN)
        assertEquals("AFZPK7190K", parsed.panNumber)
        assertTrue(parsed.isPanValidFormat)
        assertEquals("12/03/1979", parsed.dob)
    }

    // -------------------------------------------------------------------------
    // 5. Conditional ₹10,00,000 PAN Threshold & Mandatory Aadhaar Compliance
    // -------------------------------------------------------------------------

    @Test
    fun panThreshold_strictlyBasedOnTransactionAmountNotCircleRate() {
        assertFalse(BiharReferenceData.isPanMandatoryForAmount(999_999.99))
        assertTrue(BiharReferenceData.isPanMandatoryForAmount(1_000_000.0))
        assertTrue(BiharReferenceData.isPanMandatoryForAmount(2_500_000.0))

        val buyerAadhaarOnly = PartyMember(
            partyId = "b1",
            name = "Buyer One",
            idNumber = "XXXX-XXXX-1111",
            aadhaarFrontConfirmed = true,
            aadhaarBackConfirmed = true,
            panConfirmed = false
        )
        val sellerAadhaarOnly = PartyMember(
            partyId = "s1",
            name = "Seller One",
            idNumber = "XXXX-XXXX-2222",
            aadhaarFrontConfirmed = true,
            aadhaarBackConfirmed = true,
            panConfirmed = false
        )

        // Circle rate is 15 Lakh, but transaction/consideration amount is 9.5 Lakh -> PAN must remain OPTIONAL
        val appUnder10L = RegistryApplication(
            id = "app-1",
            applicantName = "Buyer One",
            buyers = listOf(buyerAadhaarOnly.toMap()),
            sellers = listOf(sellerAadhaarOnly.toMap()),
            valuationDetails = mapOf(
                "circleRateValue" to 1_500_000.0,
                "considerationAmount" to 950_000.0
            )
        )
        assertFalse(appUnder10L.isPanMandatory)
        val resUnder = RegistryComplianceValidator.validateForFinalSubmission(appUnder10L, emptyList(), emptyList())
        assertTrue("Under ₹10L with confirmed Aadhaar should pass without PAN", resUnder.isValid)
        assertFalse(resUnder.isPanRequired)

        // Consideration amount exactly ₹10,00,000 -> PAN becomes MANDATORY and blocks submission
        val appAt10L = appUnder10L.copy(
            valuationDetails = mapOf(
                "circleRateValue" to 800_000.0,
                "considerationAmount" to 1_000_000.0
            )
        )
        assertTrue(appAt10L.isPanMandatory)
        val resAt10L = RegistryComplianceValidator.validateForFinalSubmission(appAt10L, emptyList(), emptyList())
        assertFalse("At ₹10L without confirmed PAN must block submission", resAt10L.isValid)
        assertTrue(resAt10L.isPanRequired)

        // Once both parties confirm valid PAN, >= ₹10L passes cleanly
        val appAt10LWithPan = appAt10L.copy(
            buyers = listOf(buyerAadhaarOnly.copy(panNumber = "ABCDE1234F", panConfirmed = true).toMap()),
            sellers = listOf(sellerAadhaarOnly.copy(panNumber = "PQRST5678G", panConfirmed = true).toMap())
        )
        val resWithPan = RegistryComplianceValidator.validateForFinalSubmission(appAt10LWithPan, emptyList(), emptyList())
        assertTrue("At ₹10L with confirmed Aadhaar & PAN must pass", resWithPan.isValid)
    }

    @Test
    fun complianceValidator_blocksSubmissionWhenAadhaarOcrMissing() {
        val buyerNoAadhaar = PartyMember(partyId = "b1", name = "Buyer Missing KYC")
        val sellerWithAadhaar = PartyMember(
            partyId = "s1",
            name = "Seller OK",
            idNumber = "XXXX-XXXX-2222",
            aadhaarFrontConfirmed = true,
            aadhaarBackConfirmed = true
        )
        val app = RegistryApplication(
            id = "app-2",
            applicantName = "Buyer Missing KYC",
            buyers = listOf(buyerNoAadhaar.toMap()),
            sellers = listOf(sellerWithAadhaar.toMap()),
            valuationDetails = mapOf("considerationAmount" to 500_000.0)
        )
        val res = RegistryComplianceValidator.validateForFinalSubmission(app, emptyList(), emptyList())
        assertFalse(res.isValid)
        assertTrue(res.errors.any { it.contains("Aadhaar", ignoreCase = true) })
    }
}
