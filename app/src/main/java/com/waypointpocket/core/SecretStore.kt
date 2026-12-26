package com.waypointpocket.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The admin password at rest: AES-256-GCM with an AndroidKeystore-backed
 * key (docs/decisions.md D6). The blob (iv || ciphertext) is base64-stored
 * in a dedicated prefs file excluded from backups and device transfer.
 * The password is never logged and never sent anywhere but the configured
 * origin.
 */
class SecretStore(context: Context) {
    private val sp = context.getSharedPreferences("wp_secret", Context.MODE_PRIVATE)

    /** The stored password, or null when none is set (or the key is gone). */
    fun getPassword(): String? {
        val blob = sp.getString(KEY_CIPHERTEXT, null) ?: return null
        return try {
            val raw = Base64.decode(blob, Base64.DEFAULT)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, raw, 0, IV_LENGTH))
            String(cipher.doFinal(raw, IV_LENGTH, raw.size - IV_LENGTH))
        } catch (e: Exception) {
            // Keystore key lost (e.g. restore without the device key):
            // drop the dead blob, the user re-enters the password.
            sp.edit().remove(KEY_CIPHERTEXT).apply()
            null
        }
    }

    fun setPassword(password: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ct = cipher.doFinal(password.toByteArray())
        val iv = cipher.iv
        val blob = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, blob, 0, iv.size)
        System.arraycopy(ct, 0, blob, iv.size, ct.size)
        sp.edit().putString(KEY_CIPHERTEXT, Base64.encodeToString(blob, Base64.DEFAULT)).apply()
    }

    fun clearPassword() {
        sp.edit().remove(KEY_CIPHERTEXT).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        kg.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return kg.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "wp-pocket-key"
        private const val KEY_CIPHERTEXT = "admin_password"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val TAG_BITS = 128
    }
}
