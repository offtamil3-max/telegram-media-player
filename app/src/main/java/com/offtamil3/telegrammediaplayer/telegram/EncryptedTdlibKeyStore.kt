package com.offtamil3.telegrammediaplayer.telegram

import android.content.Context
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores TDLib's database encryption key encrypted with an AES key held by Android Keystore.
 * The encryption key itself never enters BuildConfig, logs, or source control.
 */
internal class EncryptedTdlibKeyStore(context: Context) {
    private val preferences = context.getSharedPreferences("tdlib_secure_store", Context.MODE_PRIVATE)
    private val alias = "telegram_media_player_tdlib_key_v1"

    @Synchronized
    fun getOrCreate(): String {
        val saved = preferences.getString("encrypted_database_key", null)
        if (saved != null) return decrypt(saved)

        val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
        val value = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val encrypted = encrypt(value)
        check(preferences.edit().putString("encrypted_database_key", encrypted).commit()) {
            "Could not persist encrypted TDLib key"
        }
        return value
    }

    private fun getSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val parts = value.split(":", limit = 2)
        require(parts.size == 2) { "Invalid encrypted TDLib key record" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            getSecretKey(),
            GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
        )
        return cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP))
            .toString(Charsets.UTF_8)
    }
}
