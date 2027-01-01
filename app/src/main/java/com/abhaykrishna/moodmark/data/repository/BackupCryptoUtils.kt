package com.abhaykrishna.moodmark.data.repository

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Arrays
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCryptoUtils {

    const val CONTAINER_VERSION = 1
    const val CIPHER_ALGORITHM = "AES-256-GCM"
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val DEFAULT_ITERATIONS = 210000
    const val MIN_ITERATIONS = 100000
    const val MAX_ITERATIONS = 1000000
    const val SALT_LENGTH = 16
    const val NONCE_LENGTH = 12
    const val TAG_LENGTH_BITS = 128
    const val AES_KEY_LENGTH_BITS = 256
    const val MAX_PAYLOAD_SIZE_BYTES = 50 * 1024 * 1024L // 50 MB
    const val MAX_CONTAINER_SIZE_BYTES = 65 * 1024 * 1024L // 65 MB
    const val MIN_CIPHERTEXT_BYTES = 16 // Minimum length for GCM auth tag

    const val SALT_BASE64_LENGTH = 24  // 16 bytes -> 24 chars
    const val NONCE_LENGTH_BASE64 = 16 // 12 bytes -> 16 chars
    val MAX_CIPHERTEXT_BASE64_LENGTH = (((MAX_PAYLOAD_SIZE_BYTES + 16) * 4 / 3) + 4).toInt()

    data class EncryptedContainer(
        val containerVersion: Int,
        val cipher: String,
        val kdf: String,
        val kdfIterations: Int,
        val salt: String, // Base64
        val nonce: String, // Base64
        val ciphertext: String // Base64
    ) {
        fun toJsonString(): String {
            return "{\n" +
                    "  \"containerVersion\": $containerVersion,\n" +
                    "  \"cipher\": \"$cipher\",\n" +
                    "  \"kdf\": \"$kdf\",\n" +
                    "  \"kdfIterations\": $kdfIterations,\n" +
                    "  \"salt\": \"$salt\",\n" +
                    "  \"nonce\": \"$nonce\",\n" +
                    "  \"ciphertext\": \"$ciphertext\"\n" +
                    "}"
        }
    }

    data class ParsedContainer(
        val containerVersion: Int,
        val cipher: String,
        val kdf: String,
        val kdfIterations: Int,
        val salt: String,
        val nonce: String,
        val ciphertext: String
    )

    sealed class JsonValue {
        data class Str(val value: String) : JsonValue()
        data class Num(val value: String) : JsonValue()
    }

    private fun isJsonWhitespace(c: Char): Boolean {
        return c == ' ' || c == '\t' || c == '\r' || c == '\n'
    }

    private fun normalizePassword(password: CharArray): CharArray {
        val normalized = Normalizer.normalize(String(password), Normalizer.Form.NFC)
        return normalized.toCharArray()
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val cleanPassword = normalizePassword(password)
        val spec = PBEKeySpec(cleanPassword, salt, iterations, AES_KEY_LENGTH_BITS)
        try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            return factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            Arrays.fill(cleanPassword, '\u0000')
        }
    }

    private fun serializeAad(containerVersion: Int, cipher: String, kdf: String, kdfIterations: Int, saltBase64: String, nonceBase64: String): ByteArray {
        val aadString = "v=$containerVersion|c=$cipher|k=$kdf|i=$kdfIterations|s=$saltBase64|n=$nonceBase64"
        return aadString.toByteArray(StandardCharsets.UTF_8)
    }

    private fun parseString(input: String, pos: Int): Result<Pair<String, Int>> {
        if (pos >= input.length || input[pos] != '"') {
            return Result.failure(IllegalArgumentException("Expected string starting with '\"' at position $pos"))
        }
        val sb = StringBuilder()
        var i = pos + 1
        var escaped = false
        while (i < input.length) {
            val c = input[i]
            if (escaped) {
                when (c) {
                    '"', '\\', '/' -> sb.append(c)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000c')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 4 >= input.length) {
                            return Result.failure(IllegalArgumentException("Unterminated unicode escape sequence"))
                        }
                        val hex = input.substring(i + 1, i + 5)
                        if (!hex.matches("^[0-9a-fA-F]{4}$".toRegex())) {
                            return Result.failure(IllegalArgumentException("Invalid unicode escape sequence \\u$hex"))
                        }
                        val codePoint = hex.toInt(16)
                        if (Character.isHighSurrogate(codePoint.toChar())) {
                            i += 4
                            if (i + 6 < input.length && input[i + 1] == '\\' && input[i + 2] == 'u') {
                                val lowHex = input.substring(i + 3, i + 7)
                                if (lowHex.matches("^[0-9a-fA-F]{4}$".toRegex())) {
                                    val lowCodePoint = lowHex.toInt(16)
                                    if (Character.isLowSurrogate(lowCodePoint.toChar())) {
                                        sb.append(codePoint.toChar())
                                        sb.append(lowCodePoint.toChar())
                                        i += 6
                                    } else {
                                        return Result.failure(IllegalArgumentException("High surrogate not followed by valid low surrogate"))
                                    }
                                } else {
                                    return Result.failure(IllegalArgumentException("High surrogate not followed by valid low surrogate"))
                                }
                            } else {
                                return Result.failure(IllegalArgumentException("Lone high surrogate"))
                            }
                        } else if (Character.isLowSurrogate(codePoint.toChar())) {
                            return Result.failure(IllegalArgumentException("Lone low surrogate"))
                        } else {
                            sb.append(codePoint.toChar())
                            i += 4
                        }
                    }
                    else -> return Result.failure(IllegalArgumentException("Invalid escape character '\\$c'"))
                }
                escaped = false
            } else if (c == '\\') {
                escaped = true
            } else if (c == '"') {
                return Result.success(sb.toString() to (i + 1))
            } else {
                if (c.code < 32) {
                    return Result.failure(IllegalArgumentException("Unescaped control character in string"))
                }
                if (Character.isHighSurrogate(c)) {
                    if (i + 1 < input.length && Character.isLowSurrogate(input[i + 1])) {
                        sb.append(c)
                        sb.append(input[i + 1])
                        i++
                    } else {
                        return Result.failure(IllegalArgumentException("Lone raw high surrogate"))
                    }
                } else if (Character.isLowSurrogate(c)) {
                    return Result.failure(IllegalArgumentException("Lone raw low surrogate"))
                } else {
                    sb.append(c)
                }
            }
            i++
        }
        return Result.failure(IllegalArgumentException("Unterminated string literal"))
    }

    private fun parseNumber(input: String, pos: Int): Result<Pair<String, Int>> {
        var i = pos
        val sb = StringBuilder()
        if (i < input.length && input[i] == '-') {
            sb.append('-')
            i++
        }
        if (i >= input.length || !input[i].isDigit()) {
            return Result.failure(IllegalArgumentException("Expected digit after minus sign or at number start"))
        }
        while (i < input.length && (input[i].isDigit() || input[i] == '.' || input[i] == 'e' || input[i] == 'E' || input[i] == '+' || input[i] == '-')) {
            sb.append(input[i])
            i++
        }
        return Result.success(sb.toString() to i)
    }

    private fun parseContainerJson(json: String): Result<ParsedContainer> {
        val trimmed = json.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return Result.failure(IllegalArgumentException("Malformed JSON: must start with { and end with }"))
        }

        var i = 0
        while (i < json.length && isJsonWhitespace(json[i])) i++
        if (i >= json.length || json[i] != '{') {
            return Result.failure(IllegalArgumentException("Expected '{'"))
        }
        i++

        val fields = mutableMapOf<String, JsonValue>()
        val seenKeys = mutableSetOf<String>()
        var expectingCommaOrClose = false

        while (i < json.length) {
            while (i < json.length && isJsonWhitespace(json[i])) i++
            if (i >= json.length) return Result.failure(IllegalArgumentException("Unexpected end of JSON"))

            if (json[i] == '}') {
                if (!expectingCommaOrClose && fields.isNotEmpty()) {
                    return Result.failure(IllegalArgumentException("Malformed JSON: trailing comma before closing brace"))
                }
                i++
                break
            }

            if (json[i] == ',') {
                if (!expectingCommaOrClose) {
                    return Result.failure(IllegalArgumentException("Malformed JSON: unexpected or repeated comma"))
                }
                i++
                while (i < json.length && isJsonWhitespace(json[i])) i++
                if (i < json.length && json[i] == '}') {
                    return Result.failure(IllegalArgumentException("Malformed JSON: trailing comma before closing brace"))
                }
                expectingCommaOrClose = false
                continue
            }

            if (expectingCommaOrClose) {
                return Result.failure(IllegalArgumentException("Malformed JSON: expected comma or closing brace"))
            }

            val keyRes = parseString(json, i)
            if (keyRes.isFailure) return Result.failure(keyRes.exceptionOrNull()!!)
            val (key, nextI1) = keyRes.getOrNull()!!
            i = nextI1

            while (i < json.length && isJsonWhitespace(json[i])) i++
            if (i >= json.length || json[i] != ':') {
                return Result.failure(IllegalArgumentException("Expected ':' after key '$key'"))
            }
            i++

            while (i < json.length && isJsonWhitespace(json[i])) i++
            if (i >= json.length) return Result.failure(IllegalArgumentException("Unexpected end of JSON after colon"))

            if (seenKeys.contains(key)) {
                return Result.failure(IllegalArgumentException("Duplicate key '$key'"))
            }
            seenKeys.add(key)

            val c = json[i]
            val jsonVal: JsonValue
            val nextI2: Int

            if (c == '"') {
                val valRes = parseString(json, i)
                if (valRes.isFailure) return Result.failure(valRes.exceptionOrNull()!!)
                val (strVal, nIdx) = valRes.getOrNull()!!
                jsonVal = JsonValue.Str(strVal)
                nextI2 = nIdx
            } else if (c.isDigit() || c == '-') {
                val numRes = parseNumber(json, i)
                if (numRes.isFailure) return Result.failure(numRes.exceptionOrNull()!!)
                val (numVal, nIdx) = numRes.getOrNull()!!
                jsonVal = JsonValue.Num(numVal)
                nextI2 = nIdx
            } else if (c == '{' || c == '[' || c == 't' || c == 'f' || c == 'n') {
                return Result.failure(IllegalArgumentException("Forbidden JSON type (objects, arrays, booleans, or nulls are not supported)"))
            } else {
                return Result.failure(IllegalArgumentException("Unexpected JSON value start character '$c'"))
            }
            i = nextI2
            fields[key] = jsonVal
            expectingCommaOrClose = true

            while (i < json.length && isJsonWhitespace(json[i])) i++
            if (i < json.length && json[i] == ',') {
                i++
                expectingCommaOrClose = false
            }
        }

        while (i < json.length && isJsonWhitespace(json[i])) i++
        if (i < json.length) {
            return Result.failure(IllegalArgumentException("Trailing content after closing brace"))
        }

        val allowedKeys = setOf("containerVersion", "cipher", "kdf", "kdfIterations", "salt", "nonce", "ciphertext")
        if (seenKeys != allowedKeys) {
            return Result.failure(IllegalArgumentException("Container contains unexpected or missing keys: found $seenKeys, expected $allowedKeys"))
        }

        val verVal = fields["containerVersion"] ?: return Result.failure(IllegalArgumentException("Missing containerVersion"))
        if (verVal !is JsonValue.Num) {
            return Result.failure(IllegalArgumentException("containerVersion must be a JSON integer number"))
        }
        val rawVersion = verVal.value
        if (rawVersion.contains('.') || rawVersion.contains('e', ignoreCase = true) || rawVersion.startsWith("-") || (rawVersion.startsWith("0") && rawVersion.length > 1) || !rawVersion.matches("^[0-9]+$".toRegex())) {
            return Result.failure(IllegalArgumentException("containerVersion must be a strict non-negative integer without leading zeros"))
        }
        val versionLong = rawVersion.toLongOrNull() ?: return Result.failure(IllegalArgumentException("containerVersion overflow"))
        if (versionLong > Int.MAX_VALUE) {
            return Result.failure(IllegalArgumentException("containerVersion exceeds Int.MAX_VALUE"))
        }
        val version = versionLong.toInt()

        val cipherVal = fields["cipher"] ?: return Result.failure(IllegalArgumentException("Missing cipher"))
        if (cipherVal !is JsonValue.Str) return Result.failure(IllegalArgumentException("cipher must be a JSON string"))
        val cipher = cipherVal.value

        val kdfVal = fields["kdf"] ?: return Result.failure(IllegalArgumentException("Missing kdf"))
        if (kdfVal !is JsonValue.Str) return Result.failure(IllegalArgumentException("kdf must be a JSON string"))
        val kdf = kdfVal.value

        val iterVal = fields["kdfIterations"] ?: return Result.failure(IllegalArgumentException("Missing kdfIterations"))
        if (iterVal !is JsonValue.Num) {
            return Result.failure(IllegalArgumentException("kdfIterations must be a JSON integer number"))
        }
        val rawIter = iterVal.value
        if (rawIter.contains('.') || rawIter.contains('e', ignoreCase = true) || rawIter.startsWith("-") || (rawIter.startsWith("0") && rawIter.length > 1) || !rawIter.matches("^[0-9]+$".toRegex())) {
            return Result.failure(IllegalArgumentException("kdfIterations must be a strict non-negative integer without leading zeros"))
        }
        val iterLong = rawIter.toLongOrNull() ?: return Result.failure(IllegalArgumentException("kdfIterations overflow"))
        if (iterLong > Int.MAX_VALUE) {
            return Result.failure(IllegalArgumentException("kdfIterations exceeds Int.MAX_VALUE"))
        }
        val iterations = iterLong.toInt()

        val saltVal = fields["salt"] ?: return Result.failure(IllegalArgumentException("Missing salt"))
        if (saltVal !is JsonValue.Str) return Result.failure(IllegalArgumentException("salt must be a JSON string"))
        val salt = saltVal.value

        val nonceVal = fields["nonce"] ?: return Result.failure(IllegalArgumentException("Missing nonce"))
        if (nonceVal !is JsonValue.Str) return Result.failure(IllegalArgumentException("nonce must be a JSON string"))
        val nonce = nonceVal.value

        val ciphertextVal = fields["ciphertext"] ?: return Result.failure(IllegalArgumentException("Missing ciphertext"))
        if (ciphertextVal !is JsonValue.Str) return Result.failure(IllegalArgumentException("ciphertext must be a JSON string"))
        val ciphertext = ciphertextVal.value

        return Result.success(ParsedContainer(version, cipher, kdf, iterations, salt, nonce, ciphertext))
    }

    private fun validateAndDecodeBase64(base64Str: String, expectedDecodedLength: Int? = null, maxLength: Int = MAX_CIPHERTEXT_BASE64_LENGTH): Result<ByteArray> {
        if (base64Str.length > maxLength) {
            return Result.failure(IllegalArgumentException("Base64 string exceeds maximum allowed length of $maxLength"))
        }
        if (!base64Str.matches("^[A-Za-z0-9+/]*={0,2}$".toRegex()) || base64Str.length % 4 != 0) {
            return Result.failure(IllegalArgumentException("Invalid Base64 format or non-canonical padding"))
        }
        val decoded = try {
            Base64.getDecoder().decode(base64Str)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Base64 decoding failed: ${e.message}"))
        }

        val result = try {
            val reEncoded = Base64.getEncoder().encodeToString(decoded)
            if (reEncoded != base64Str) {
                Result.failure<ByteArray>(IllegalArgumentException("Non-canonical Base64 encoding detected"))
            } else if (expectedDecodedLength != null && decoded.size != expectedDecodedLength) {
                Result.failure<ByteArray>(IllegalArgumentException("Decoded length mismatch: expected $expectedDecodedLength, got ${decoded.size}"))
            } else {
                Result.success(decoded)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }

        if (result.isFailure) {
            Arrays.fill(decoded, 0.toByte())
        }
        return result
    }

    private fun decodeUtf8Strict(bytes: ByteArray): Result<String> {
        return try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            val charBuffer = decoder.decode(java.nio.ByteBuffer.wrap(bytes))
            Result.success(charBuffer.toString())
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Decrypted payload contains malformed or unmappable UTF-8 bytes: ${e.message}"))
        }
    }

    fun encrypt(payload: String, password: CharArray, iterations: Int = DEFAULT_ITERATIONS): Result<String> {
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Password cannot be empty"))
        }
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            return Result.failure(IllegalArgumentException("KDF iterations out of allowed bounds: $iterations"))
        }
        if (payload.length > MAX_PAYLOAD_SIZE_BYTES) {
            return Result.failure(IllegalArgumentException("Payload character length exceeds maximum allowed size"))
        }

        var payloadBytes: ByteArray? = null
        var salt: ByteArray? = null
        var nonce: ByteArray? = null
        var keyBytes: ByteArray? = null
        var ciphertextBytes: ByteArray? = null
        var aad: ByteArray? = null

        try {
            payloadBytes = payload.toByteArray(StandardCharsets.UTF_8)
            if (payloadBytes.size > MAX_PAYLOAD_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException("Payload exceeds maximum allowed size of 50 MB"))
            }

            salt = ByteArray(SALT_LENGTH)
            SecureRandom().nextBytes(salt)

            nonce = ByteArray(NONCE_LENGTH)
            SecureRandom().nextBytes(nonce)

            keyBytes = deriveKey(password, salt, iterations)
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val gcmSpec = GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)

            val saltBase64 = Base64.getEncoder().encodeToString(salt)
            val nonceBase64 = Base64.getEncoder().encodeToString(nonce)

            aad = serializeAad(CONTAINER_VERSION, CIPHER_ALGORITHM, KDF_ALGORITHM, iterations, saltBase64, nonceBase64)
            cipher.updateAAD(aad)

            ciphertextBytes = cipher.doFinal(payloadBytes)
            val ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertextBytes)

            val container = EncryptedContainer(
                containerVersion = CONTAINER_VERSION,
                cipher = CIPHER_ALGORITHM,
                kdf = KDF_ALGORITHM,
                kdfIterations = iterations,
                salt = saltBase64,
                nonce = nonceBase64,
                ciphertext = ciphertextBase64
            )

            val containerJson = container.toJsonString()
            if (containerJson.toByteArray(StandardCharsets.UTF_8).size > MAX_CONTAINER_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException("Container exceeds maximum allowed size"))
            }

            return Result.success(containerJson)
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            payloadBytes?.let { Arrays.fill(it, 0.toByte()) }
            salt?.let { Arrays.fill(it, 0.toByte()) }
            nonce?.let { Arrays.fill(it, 0.toByte()) }
            keyBytes?.let { Arrays.fill(it, 0.toByte()) }
            ciphertextBytes?.let { Arrays.fill(it, 0.toByte()) }
            aad?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun decrypt(containerJson: String, password: CharArray): Result<String> {
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Password cannot be empty"))
        }
        if (containerJson.length > MAX_CONTAINER_SIZE_BYTES) {
            return Result.failure(IllegalArgumentException("Container character length exceeds maximum allowed size"))
        }

        var containerBytes: ByteArray? = null
        var salt: ByteArray? = null
        var nonce: ByteArray? = null
        var ciphertext: ByteArray? = null
        var keyBytes: ByteArray? = null
        var decryptedBytes: ByteArray? = null
        var aad: ByteArray? = null

        try {
            containerBytes = containerJson.toByteArray(StandardCharsets.UTF_8)
            if (containerBytes.size > MAX_CONTAINER_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException("Container exceeds maximum allowed size of 65 MB"))
            }

            val parsedResult = parseContainerJson(containerJson)
            if (parsedResult.isFailure) {
                return Result.failure(parsedResult.exceptionOrNull()!!)
            }
            val container = parsedResult.getOrNull()!!

            if (container.containerVersion != CONTAINER_VERSION) {
                return Result.failure(IllegalArgumentException("Unsupported container version: ${container.containerVersion}"))
            }

            if (container.cipher != CIPHER_ALGORITHM) {
                return Result.failure(IllegalArgumentException("Unsupported cipher algorithm: ${container.cipher}"))
            }

            if (container.kdf != KDF_ALGORITHM) {
                return Result.failure(IllegalArgumentException("Unsupported KDF algorithm: ${container.kdf}"))
            }

            if (container.kdfIterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
                return Result.failure(IllegalArgumentException("KDF iterations out of allowed bounds: ${container.kdfIterations}"))
            }

            val saltResult = validateAndDecodeBase64(container.salt, SALT_LENGTH, SALT_BASE64_LENGTH)
            if (saltResult.isFailure) return Result.failure(saltResult.exceptionOrNull()!!)
            salt = saltResult.getOrNull()!!

            val nonceResult = validateAndDecodeBase64(container.nonce, NONCE_LENGTH, NONCE_LENGTH_BASE64)
            if (nonceResult.isFailure) return Result.failure(nonceResult.exceptionOrNull()!!)
            nonce = nonceResult.getOrNull()!!

            val ciphertextResult = validateAndDecodeBase64(container.ciphertext, null, MAX_CIPHERTEXT_BASE64_LENGTH)
            if (ciphertextResult.isFailure) return Result.failure(ciphertextResult.exceptionOrNull()!!)
            ciphertext = ciphertextResult.getOrNull()!!

            if (ciphertext.size < MIN_CIPHERTEXT_BYTES) {
                return Result.failure(IllegalArgumentException("Ciphertext too short to contain valid authentication tag"))
            }

            if (ciphertext.size > MAX_PAYLOAD_SIZE_BYTES + 16) {
                return Result.failure(IllegalArgumentException("Decoded ciphertext exceeds maximum allowed payload size"))
            }

            keyBytes = deriveKey(password, salt, container.kdfIterations)
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val gcmSpec = GCMParameterSpec(TAG_LENGTH_BITS, nonce)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)

            aad = serializeAad(container.containerVersion, container.cipher, container.kdf, container.kdfIterations, container.salt, container.nonce)
            cipher.updateAAD(aad)

            decryptedBytes = cipher.doFinal(ciphertext)
            val utf8Result = decodeUtf8Strict(decryptedBytes)
            if (utf8Result.isFailure) return Result.failure(utf8Result.exceptionOrNull()!!)
            return Result.success(utf8Result.getOrNull()!!)
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            containerBytes?.let { Arrays.fill(it, 0.toByte()) }
            salt?.let { Arrays.fill(it, 0.toByte()) }
            nonce?.let { Arrays.fill(it, 0.toByte()) }
            ciphertext?.let { Arrays.fill(it, 0.toByte()) }
            keyBytes?.let { Arrays.fill(it, 0.toByte()) }
            decryptedBytes?.let { Arrays.fill(it, 0.toByte()) }
            aad?.let { Arrays.fill(it, 0.toByte()) }
        }
    }
}
