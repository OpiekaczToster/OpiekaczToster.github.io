package com.opiekacztoster.navidrome.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CredentialsStore(context: Context) {
    private val preferences =
        context.getSharedPreferences("navidrome_connection", Context.MODE_PRIVATE)

    fun load(): ServerCredentials? {
        val baseUrl = preferences.getString(KEY_BASE_URL, null) ?: return null
        val encryptedKey = preferences.getString(KEY_API_KEY, null) ?: return null
        val iv = preferences.getString(KEY_IV, null) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateSecretKey(),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, Base64.decode(iv, Base64.NO_WRAP)),
        )
        val apiKey = cipher.doFinal(Base64.decode(encryptedKey, Base64.NO_WRAP))
            .toString(Charsets.UTF_8)
        return ServerCredentials(baseUrl, apiKey)
    }

    fun save(credentials: ServerCredentials) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encryptedKey = Base64.encodeToString(cipher.doFinal(credentials.apiKey.toByteArray()), Base64.NO_WRAP)
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        check(
            preferences.edit()
                .putString(KEY_BASE_URL, credentials.baseUrl)
                .putString(KEY_API_KEY, encryptedKey)
                .putString(KEY_IV, iv)
                .commit(),
        ) { "Nie udało się zapisać ustawień połączenia." }
    }

    fun clear() {
        check(preferences.edit().clear().commit()) { "Nie udało się usunąć ustawień połączenia." }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "navidrome-api-key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128
        const val KEY_BASE_URL = "base_url"
        const val KEY_API_KEY = "api_key"
        const val KEY_IV = "api_key_iv"
    }
}
