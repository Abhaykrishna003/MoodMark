package com.abhaykrishna.moodmark.data.repository

import org.junit.Assert.*
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupCryptoUtilsTest {

    private val password = "SecurePassword123!".toCharArray()
    private val payload = "{\"formatVersion\":1,\"testData\":\"Hello World\"}"

    @Test
    fun testEncryptionDecryptionRoundtrip() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!

        val decryptResult = BackupCryptoUtils.decrypt(containerJson, password)
        assertTrue(decryptResult.isSuccess)
        assertEquals(payload, decryptResult.getOrNull())
    }

    @Test
    fun testWrongPassword() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!

        val wrongPassword = "WrongPassword999!".toCharArray()
        val decryptResult = BackupCryptoUtils.decrypt(containerJson, wrongPassword)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testSameLengthCiphertextTampering() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!

        val dummyBytes = ByteArray(32) { 0x41 }
        val dummyBase64 = Base64.getEncoder().encodeToString(dummyBytes)
        val tamperedJson = containerJson.replace(Regex("\"ciphertext\": \"[^\"]+\""), "\"ciphertext\": \"$dummyBase64\"")

        val decryptResult = BackupCryptoUtils.decrypt(tamperedJson, password)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testSameLengthSaltTampering() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!

        val dummySalt = ByteArray(16) { 0x42 }
        val dummyBase64 = Base64.getEncoder().encodeToString(dummySalt)
        val tamperedJson = containerJson.replace(Regex("\"salt\": \"[^\"]+\""), "\"salt\": \"$dummyBase64\"")

        val decryptResult = BackupCryptoUtils.decrypt(tamperedJson, password)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testSameLengthNonceTampering() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!

        val dummyNonce = ByteArray(12) { 0x43 }
        val dummyBase64 = Base64.getEncoder().encodeToString(dummyNonce)
        val tamperedJson = containerJson.replace(Regex("\"nonce\": \"[^\"]+\""), "\"nonce\": \"$dummyBase64\"")

        val decryptResult = BackupCryptoUtils.decrypt(tamperedJson, password)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testGenuineIndependentAadTampering() {
        val salt = ByteArray(16) { 0x01 }
        val nonce = ByteArray(12) { 0x02 }
        val iterations = 210000
        val spec = PBEKeySpec(password, salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val cipherEnc = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpecEnc = GCMParameterSpec(128, nonce)
        cipherEnc.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpecEnc)
        val saltBase64 = Base64.getEncoder().encodeToString(salt)
        val nonceBase64 = Base64.getEncoder().encodeToString(nonce)
        val originalAad = "v=1|c=AES-256-GCM|k=PBKDF2WithHmacSHA256|i=210000|s=$saltBase64|n=$nonceBase64".toByteArray(StandardCharsets.UTF_8)
        cipherEnc.updateAAD(originalAad)
        val ciphertext = cipherEnc.doFinal(payload.toByteArray(StandardCharsets.UTF_8))

        val cipherDec = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpecDec = GCMParameterSpec(128, nonce)
        cipherDec.init(Cipher.DECRYPT_MODE, secretKey, gcmSpecDec)

        val modifiedAad = "v=1|c=AES-256-GCM|k=PBKDF2WithHmacSHA256|i=210000|s=$saltBase64|n=TAMPERED_NONCE".toByteArray(StandardCharsets.UTF_8)
        cipherDec.updateAAD(modifiedAad)

        try {
            cipherDec.doFinal(ciphertext)
            fail("Expected authentication failure due to AAD tampering")
        } catch (e: Exception) {
            assertTrue(e is javax.crypto.AEADBadTagException || e.cause is javax.crypto.AEADBadTagException || e.message?.contains("Tag mismatch") == true || e.message?.contains("mac check failed") == true)
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    @Test
    fun testAuthenticatedInvalidUtf8Rejection() {
        val invalidUtf8Bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x00.toByte())
        val salt = ByteArray(16) { 0x05 }
        val nonce = ByteArray(12) { 0x06 }
        val spec = PBEKeySpec(password, salt, 210000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()

        val secretKey = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(128, nonce)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)

        val saltBase64 = Base64.getEncoder().encodeToString(salt)
        val nonceBase64 = Base64.getEncoder().encodeToString(nonce)
        val aad = "v=1|c=AES-256-GCM|k=PBKDF2WithHmacSHA256|i=210000|s=$saltBase64|n=$nonceBase64".toByteArray(StandardCharsets.UTF_8)
        cipher.updateAAD(aad)
        val ciphertextBytes = cipher.doFinal(invalidUtf8Bytes)
        val ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertextBytes)

        val container = BackupCryptoUtils.EncryptedContainer(
            containerVersion = 1,
            cipher = "AES-256-GCM",
            kdf = "PBKDF2WithHmacSHA256",
            kdfIterations = 210000,
            salt = saltBase64,
            nonce = nonceBase64,
            ciphertext = ciphertextBase64
        )

        val decryptResult = BackupCryptoUtils.decrypt(container.toJsonString(), password)
        assertTrue(decryptResult.isFailure)
        assertTrue(decryptResult.exceptionOrNull()?.message?.contains("UTF-8") == true)
    }

    @Test
    fun testUnsupportedVersion() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val tamperedJson = containerJson.replace("\"containerVersion\": 1", "\"containerVersion\": 2")

        val decryptResult = BackupCryptoUtils.decrypt(tamperedJson, password)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testUnsupportedCipher() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val tamperedJson = containerJson.replace("\"cipher\": \"AES-256-GCM\"", "\"cipher\": \"AES-CBC\"")

        val decryptResult = BackupCryptoUtils.decrypt(tamperedJson, password)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testUnsupportedKdf() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val tamperedJson = containerJson.replace("\"kdf\": \"PBKDF2WithHmacSHA256\"", "\"kdf\": \"PBKDF2WithHmacSHA1\"")

        val decryptResult = BackupCryptoUtils.decrypt(tamperedJson, password)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testMalformedContainerAndInvalidBase64() {
        val malformedJson = "{\"containerVersion\":1,\"bad\":\"json\"}"
        val decryptResult = BackupCryptoUtils.decrypt(malformedJson, password)
        assertTrue(decryptResult.isFailure)

        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val invalidBase64Json = encryptResult.getOrNull()!!.replace(Regex("\"salt\": \"[^\"]+\""), "\"salt\": \"NOT_BASE64!!!\"")
        val invalidBase64Result = BackupCryptoUtils.decrypt(invalidBase64Json, password)
        assertTrue(invalidBase64Result.isFailure)
    }

    @Test
    fun testMissingAndUnexpectedFields() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!

        val missingFieldJson = containerJson.replace(Regex("\"cipher\": \"[^\"]+\",\n"), "")
        val missingResult = BackupCryptoUtils.decrypt(missingFieldJson, password)
        assertTrue(missingResult.isFailure)

        val unexpectedFieldJson = containerJson.replace("}", ",\n  \"unexpectedField\": \"evil\"\n}")
        val unexpectedResult = BackupCryptoUtils.decrypt(unexpectedFieldJson, password)
        assertTrue(unexpectedResult.isFailure)
    }

    @Test
    fun testUnicodePassword() {
        val unicodePassword = "🔒Password🔑123!éàü".toCharArray()
        val encryptResult = BackupCryptoUtils.encrypt(payload, unicodePassword)
        if (encryptResult.isFailure) {
            val ex = encryptResult.exceptionOrNull()
            fail("Encryption failed: ${ex?.javaClass?.name}: ${ex?.message}")
        }
        assertTrue(encryptResult.isSuccess)

        val decryptResult = BackupCryptoUtils.decrypt(encryptResult.getOrNull()!!, unicodePassword)
        if (decryptResult.isFailure) {
            val ex = decryptResult.exceptionOrNull()
            fail("Decryption failed: ${ex?.javaClass?.name}: ${ex?.message}")
        }
        assertTrue(decryptResult.isSuccess)
        assertEquals(payload, decryptResult.getOrNull())
    }

    @Test
    fun testEmptyPasswordRejection() {
        val emptyPassword = "".toCharArray()
        val encryptResult = BackupCryptoUtils.encrypt(payload, emptyPassword)
        assertTrue(encryptResult.isFailure)

        val decryptResult = BackupCryptoUtils.decrypt(payload, emptyPassword)
        assertTrue(decryptResult.isFailure)
    }

    @Test
    fun testKdfParameterBounds() {
        val lowIterResult = BackupCryptoUtils.encrypt(payload, password, 50000)
        assertTrue(lowIterResult.isFailure)

        val highIterResult = BackupCryptoUtils.encrypt(payload, password, 2000000)
        assertTrue(highIterResult.isFailure)
    }

    @Test
    fun testDuplicateJsonKeysWithWhitespace() {
        val duplicateKeyJson = "{\n" +
                "  \"containerVersion\": 1,\n" +
                "  \"cipher\": \"AES-256-GCM\",\n" +
                "  \"kdf\": \"PBKDF2WithHmacSHA256\",\n" +
                "  \"kdfIterations\": 210000,\n" +
                "  \"salt\": \"AABBCCDD\",\n" +
                "  \"nonce\": \"AABBCCDD\",\n" +
                "  \"ciphertext\": \"AABBCCDD\",\n" +
                "  \"containerVersion\" : 2\n" +
                "}"
        val result = BackupCryptoUtils.decrypt(duplicateKeyJson, password)
        assertTrue(result.isFailure)
    }

    @Test
    fun testTrailingJsonContent() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val trailingJson = encryptResult.getOrNull()!! + " extra data"
        val result = BackupCryptoUtils.decrypt(trailingJson, password)
        assertTrue(result.isFailure)
    }

    @Test
    fun testBase64MissingPadding() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val missingPadJson = containerJson.replace(Regex("\"salt\": \"([^\"]+)=\""), "\"salt\": \"$1\"")
        assertTrue(BackupCryptoUtils.decrypt(missingPadJson, password).isFailure)
    }

    @Test
    fun testBase64ExcessPadding() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val excessPadJson = containerJson.replace(Regex("\"salt\": \"([^\"]+)\""), "\"salt\": \"$1===\"")
        assertTrue(BackupCryptoUtils.decrypt(excessPadJson, password).isFailure)
    }

    @Test
    fun testBase64InvalidPaddingPosition() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val invalidPadPosJson = containerJson.replace(Regex("\"salt\": \"([^\"]+)\""), "\"salt\": \"=SGVs\"")
        assertTrue(BackupCryptoUtils.decrypt(invalidPadPosJson, password).isFailure)
    }

    @Test
    fun testBase64InvalidCharacters() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val invalidCharsJson = containerJson.replace(Regex("\"salt\": \"[^\"]+\""), "\"salt\": \"NOT_BASE64!!!\"")
        assertTrue(BackupCryptoUtils.decrypt(invalidCharsJson, password).isFailure)
    }

    @Test
    fun testBase64NonCanonical() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!
        val nonCanonicalJson = containerJson.replace(Regex("\"salt\": \"[^\"]+\""), "\"salt\": \"SGVsbG8===\"")
        assertTrue(BackupCryptoUtils.decrypt(nonCanonicalJson, password).isFailure)
    }

    @Test
    fun testOversizedCiphertextLength() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val hugeCiphertext = "A".repeat(BackupCryptoUtils.MAX_CIPHERTEXT_BASE64_LENGTH + 10)
        val oversizedJson = encryptResult.getOrNull()!!.replace(Regex("\"ciphertext\": \"[^\"]+\""), "\"ciphertext\": \"$hugeCiphertext\"")
        val result = BackupCryptoUtils.decrypt(oversizedJson, password)
        assertTrue(result.isFailure)
    }

    @Test
    fun testOversizedCompleteContainer() {
        val hugeContainer = "{" + "a".repeat((BackupCryptoUtils.MAX_CONTAINER_SIZE_BYTES + 100).toInt()) + "}"
        val result = BackupCryptoUtils.decrypt(hugeContainer, password)
        assertTrue(result.isFailure)
    }

    @Test
    fun testContainerVersionOverflow() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val overflowJson = encryptResult.getOrNull()!!.replace("\"containerVersion\": 1", "\"containerVersion\": 3000000000")
        assertTrue(BackupCryptoUtils.decrypt(overflowJson, password).isFailure)
    }

    @Test
    fun testKdfIterationsOverflow() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val overflowJson = encryptResult.getOrNull()!!.replace("\"kdfIterations\": 210000", "\"kdfIterations\": 3000000000")
        assertTrue(BackupCryptoUtils.decrypt(overflowJson, password).isFailure)
    }

    @Test
    fun testDecimalValues() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val decimalJson = encryptResult.getOrNull()!!.replace("\"containerVersion\": 1", "\"containerVersion\": 1.5")
        assertTrue(BackupCryptoUtils.decrypt(decimalJson, password).isFailure)
    }

    @Test
    fun testExponentNotation() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val exponentJson = encryptResult.getOrNull()!!.replace("\"kdfIterations\": 210000", "\"kdfIterations\": 2.1e5")
        assertTrue(BackupCryptoUtils.decrypt(exponentJson, password).isFailure)
    }

    @Test
    fun testLeadingZeroInteger() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val leadingZeroJson = encryptResult.getOrNull()!!.replace("\"containerVersion\": 1", "\"containerVersion\": 01")
        assertTrue(BackupCryptoUtils.decrypt(leadingZeroJson, password).isFailure)
    }

    @Test
    fun testNegativeInteger() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val negativeJson = encryptResult.getOrNull()!!.replace("\"containerVersion\": 1", "\"containerVersion\": -1")
        assertTrue(BackupCryptoUtils.decrypt(negativeJson, password).isFailure)
    }

    @Test
    fun testValidSurrogatePair() {
        val validSurrogateContainer = "{\n" +
                "  \"containerVersion\": 1,\n" +
                "  \"cipher\": \"\\uD83D\\uDD12\",\n" +
                "  \"kdf\": \"PBKDF2WithHmacSHA256\",\n" +
                "  \"kdfIterations\": 210000,\n" +
                "  \"salt\": \"AABBCCDD\",\n" +
                "  \"nonce\": \"AABBCCDD\",\n" +
                "  \"ciphertext\": \"AABBCCDD\"\n" +
                "}"
        val res = BackupCryptoUtils.decrypt(validSurrogateContainer, password)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("Unsupported cipher algorithm") == true)
    }

    @Test
    fun testLoneHighSurrogate() {
        val loneHighContainer = "{\n" +
                "  \"containerVersion\": 1,\n" +
                "  \"cipher\": \"\\uD83D\",\n" +
                "  \"kdf\": \"PBKDF2WithHmacSHA256\",\n" +
                "  \"kdfIterations\": 210000,\n" +
                "  \"salt\": \"AABBCCDD\",\n" +
                "  \"nonce\": \"AABBCCDD\",\n" +
                "  \"ciphertext\": \"AABBCCDD\"\n" +
                "}"
        val res = BackupCryptoUtils.decrypt(loneHighContainer, password)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("surrogate") == true)
    }

    @Test
    fun testLoneLowSurrogate() {
        val loneLowContainer = "{\n" +
                "  \"containerVersion\": 1,\n" +
                "  \"cipher\": \"\\uDD12\",\n" +
                "  \"kdf\": \"PBKDF2WithHmacSHA256\",\n" +
                "  \"kdfIterations\": 210000,\n" +
                "  \"salt\": \"AABBCCDD\",\n" +
                "  \"nonce\": \"AABBCCDD\",\n" +
                "  \"ciphertext\": \"AABBCCDD\"\n" +
                "}"
        val res = BackupCryptoUtils.decrypt(loneLowContainer, password)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("surrogate") == true)
    }

    @Test
    fun testInvalidHexUnicodeEscape() {
        val invalidHexContainer = "{\n" +
                "  \"containerVersion\": 1,\n" +
                "  \"cipher\": \"\\uZZZZ\",\n" +
                "  \"kdf\": \"PBKDF2WithHmacSHA256\",\n" +
                "  \"kdfIterations\": 210000,\n" +
                "  \"salt\": \"AABBCCDD\",\n" +
                "  \"nonce\": \"AABBCCDD\",\n" +
                "  \"ciphertext\": \"AABBCCDD\"\n" +
                "}"
        val res = BackupCryptoUtils.decrypt(invalidHexContainer, password)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("Invalid unicode escape") == true)
    }

    @Test
    fun testUnescapedControlCharacter() {
        val ctrlCharContainer = "{\n" +
                "  \"containerVersion\": 1,\n" +
                "  \"cipher\": \"\u0001\",\n" +
                "  \"kdf\": \"PBKDF2WithHmacSHA256\",\n" +
                "  \"kdfIterations\": 210000,\n" +
                "  \"salt\": \"AABBCCDD\",\n" +
                "  \"nonce\": \"AABBCCDD\",\n" +
                "  \"ciphertext\": \"AABBCCDD\"\n" +
                "}"
        val res = BackupCryptoUtils.decrypt(ctrlCharContainer, password)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("control character") == true)
    }

    @Test
    fun testJsonGrammarDefects() {
        val encryptResult = BackupCryptoUtils.encrypt(payload, password)
        assertTrue(encryptResult.isSuccess)
        val containerJson = encryptResult.getOrNull()!!

        // Trailing comma
        val trailingComma = containerJson.replace("}", ",\n}")
        assertTrue(BackupCryptoUtils.decrypt(trailingComma, password).isFailure)

        // Repeated comma
        val repeatedComma = containerJson.replace(",", ",,")
        assertTrue(BackupCryptoUtils.decrypt(repeatedComma, password).isFailure)
    }
}
