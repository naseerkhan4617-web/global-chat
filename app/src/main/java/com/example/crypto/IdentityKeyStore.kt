package com.example.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyPair
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Persists each user's ECDH P-256 identity keypair locally, wrapping the PKCS#8 private key
 * with a hardware-backed AES-256-GCM master key in AndroidKeyStore.
 */
class IdentityKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOrCreateKeyPair(userId: String): KeyPair {
        val pubEncoded = prefs.getString(pubKey(userId), null)
        val privWrapped = prefs.getString(privKey(userId), null)
        if (!pubEncoded.isNullOrBlank() && !privWrapped.isNullOrBlank()) {
            return try {
                val publicKey = E2eeCryptoManager.decodePublicKey(pubEncoded)
                val privateEncoded = unwrapWithKeystore(privWrapped)
                val privateKey = E2eeCryptoManager.decodePrivateKey(privateEncoded)
                KeyPair(publicKey, privateKey)
            } catch (_: Exception) {
                createAndPersist(userId)
            }
        }
        return createAndPersist(userId)
    }

    private fun createAndPersist(userId: String): KeyPair {
        val keyPair = E2eeCryptoManager.generateIdentityKeyPair()
        val pubEncoded = E2eeCryptoManager.encodePublicKey(keyPair.public)
        val privEncoded = E2eeCryptoManager.encodePrivateKey(keyPair.private)
        val wrappedPriv = wrapWithKeystore(privEncoded)
        prefs.edit()
            .putString(pubKey(userId), pubEncoded)
            .putString(privKey(userId), wrappedPriv)
            .apply()
        return keyPair
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun wrapWithKeystore(plaintext: String): String {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$ct"
    }

    private fun unwrapWithKeystore(wrapped: String): String {
        val parts = wrapped.split(":", limit = 2)
        require(parts.size == 2) { "Corrupt wrapped key" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun pubKey(uid: String) = "pub_$uid"
    private fun privKey(uid: String) = "priv_$uid"

    private companion object {
        const val PREFS_NAME = "cipherchat_identity_keys"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MASTER_KEY_ALIAS = "cipherchat_master_wrap_v1"
        const val AES_GCM = "AES/GCM/NoPadding"
    }
}
