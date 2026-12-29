package com.example.crypto

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val ciphertext: String,
    val iv: String,
    val keyVersion: Int = 1
)

/**
 * Pure JCA End-to-End Encryption engine compatible with Android API 24+ and plain JVM tests:
 * - ECDH on NIST P-256 (secp256r1) for identity key exchange
 * - HKDF-SHA256 for session key derivation
 * - AES-256-GCM with fresh 12-byte IV per message for authenticated encryption
 * - SHA-256 formatted 60-digit Safety Numbers for out-of-band key verification
 */
object E2eeCryptoManager {
    private const val EC_ALGORITHM = "EC"
    private const val EC_CURVE = "secp256r1"
    private const val KEY_AGREEMENT_ALGORITHM = "ECDH"
    private const val HMAC_ALGORITHM = "HmacSHA256"
    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val AES_KEY_LENGTH_BYTES = 32
    private val HKDF_INFO = "CipherChat-E2EE-v1".toByteArray(StandardCharsets.UTF_8)

    private val secureRandom = SecureRandom()

    fun generateIdentityKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance(EC_ALGORITHM)
        generator.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
        return generator.generateKeyPair()
    }

    fun encodePublicKey(publicKey: PublicKey): String = Base64Codec.encode(publicKey.encoded)

    fun decodePublicKey(encoded: String): PublicKey {
        val bytes = Base64Codec.decode(encoded)
        return KeyFactory.getInstance(EC_ALGORITHM).generatePublic(X509EncodedKeySpec(bytes))
    }

    fun encodePrivateKey(privateKey: PrivateKey): String = Base64Codec.encode(privateKey.encoded)

    fun decodePrivateKey(encoded: String): PrivateKey {
        val bytes = Base64Codec.decode(encoded)
        return KeyFactory.getInstance(EC_ALGORITHM).generatePrivate(PKCS8EncodedKeySpec(bytes))
    }

    fun generateRandomGroupKey(): ByteArray {
        val key = ByteArray(AES_KEY_LENGTH_BYTES)
        secureRandom.nextBytes(key)
        return key
    }

    fun deriveSharedKey(
        myPrivateKey: PrivateKey,
        peerPublicKey: PublicKey,
        salt: ByteArray = ByteArray(32)
    ): ByteArray {
        val keyAgreement = KeyAgreement.getInstance(KEY_AGREEMENT_ALGORITHM)
        keyAgreement.init(myPrivateKey)
        keyAgreement.doPhase(peerPublicKey, true)
        val sharedSecret = keyAgreement.generateSecret()
        return hkdfSha256(ikm = sharedSecret, salt = salt, info = HKDF_INFO, length = AES_KEY_LENGTH_BYTES)
    }

    fun encrypt(plaintext: String, sessionKey: ByteArray, keyVersion: Int = 1): EncryptedPayload {
        require(sessionKey.size == AES_KEY_LENGTH_BYTES) { "Session key must be 256 bits (32 bytes)" }
        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(sessionKey, "AES"),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        )
        val ciphertextBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return EncryptedPayload(
            ciphertext = Base64Codec.encode(ciphertextBytes),
            iv = Base64Codec.encode(iv),
            keyVersion = keyVersion
        )
    }

    fun decrypt(payload: EncryptedPayload, sessionKey: ByteArray): String {
        require(sessionKey.size == AES_KEY_LENGTH_BYTES) { "Session key must be 256 bits (32 bytes)" }
        val iv = Base64Codec.decode(payload.iv)
        val ciphertextBytes = Base64Codec.decode(payload.ciphertext)
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(sessionKey, "AES"),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        )
        val plainBytes = cipher.doFinal(ciphertextBytes)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    fun wrapGroupKey(
        groupKey: ByteArray,
        myPrivateKey: PrivateKey,
        recipientPublicKey: PublicKey
    ): String {
        val pairwiseKey = deriveSharedKey(myPrivateKey, recipientPublicKey)
        val wrapped = encrypt(Base64Codec.encode(groupKey), pairwiseKey)
        return "${wrapped.iv}:${wrapped.ciphertext}"
    }

    fun unwrapGroupKey(
        wrappedString: String,
        myPrivateKey: PrivateKey,
        senderPublicKey: PublicKey
    ): ByteArray {
        val parts = wrappedString.split(":", limit = 2)
        require(parts.size == 2) { "Invalid wrapped group key format" }
        val pairwiseKey = deriveSharedKey(myPrivateKey, senderPublicKey)
        val keyBase64 = decrypt(EncryptedPayload(ciphertext = parts[1], iv = parts[0]), pairwiseKey)
        return Base64Codec.decode(keyBase64)
    }

    fun computeFingerprint(publicKeyBase64: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(Base64Codec.decode(publicKeyBase64))
        return digest.take(8).joinToString(" ") { "%02X".format(it) }
    }

    /**
     * Computes a deterministic 60-digit numeric Safety Number (12 groups of 5 digits)
     * from both participants' public keys, independent of order.
     */
    fun computeSafetyNumber(publicKeyA: String, publicKeyB: String): String {
        val ordered = listOf(publicKeyA, publicKeyB).sorted()
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(ordered[0].toByteArray(StandardCharsets.UTF_8))
        digest.update(byteArrayOf(0x00))
        digest.update(ordered[1].toByteArray(StandardCharsets.UTF_8))
        val firstHash = digest.digest()
        val secondHash = MessageDigest.getInstance("SHA-256").digest(firstHash)
        val combined = firstHash + secondHash
        val buffer = ByteBuffer.wrap(combined)
        val groups = List(12) {
            val value = (buffer.int.toLong() and 0x7FFFFFFFL) % 100000L
            value.toString().padStart(5, '0')
        }
        return groups.chunked(4).joinToString("\n") { it.joinToString("  ") }
    }

    internal fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prkMac = Mac.getInstance(HMAC_ALGORITHM)
        prkMac.init(SecretKeySpec(if (salt.isEmpty()) ByteArray(32) else salt, HMAC_ALGORITHM))
        val prk = prkMac.doFinal(ikm)

        val expandMac = Mac.getInstance(HMAC_ALGORITHM)
        expandMac.init(SecretKeySpec(prk, HMAC_ALGORITHM))
        var t = ByteArray(0)
        val okm = ByteArray(length)
        var offset = 0
        var counter = 1
        while (offset < length) {
            expandMac.reset()
            expandMac.update(t)
            expandMac.update(info)
            expandMac.update(counter.toByte())
            t = expandMac.doFinal()
            val toCopy = minOf(t.size, length - offset)
            System.arraycopy(t, 0, okm, offset, toCopy)
            offset += toCopy
            counter++
        }
        return okm
    }
}

/**
 * Pure Kotlin RFC 4648 Base64 codec so encryption works identically on Android API 24+ and JVM tests.
 */
object Base64Codec {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
        this['='.code] = 0
    }

    fun encode(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val hasB1 = i + 1 < input.size
            val hasB2 = i + 2 < input.size
            val b1 = if (hasB1) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) input[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(ALPHABET[(triple ushr 18) and 0x3F])
            sb.append(ALPHABET[(triple ushr 12) and 0x3F])
            sb.append(if (hasB1) ALPHABET[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    fun decode(input: String): ByteArray {
        val clean = input.filterNot { it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        require(clean.length % 4 == 0) { "Invalid Base64 length" }
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val outputLength = (clean.length / 4) * 3 - padding
        val output = ByteArray(outputLength)
        var inIdx = 0
        var outIdx = 0
        while (inIdx < clean.length) {
            val c0 = decodeChar(clean[inIdx])
            val c1 = decodeChar(clean[inIdx + 1])
            val c2 = decodeChar(clean[inIdx + 2])
            val c3 = decodeChar(clean[inIdx + 3])
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < outputLength) output[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            if (outIdx < outputLength) output[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            if (outIdx < outputLength) output[outIdx++] = (triple and 0xFF).toByte()
            inIdx += 4
        }
        return output
    }

    private fun decodeChar(ch: Char): Int {
        val value = if (ch.code < 128) DECODE_TABLE[ch.code] else -1
        require(value >= 0) { "Invalid Base64 character: $ch" }
        return value
    }
}
