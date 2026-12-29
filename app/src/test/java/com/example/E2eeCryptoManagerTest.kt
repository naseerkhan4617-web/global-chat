package com.example

import com.example.crypto.Base64Codec
import com.example.crypto.E2eeCryptoManager
import com.example.crypto.EncryptedPayload
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import javax.crypto.AEADBadTagException

class E2eeCryptoManagerTest {

    @Test
    fun `base64 codec round trips arbitrary byte arrays`() {
        val samples = listOf(
            ByteArray(0),
            byteArrayOf(0x00),
            byteArrayOf(0x01, 0x02),
            "CipherChat E2EE 🔐 Hello World!".toByteArray(Charsets.UTF_8)
        )
        samples.forEach { sample ->
            val encoded = Base64Codec.encode(sample)
            assertArrayEquals(sample, Base64Codec.decode(encoded))
        }
    }

    @Test
    fun `ECDH key agreement derives identical 256-bit AES session key for both peers`() {
        val alice = E2eeCryptoManager.generateIdentityKeyPair()
        val bob = E2eeCryptoManager.generateIdentityKeyPair()

        val aliceShared = E2eeCryptoManager.deriveSharedKey(alice.private, bob.public)
        val bobShared = E2eeCryptoManager.deriveSharedKey(bob.private, alice.public)

        assertEquals(32, aliceShared.size)
        assertArrayEquals(aliceShared, bobShared)
    }

    @Test
    fun `AES-256-GCM encrypt and decrypt round trip uses unique IV per message`() {
        val alice = E2eeCryptoManager.generateIdentityKeyPair()
        val bob = E2eeCryptoManager.generateIdentityKeyPair()
        val sessionKey = E2eeCryptoManager.deriveSharedKey(alice.private, bob.public)

        val secret = "Top secret meeting at 18:30 🚀"
        val enc1 = E2eeCryptoManager.encrypt(secret, sessionKey)
        val enc2 = E2eeCryptoManager.encrypt(secret, sessionKey)

        assertNotEquals(enc1.iv, enc2.iv)
        assertNotEquals(enc1.ciphertext, enc2.ciphertext)
        assertEquals(secret, E2eeCryptoManager.decrypt(enc1, sessionKey))
        assertEquals(secret, E2eeCryptoManager.decrypt(enc2, sessionKey))
    }

    @Test(expected = AEADBadTagException::class)
    fun `AES-256-GCM rejects tampered ciphertext`() {
        val alice = E2eeCryptoManager.generateIdentityKeyPair()
        val bob = E2eeCryptoManager.generateIdentityKeyPair()
        val sessionKey = E2eeCryptoManager.deriveSharedKey(alice.private, bob.public)

        val encrypted = E2eeCryptoManager.encrypt("Transfer 100", sessionKey)
        val raw = Base64Codec.decode(encrypted.ciphertext)
        raw[0] = (raw[0].toInt() xor 0x01).toByte()
        val tampered = EncryptedPayload(
            ciphertext = Base64Codec.encode(raw),
            iv = encrypted.iv
        )
        E2eeCryptoManager.decrypt(tampered, sessionKey)
    }

    @Test
    fun `group key wrap and unwrap succeeds for recipient`() {
        val creator = E2eeCryptoManager.generateIdentityKeyPair()
        val member = E2eeCryptoManager.generateIdentityKeyPair()
        val groupKey = E2eeCryptoManager.generateRandomGroupKey()

        val wrapped = E2eeCryptoManager.wrapGroupKey(groupKey, creator.private, member.public)
        val unwrapped = E2eeCryptoManager.unwrapGroupKey(wrapped, member.private, creator.public)

        assertArrayEquals(groupKey, unwrapped)
    }

    @Test
    fun `safety number is symmetric regardless of participant order`() {
        val alicePub = E2eeCryptoManager.encodePublicKey(E2eeCryptoManager.generateIdentityKeyPair().public)
        val bobPub = E2eeCryptoManager.encodePublicKey(E2eeCryptoManager.generateIdentityKeyPair().public)

        val aliceView = E2eeCryptoManager.computeSafetyNumber(alicePub, bobPub)
        val bobView = E2eeCryptoManager.computeSafetyNumber(bobPub, alicePub)

        assertEquals(aliceView, bobView)
        assertEquals(3, aliceView.lines().size)
    }
}
